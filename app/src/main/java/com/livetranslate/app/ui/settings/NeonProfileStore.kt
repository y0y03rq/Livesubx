package com.livetranslate.app.ui.settings

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.UUID

data class NeonAiProfile(
    val id: String,
    val name: String,
    val type: String, // "groq", "gemini", "nvidia", "custom"
    val baseUrl: String,
    val model: String,
    val apiKey: String,
    val status: String = "UNTESTED", // UNTESTED, OK, ERROR
    val statusMessage: String = "ยังไม่ได้ทดสอบ"
)

data class NeonConfigState(
    // Slot 1: SenseVoice ASR
    val asrMode: String = "sensevoice_cloud", // sensevoice_cloud, sensevoice_local, groq_whisper
    val senseVoiceUrl: String = "https://54-66-213-155.sslip.io/v1/audio/transcriptions",
    val senseVoiceKey: String = "subx-aws",
    val senseVoiceModel: String = "sensevoice",
    val asrStatus: String = "UNTESTED",
    val asrStatusMsg: String = "ยังไม่ได้ทดสอบ",
    // Slot 2: Translation Profiles
    val primaryProfileId: String = "groq",
    val fallbackProfileId: String = "gemini",
    val profiles: List<NeonAiProfile> = defaultProfiles(),
    // Slot 3: Language & Prompt
    val sourceLanguage: String = "auto",
    val targetLanguage: String = "th",
    val systemMemory: String = "",
    val customPrompt: String = DEFAULT_PROMPT,
    // Slot 4: Overlay
    val fontSizeSp: Float = 18f,
    val bgOpacity: Float = 0.72f,
    val autoHideSeconds: Int = 5,
    val showOriginalLine: Boolean = true
) {
    companion object {
        const val DEFAULT_PROMPT =
            "คุณคือนักแปลซับไตเติลมืออาชีพ แปลบทสนทนาจากต้นฉบับ (JP/CN/EN) เป็นภาษาไทยที่เป็นธรรมชาติ ลื่นไหล ตรงบริบทและอารมณ์ของตัวละคร\n" +
            "กฎเหล็ก: ตอบเฉพาะคำแปลภาษาไทยที่กระชับเหมาะกับซับสด ห้ามอธิบายเพิ่ม ห้ามใส่แท็กคิดในใจ"

        fun defaultProfiles(): List<NeonAiProfile> = listOf(
            NeonAiProfile(
                id = "groq",
                name = "⚡ Groq Qwen 3.8 (เร็วสุด)",
                type = "groq",
                baseUrl = "https://api.groq.com/openai/v1",
                model = "qwen/qwen3.8-27b",
                apiKey = ""
            ),
            NeonAiProfile(
                id = "gemini",
                name = "✨ Google Gemini Flash",
                type = "gemini",
                baseUrl = "https://generativelanguage.googleapis.com/v1beta",
                model = "gemini-3.5-flash-lite",
                apiKey = ""
            ),
            NeonAiProfile(
                id = "nvidia",
                name = "🟢 NVIDIA NIM",
                type = "nvidia",
                baseUrl = "https://integrate.api.nvidia.com/v1",
                model = "meta/llama-3.3-70b-instruct",
                apiKey = ""
            )
        )
    }
}

object NeonProfileStore {
    private const val PREF_NAME = "livesub_gemini_neon_store"
    private const val KEY_JSON = "neon_config_json"

    fun load(context: Context): NeonConfigState {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = sp.getString(KEY_JSON, null) ?: return NeonConfigState()
        return runCatching { fromJson(raw) }.getOrElse { NeonConfigState() }
    }

    fun save(context: Context, state: NeonConfigState) {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        sp.edit().putString(KEY_JSON, toJson(state, includeKeys = true)).apply()
        NeonLegacyBridge.sync(context, state)
    }

