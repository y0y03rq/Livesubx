package com.livetranslate.app.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class ModelRole { ASR, TRANSLATOR }

@Serializable
enum class ModelEngineType {
    GEMINI_ONLINE,
    SENSEVOICE_LOCAL,
    GROQ_WHISPER,
    GROQ_CHAT,
    OPENAI_COMPATIBLE,
}

@Serializable
data class AiModelConfig(
    val id: String,
    val displayName: String,
    val role: ModelRole,
    val engineType: ModelEngineType,
    val baseUrl: String = "",
    val endpointPath: String = "",
    val modelId: String = "",
    val isBuiltIn: Boolean = false,
    val isOffline: Boolean = false,
)

object BuiltInModels {
    private val json = Json { ignoreUnknownKeys = true }

    val defaultAsrModels: List<AiModelConfig> = listOf(
        AiModelConfig(
            id = "builtin_asr_gemini",
            displayName = "Gemini (Online)",
            role = ModelRole.ASR,
            engineType = ModelEngineType.GEMINI_ONLINE,
            modelId = "gemini-3.5-flash-lite",
            isBuiltIn = true,
        ),
        AiModelConfig(
            id = "builtin_asr_sensevoice",
            displayName = "SenseVoice (Offline)",
            role = ModelRole.ASR,
            engineType = ModelEngineType.SENSEVOICE_LOCAL,
            modelId = "sensevoice-small-int8",
            isBuiltIn = true,
            isOffline = true,
        ),
        AiModelConfig(
            id = "builtin_asr_groq_whisper",
            displayName = "Groq Whisper Turbo",
            role = ModelRole.ASR,
            engineType = ModelEngineType.GROQ_WHISPER,
            baseUrl = "https://api.groq.com/openai/v1",
            endpointPath = "/audio/transcriptions",
            modelId = "whisper-large-v3-turbo",
            isBuiltIn = true,
        ),
    )

    val defaultTranslatorModels: List<AiModelConfig> = listOf(
        AiModelConfig(
            id = "builtin_tr_gemini",
            displayName = "Gemini Flash",
            role = ModelRole.TRANSLATOR,
            engineType = ModelEngineType.GEMINI_ONLINE,
            modelId = "gemini-3.5-flash-lite",
            isBuiltIn = true,
        ),
        AiModelConfig(
            id = "builtin_tr_grok",
            displayName = "Grok (xAI)",
            role = ModelRole.TRANSLATOR,
            engineType = ModelEngineType.OPENAI_COMPATIBLE,
            baseUrl = "https://api.x.ai/v1",
            endpointPath = "/chat/completions",
            modelId = "grok-3-mini-fast",
            isBuiltIn = true,
        ),
        AiModelConfig(
            id = "builtin_tr_qwen",
            displayName = "Qwen (Groq)",
            role = ModelRole.TRANSLATOR,
            engineType = ModelEngineType.GROQ_CHAT,
            baseUrl = "https://api.groq.com/openai/v1",
            endpointPath = "/chat/completions",
            modelId = "qwen/qwen3.8-27b",
            isBuiltIn = true,
        ),
        AiModelConfig(
            id = "builtin_tr_nemotron",
            displayName = "Nvidia Nemotron",
            role = ModelRole.TRANSLATOR,
            engineType = ModelEngineType.OPENAI_COMPATIBLE,
            baseUrl = "https://integrate.api.nvidia.com/v1",
            endpointPath = "/chat/completions",
            modelId = "nvidia/llama-3.1-nemotron-70b-instruct",
            isBuiltIn = true,
        ),
    )

    fun decodeCustomModels(raw: String): List<AiModelConfig> =
        if (raw.isBlank()) emptyList()
        else runCatching { json.decodeFromString<List<AiModelConfig>>(raw) }.getOrDefault(emptyList())

    fun encodeCustomModels(models: List<AiModelConfig>): String =
        json.encodeToString(models)
}
