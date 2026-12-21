package com.livetranslate.app.live

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * OpenAI-compatible custom provider client. ASR and translation use independent
 * endpoint paths and models so either stage can be routed to a different service.
 */
class CustomProviderTransientException(message: String) : IOException(message)

class CustomProviderHttpException(val statusCode: Int, message: String) : IllegalStateException(message)

class CustomAiClient {
    suspend fun transcribe(
        pcm16kMono: ByteArray,
        baseUrl: String,
        endpointPath: String,
        apiKey: String,
        model: String,
        systemMemory: String = "",
        systemPrompt: String = "",
    ): String = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "กรุณาใส่ Custom AI API Key" }
        require(pcm16kMono.size >= 16_000) { "เสียงสั้นเกินไปสำหรับถอดเสียง" }
        val wav = pcm16kToWav(pcm16kMono)
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("model", model)
            .addFormDataPart("response_format", "json")
            .addFormDataPart("temperature", "0")
            .apply {
                val instructions = listOf(systemMemory.trim(), systemPrompt.trim())
                    .filter(String::isNotBlank).joinToString("\n")
                if (instructions.isNotBlank()) addFormDataPart("prompt", instructions.take(4000))
            }
            .addFormDataPart("file", "audio.wav", wav.toRequestBody("audio/wav".toMediaType()))
            .build()
        val request = Request.Builder()
            .url(buildUrl(baseUrl, endpointPath))
            .header("Authorization", "Bearer $apiKey")
            .post(multipart)
            .build()
        execute(request, ::parseTranscriptionResponse)
    }

    suspend fun translate(
        transcript: String,
        baseUrl: String,
        endpointPath: String,
        apiKey: String,
        model: String,
        systemMemory: String = "",
        systemPrompt: String = "",
        previousLines: List<String> = emptyList(),
    ): String = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "กรุณาใส่ Custom AI API Key" }
        require(transcript.isNotBlank()) { "ไม่มีข้อความสำหรับแปล" }
        val defaultInstruction = "Translate the source transcript into natural, accurate Thai. Preserve meaning, names, numbers, tone and context. Output Thai translation only."
        val system = listOf(defaultInstruction, systemMemory.trim(), systemPrompt.trim())
            .filter(String::isNotBlank).joinToString("\n\n")
        val context = previousLines.takeLast(5).joinToString("\n")
        val user = buildString {
            if (context.isNotBlank()) append("Previous context (reference only):\n").append(context).append("\n\n")
            append("Translate this transcript into Thai:\n").append(transcript)
        }
        val body = JSONObject()
            .put("model", model)
            .put("temperature", 0.2)
            .put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", system))
                .put(JSONObject().put("role", "user").put("content", user)))
            .toString()
            .toRequestBody(JSON_MEDIA_TYPE)
        val request = Request.Builder()
            .url(buildUrl(baseUrl, endpointPath))
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(body)
            .build()
        execute(request, ::parseChatCompletionResponse)
    }

    suspend fun testAsrConnection(
        baseUrl: String,
        endpointPath: String,
        apiKey: String,
        model: String,
    ): Result<String> = runCatching {
        val silence = ByteArray(16_000)
        val result = transcribe(
            pcm16kMono = silence, baseUrl = baseUrl, endpointPath = endpointPath,
            apiKey = apiKey, model = model,
        )
        if (result.isBlank()) "Endpoint ตอบกลับแล้ว (ไม่พบเสียงพูดในไฟล์ทดสอบ)" else result
    }

    suspend fun testConnection(
        baseUrl: String,
        endpointPath: String,
        apiKey: String,
        model: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "กรุณาใส่ Custom AI API Key" }
            val body = JSONObject()
                .put("model", model)
                .put("messages", JSONArray().put(
                    JSONObject().put("role", "user").put("content", "Reply with OK only."),
                ))
                .put("max_tokens", 8)
                .toString().toRequestBody(JSON_MEDIA_TYPE)
            val request = Request.Builder()
                .url(buildUrl(baseUrl, endpointPath))
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .post(body)
                .build()
            execute(request) { json ->
                JSONObject(json).optJSONArray("choices")
                    ?.optJSONObject(0)?.optJSONObject("message")
                    ?.optString("content")?.trim().orEmpty()
            }.ifBlank { "เชื่อมต่อสำเร็จ" }
        }
    }

    /**
     * Treat malformed provider payloads as transport/protocol failures so the stage backup
     * can take over instead of silently accepting an empty transcript.
     */
    private fun parseTranscriptionResponse(body: String): String = try {
        val json = JSONObject(body)
        if (!json.has("text") || json.isNull("text")) {
            throw IOException("Custom ASR response is missing the text field")
        }
        json.optString("text").trim()
    } catch (e: IOException) {
        throw e
    } catch (e: Exception) {
        throw IOException("Custom ASR returned an invalid JSON response", e)
    }

    private fun parseChatCompletionResponse(body: String): String = try {
        val choices = JSONObject(body).optJSONArray("choices")
            ?: throw IOException("Custom Translation response is missing choices")
        val message = choices.optJSONObject(0)?.optJSONObject("message")
            ?: throw IOException("Custom Translation response is missing message content")
        if (!message.has("content") || message.isNull("content")) {
            throw IOException("Custom Translation response is missing message content")
        }
        message.optString("content").trim()
    } catch (e: IOException) {
        throw e
    } catch (e: Exception) {
        throw IOException("Custom Translation returned an invalid JSON response", e)
    }

    private fun <T> execute(request: Request, parse: (String) -> T): T {
        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    val error = JSONObject(body).opt("error")
                    if (error is JSONObject) error.optString("message") else error?.toString().orEmpty()
                }.getOrNull().orEmpty()
                val message = detail.ifBlank { "Custom AI request failed (HTTP ${response.code})" }
                if (response.code == 429 || response.code >= 500) throw CustomProviderTransientException(message)
                throw CustomProviderHttpException(response.code, message)
            }
            return parse(body)
        }
    }

    private fun buildUrl(baseUrl: String, path: String): String {
        val base = baseUrl.trim().trimEnd('/')
        require(base.startsWith("https://") || base.startsWith("http://")) {
            "Base URL ต้องขึ้นต้นด้วย http:// หรือ https://"
        }
        val suffix = path.trim().let { if (it.startsWith("/")) it else "/$it" }
        return base + suffix
    }

    private fun pcm16kToWav(pcm: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(44 + pcm.size)
        fun ascii(value: String) = out.write(value.toByteArray(Charsets.US_ASCII))
        fun little(value: Int) {
            out.write(value and 0xff)
            out.write((value shr 8) and 0xff)
            out.write((value shr 16) and 0xff)
            out.write((value shr 24) and 0xff)
        }
        ascii("RIFF"); little(36 + pcm.size); ascii("WAVE")
        ascii("fmt "); little(16); out.write(1); out.write(0)
        out.write(1); out.write(0); little(16_000); little(32_000)
        out.write(2); out.write(0); out.write(16); out.write(0)
        ascii("data"); little(pcm.size); out.write(pcm)
        return out.toByteArray()
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val httpClient = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
