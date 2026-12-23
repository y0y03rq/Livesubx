package com.livetranslate.app.ui.settings

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

data class NeonTranslateResult(
    val translatedText: String,
    val providerName: String,
    val didFallback: Boolean,
    val latencyMs: Long
)

object NeonLivePipelineClient {

    /**
     * ถอดเสียงผ่าน SenseVoice Cloud (OpenAI-compatible multipart/form-data)
     */
    suspend fun transcribeSenseVoiceWav(
        context: Context,
        wavBytes: ByteArray
    ): String = withContext(Dispatchers.IO) {
        val cfg = NeonProfileStore.load(context)
        val urlStr = cfg.senseVoiceUrl.trim()
        require(urlStr.isNotEmpty()) { "ยังไม่ได้ตั้งค่า SenseVoice URL" }

        val boundary = "----NeonBoundary" + System.currentTimeMillis()
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 60_000
            if (cfg.senseVoiceKey.isNotBlank()) {
                setRequestProperty("Authorization", "Bearer ${cfg.senseVoiceKey.trim()}")
            }
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }

        DataOutputStream(conn.outputStream).use { dos ->
            fun writeField(name: String, value: String) {
                dos.writeBytes("--$boundary\r\n")
                dos.writeBytes("Content-Disposition: form-data; name=\"$name\"\r\n\r\n")
                dos.write(value.toByteArray(StandardCharsets.UTF_8))
                dos.writeBytes("\r\n")
            }
            writeField("model", cfg.senseVoiceModel.trim().ifEmpty { "sensevoice" })
            writeField("response_format", "json")
            if (cfg.sourceLanguage.isNotBlank() && cfg.sourceLanguage != "auto") {
                writeField("language", cfg.sourceLanguage)
            }
            dos.writeBytes("--$boundary\r\n")
            dos.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"chunk.wav\"\r\n")
            dos.writeBytes("Content-Type: audio/wav\r\n\r\n")
            dos.write(wavBytes)
            dos.writeBytes("\r\n--$boundary--\r\n")
            dos.flush()
        }

        val code = conn.responseCode
        val body = readStream(if (code in 200..299) conn.inputStream else conn.errorStream)
        if (code !in 200..299) {
            throw IllegalStateException(ApiErrorMapper.toThaiMessage(code, body))
        }
        runCatching { JSONObject(body).optString("text", "").trim() }.getOrElse { body.trim() }
    }

    /**
     * แปลข้อความเป็นภาษาไทยด้วย Primary Profile (Groq qwen/qwen3.8-27b)
     * หากล้มเหลวหรือติด 429 จะสลับไปใช้ Fallback Profile อัตโนมัติพร้อมคงคำสั่งแปลไทย
     */
    suspend fun translateWithFallback(
        context: Context,
        sourceText: String
    ): NeonTranslateResult = withContext(Dispatchers.IO) {
        val cfg = NeonProfileStore.load(context)
        val primary = cfg.profiles.firstOrNull { it.id == cfg.primaryProfileId } ?: cfg.profiles.firstOrNull()
        val fallback = cfg.profiles.firstOrNull { it.id == cfg.fallbackProfileId && it.id != primary?.id }

        val sysPrompt = buildSystemPrompt(cfg)
        val t0 = System.currentTimeMillis()
        var primaryErr: Exception? = null

        if (primary != null && primary.apiKey.isNotBlank()) {
            try {
                val out = callProfileWithKeyRotation(primary, sysPrompt, sourceText)
                return@withContext NeonTranslateResult(
                    translatedText = out,
                    providerName = primary.name,
                    didFallback = false,
                    latencyMs = System.currentTimeMillis() - t0
                )
            } catch (e: Exception) {
                primaryErr = e
            }
        }

        if (fallback != null && fallback.apiKey.isNotBlank()) {
            val out = callProfileWithKeyRotation(fallback, sysPrompt, sourceText)
            return@withContext NeonTranslateResult(
                translatedText = out,
                providerName = "${fallback.name} (Fallback)",
                didFallback = true,
                latencyMs = System.currentTimeMillis() - t0
            )
        }

        throw (primaryErr ?: IllegalStateException("กรุณาใส่ API Key ในหน้าตั้งค่า AI แปลภาษา"))
    }

    private fun buildSystemPrompt(cfg: NeonConfigState): String {
        val sb = StringBuilder()
        sb.append(cfg.customPrompt.ifBlank { NeonConfigState.DEFAULT_PROMPT })
        if (cfg.systemMemory.isNotBlank()) {
            sb.append("\n\n[System Memory / ข้อมูลประจำเรื่อง]\n").append(cfg.systemMemory.trim())
        }
        sb.append("\n\n[ข้อกำหนดบังคับ] ตอบกลับเป็นภาษาไทยเท่านั้น ห้ามมีแท็ก <think> หรือคำอธิบายเพิ่มเติม")
        return sb.toString()
    }

    private fun callProfileWithKeyRotation(profile: NeonAiProfile, sys: String, user: String): String {
        val keys = profile.apiKey.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        var lastErr: Exception? = null
        for (k in keys) {
            try {
                return callSingle(profile, k, sys, user)
            } catch (e: Exception) {
                lastErr = e
            }
        }
        throw (lastErr ?: IllegalStateException("ไม่พบ API Key สำหรับ ${profile.name}"))
    }

    private fun callSingle(profile: NeonAiProfile, key: String, sys: String, user: String): String {
        if (profile.type.equals("gemini", ignoreCase = true)) {
            val model = profile.model.trim().ifEmpty { "gemini-3.5-flash-lite" }
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$key"
            val body = JSONObject().apply {
                put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sys))))
                put("contents", JSONArray().put(JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().put(JSONObject().put("text", user)))
                }))
                put("generationConfig", JSONObject().put("temperature", 0.3))
            }
            val (code, resp) = postJson(url, null, body.toString())
            if (code !in 200..299) throw IllegalStateException(ApiErrorMapper.toThaiMessage(code, resp))
            val text = JSONObject(resp)
                .getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts")
                .getJSONObject(0).optString("text", "")
            return stripThink(text)
        } else {
            val base = profile.baseUrl.trim().removeSuffix("/")
            val endpoint = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
            val model = profile.model.trim().ifEmpty { "qwen/qwen3.8-27b" }
            val body = JSONObject().apply {
                put("model", model)
                put("temperature", 0.3)
                put("max_tokens", 256)
                val lower = model.lowercase()
                if (lower.contains("qwen3.8") || lower.contains("qwen3.6")) {
                    put("reasoning_effort", "none")
                } else if (lower.contains("qwen3")) {
                    put("reasoning_format", "hidden")
                }
                put("messages", JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", sys))
                    put(JSONObject().put("role", "user").put("content", user))
                })
            }
            val (code, resp) = postJson(endpoint, key, body.toString())
            if (code !in 200..299) throw IllegalStateException(ApiErrorMapper.toThaiMessage(code, resp))
            val text = JSONObject(resp)
                .getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").optString("content", "")
            return stripThink(text)
        }
    }

    private fun stripThink(raw: String): String =
        raw.replace(Regex("<think>[\\s\\S]*?</think>"), "").trim()

    private fun postJson(url: String, bearerKey: String?, payload: String): Pair<Int, String> {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 12_000
            readTimeout = 25_000
            setRequestProperty("Content-Type", "application/json")
            if (!bearerKey.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $bearerKey")
            }
        }
        conn.outputStream.use { os: OutputStream ->
            os.write(payload.toByteArray(StandardCharsets.UTF_8))
        }
        val code = conn.responseCode
        val text = readStream(if (code in 200..299) conn.inputStream else conn.errorStream)
        return code to text
    }

    private fun readStream(stream: InputStream?): String {
        if (stream == null) return ""
        val bos = ByteArrayOutputStream()
        BufferedInputStream(stream).use { bis ->
            val buf = ByteArray(4096)
            var n: Int
            while (bis.read(buf).also { n = it } > 0) bos.write(buf, 0, n)
        }
        return bos.toString("UTF-8")
    }
}