    fun toJson(state: NeonConfigState, includeKeys: Boolean): String {
        val root = JSONObject().apply {
            put("version", "gemini-neon-1.0")
            put("asrMode", state.asrMode)
            put("senseVoiceUrl", state.senseVoiceUrl)
            put("senseVoiceKey", if (includeKeys) state.senseVoiceKey else "")
            put("senseVoiceModel", state.senseVoiceModel)
            put("primaryProfileId", state.primaryProfileId)
            put("fallbackProfileId", state.fallbackProfileId)
            put("sourceLanguage", state.sourceLanguage)
            put("targetLanguage", state.targetLanguage)
            put("systemMemory", state.systemMemory)
            put("customPrompt", state.customPrompt)
            put("fontSizeSp", state.fontSizeSp.toDouble())
            put("bgOpacity", state.bgOpacity.toDouble())
            put("autoHideSeconds", state.autoHideSeconds)
            put("showOriginalLine", state.showOriginalLine)
            val arr = JSONArray()
            state.profiles.forEach { p ->
                arr.put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("type", p.type)
                    put("baseUrl", p.baseUrl)
                    put("model", p.model)
                    put("apiKey", if (includeKeys) p.apiKey else "")
                    put("status", p.status)
                    put("statusMessage", p.statusMessage)
                })
            }
            put("profiles", arr)
        }
        return root.toString(2)
    }

    fun fromJson(raw: String): NeonConfigState {
        val o = JSONObject(raw)
        val arr = o.optJSONArray("profiles")
        val list = mutableListOf<NeonAiProfile>()
        if (arr != null && arr.length() > 0) {
            for (i in 0 until arr.length()) {
                val p = arr.getJSONObject(i)
                list.add(
                    NeonAiProfile(
                        id = p.optString("id", UUID.randomUUID().toString().take(8)),
                        name = p.optString("name", "Custom AI"),
                        type = p.optString("type", "custom"),
                        baseUrl = p.optString("baseUrl", ""),
                        model = p.optString("model", ""),
                        apiKey = p.optString("apiKey", ""),
                        status = p.optString("status", "UNTESTED"),
                        statusMessage = p.optString("statusMessage", "ยังไม่ได้ทดสอบ")
                    )
                )
            }
        }
        return NeonConfigState(
            asrMode = o.optString("asrMode", "sensevoice_cloud"),
            senseVoiceUrl = o.optString("senseVoiceUrl", "https://54-66-213-155.sslip.io/v1/audio/transcriptions"),
            senseVoiceKey = o.optString("senseVoiceKey", "subx-aws"),
            senseVoiceModel = o.optString("senseVoiceModel", "sensevoice"),
            primaryProfileId = o.optString("primaryProfileId", "groq"),
            fallbackProfileId = o.optString("fallbackProfileId", "gemini"),
            profiles = if (list.isEmpty()) NeonConfigState.defaultProfiles() else list,
            sourceLanguage = o.optString("sourceLanguage", "auto"),
            targetLanguage = o.optString("targetLanguage", "th"),
            systemMemory = o.optString("systemMemory", ""),
            customPrompt = o.optString("customPrompt", NeonConfigState.DEFAULT_PROMPT),
            fontSizeSp = o.optDouble("fontSizeSp", 18.0).toFloat(),
            bgOpacity = o.optDouble("bgOpacity", 0.72).toFloat(),
            autoHideSeconds = o.optInt("autoHideSeconds", 5),
            showOriginalLine = o.optBoolean("showOriginalLine", true)
        )
    }

    suspend fun testSenseVoiceHealth(rawUrl: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val clean = rawUrl.trim()
        if (clean.isEmpty()) return@withContext false to "กรุณาใส่ SenseVoice URL ก่อนทดสอบ"
        val healthUrl = if (clean.contains("/v1/audio/transcriptions")) {
            clean.replace("/v1/audio/transcriptions", "/health")
        } else {
            val idx = clean.indexOf("/", 8)
            (if (idx > 0) clean.substring(0, idx) else clean) + "/health"
        }
        val t0 = System.currentTimeMillis()
        runCatching {
            val conn = (URL(healthUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
            }
            val code = conn.responseCode
            val ms = System.currentTimeMillis() - t0
            if (code in 200..299) {
                true to "เชื่อมต่อ SenseVoice สำเร็จ (${ms} ms)"
            } else {
                false to ApiErrorMapper.toThaiMessage(code)
            }
        }.getOrElse { e ->
            false to ApiErrorMapper.toThaiMessage(-1, e.message ?: "")
        }
    }

    suspend fun testAiProfile(profile: NeonAiProfile): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val firstKey = profile.apiKey.split(",").firstOrNull()?.trim().orEmpty()
        if (firstKey.isEmpty()) return@withContext false to "กรุณาใส่ API Key ก่อนกดทดสอบ"
        val t0 = System.currentTimeMillis()
        runCatching {
            if (profile.type.equals("gemini", ignoreCase = true)) {
                val model = profile.model.trim().ifEmpty { "gemini-3.5-flash-lite" }
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$firstKey"
                val body = JSONObject().apply {
                    put("contents", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", "Reply OK")))
                    }))
                }
                val (code, resp) = postJson(url, null, body.toString())
                val ms = System.currentTimeMillis() - t0
                if (code in 200..299) true to "เชื่อมต่อแล้ว • $model (${ms} ms)"
                else false to ApiErrorMapper.toThaiMessage(code, resp)
            } else {
                val base = profile.baseUrl.trim().removeSuffix("/")
                if (base.isEmpty()) return@withContext false to "กรุณาระบุ Base URL"
                val endpoint = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
                val model = profile.model.trim()
                if (model.isEmpty()) return@withContext false to "กรุณาระบุ Model ID"
                val body = JSONObject().apply {
                    put("model", model)
                    put("temperature", 0.2)
                    put("max_tokens", 16)
                    if (model.lowercase().contains("qwen3.8") || model.lowercase().contains("qwen3.6")) {
                        put("reasoning_effort", "none")
                    } else if (model.lowercase().contains("qwen3")) {
                        put("reasoning_format", "hidden")
                    }
                    put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "Reply OK")))
                }
                val (code, resp) = postJson(endpoint, firstKey, body.toString())
                val ms = System.currentTimeMillis() - t0
                if (code in 200..299) true to "เชื่อมต่อแล้ว • $model (${ms} ms)"
                else false to ApiErrorMapper.toThaiMessage(code, resp)
            }
        }.getOrElse { e ->
            false to ApiErrorMapper.toThaiMessage(-1, e.message ?: "")
        }
    }

    private fun postJson(url: String, bearerKey: String?, payload: String): Pair<Int, String> {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 12000
            readTimeout = 20000
            setRequestProperty("Content-Type", "application/json")
            if (!bearerKey.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $bearerKey")
            }
        }
        conn.outputStream.use { os: OutputStream ->
            os.write(payload.toByteArray(StandardCharsets.UTF_8))
        }
        val code = conn.responseCode
        val stream: InputStream? = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.let {
            val bos = ByteArrayOutputStream()
            BufferedInputStream(it).use { bis ->
                val buf = ByteArray(4096)
                var n: Int
                while (bis.read(buf).also { n = it } > 0) bos.write(buf, 0, n)
            }
            bos.toString("UTF-8")
        }.orEmpty()
        return code to text
    }
}
