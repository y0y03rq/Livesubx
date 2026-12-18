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
    val apiKeys: Map<String, String> = emptyMap(),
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
            apiKeys = if (includeApiKeys) apiKeyStore.exportAllModelKeys(allIds) else emptyMap(),
        )
        return json.encodeToString(payload)
    }

    fun parseJson(rawJson: String): Result<SettingsBackupPayload> = runCatching {
        val payload = json.decodeFromString<SettingsBackupPayload>(rawJson)
        require(payload.schemaVersion >= 1) { "Unsupported backup schema version" }
        payload
    }
}
