package com.livetranslate.app.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SettingsBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val targetLanguageCode: String,
    val fontSizeSp: Float,
    val backgroundAlpha: Float,
    val bilingual: Boolean,
    val overlayAutoHideMs: Long,
    val selectedAsrModelId: String,
    val selectedTranslatorModelId: String,
    val customModels: List<AiModelConfig>,
    val asrSystemMemory: String,
    val asrSystemPrompt: String,
    val translationSystemMemory: String,
    val translationSystemPrompt: String,
    val independentAiPipelineEnabled: Boolean = false,
    val asrProvider: String = "GROQ",
    val textTranslationProvider: String = "GROQ",
    val asrBackupProvider: String = UserSettings.Defaults.NO_BACKUP_PROVIDER,
    val textTranslationBackupProvider: String = UserSettings.Defaults.NO_BACKUP_PROVIDER,
    val translationProvider: String = "GEMINI",
    val customBaseUrl: String = UserSettings.Defaults.CUSTOM_BASE_URL,
    val customAsrBaseUrl: String = UserSettings.Defaults.CUSTOM_BASE_URL,
    val customTranslationBaseUrl: String = UserSettings.Defaults.CUSTOM_BASE_URL,
    val customAsrModel: String = UserSettings.Defaults.CUSTOM_ASR_MODEL,
    val customTranslationModel: String = UserSettings.Defaults.CUSTOM_TRANSLATION_MODEL,
    val customTranscriptionPath: String = UserSettings.Defaults.CUSTOM_TRANSCRIPTION_PATH,
    val customChatPath: String = UserSettings.Defaults.CUSTOM_CHAT_PATH,
    val overlayX: Int = UserSettings.Defaults.OVERLAY_X,
    val overlayY: Int = UserSettings.Defaults.OVERLAY_Y,
    val overlayWidthDp: Int = UserSettings.Defaults.OVERLAY_WIDTH_DP,
    val overlayHeightDp: Int = UserSettings.Defaults.OVERLAY_HEIGHT_DP,
    val apiKeys: Map<String, String> = emptyMap(),
    val providerApiKeys: Map<String, List<String>> = emptyMap(),
)

object SettingsBackupManager {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun exportJson(
        settings: UserSettings,
        customModels: List<AiModelConfig>,
        apiKeyStore: ApiKeyStore,
        includeApiKeys: Boolean = false,
    ): String {
        val allIds = (BuiltInModels.defaultAsrModels + BuiltInModels.defaultTranslatorModels + customModels)
            .map { it.id }
        val payload = SettingsBackupPayload(
            targetLanguageCode = settings.targetLanguageCode,
            fontSizeSp = settings.fontSizeSp,
            backgroundAlpha = settings.backgroundAlpha,
            bilingual = settings.bilingual,
            overlayAutoHideMs = settings.overlayAutoHideMs,
            selectedAsrModelId = settings.selectedAsrModelId,
            selectedTranslatorModelId = settings.selectedTranslatorModelId,
            customModels = customModels,
            asrSystemMemory = settings.asrSystemMemory,
            asrSystemPrompt = settings.asrSystemPrompt,
            translationSystemMemory = settings.translationSystemMemory,
            translationSystemPrompt = settings.translationSystemPrompt,
            independentAiPipelineEnabled = settings.independentAiPipelineEnabled,
            asrProvider = settings.asrProvider,
            textTranslationProvider = settings.textTranslationProvider,
            asrBackupProvider = settings.asrBackupProvider,
            textTranslationBackupProvider = settings.textTranslationBackupProvider,
            translationProvider = settings.translationProvider.name,
            customBaseUrl = settings.customBaseUrl,
            customAsrBaseUrl = settings.customAsrBaseUrl,
            customTranslationBaseUrl = settings.customTranslationBaseUrl,
            customAsrModel = settings.customAsrModel,
            customTranslationModel = settings.customTranslationModel,
            customTranscriptionPath = settings.customTranscriptionPath,
            customChatPath = settings.customChatPath,
            overlayX = settings.overlayX,
            overlayY = settings.overlayY,
            overlayWidthDp = settings.overlayWidthDp,
            overlayHeightDp = settings.overlayHeightDp,
            apiKeys = if (includeApiKeys) apiKeyStore.exportAllModelKeys(allIds) else emptyMap(),
            providerApiKeys = if (includeApiKeys) mapOf(
                "GEMINI" to apiKeyStore.getApiKeys(),
                "GROQ" to apiKeyStore.getGroqApiKeys(),
                "CUSTOM" to listOf(apiKeyStore.getCustomApiKey()).filter(String::isNotBlank),
                "CUSTOM_ASR" to listOf(apiKeyStore.getCustomAsrApiKey()).filter(String::isNotBlank),
                "CUSTOM_TRANSLATION" to listOf(apiKeyStore.getCustomTranslationApiKey()).filter(String::isNotBlank),
            ).filterValues { it.isNotEmpty() } else emptyMap(),
        )
        return json.encodeToString(payload)
    }

    fun parseJson(rawJson: String): Result<SettingsBackupPayload> = runCatching {
        val payload = json.decodeFromString<SettingsBackupPayload>(rawJson)
        require(payload.schemaVersion >= 1) { "Unsupported backup schema version" }
        payload
    }
}
