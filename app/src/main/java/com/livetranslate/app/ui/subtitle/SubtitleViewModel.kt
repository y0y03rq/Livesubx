package com.livetranslate.app.ui.subtitle

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.livetranslate.app.R
import com.livetranslate.app.data.ApiKeyStore
import com.livetranslate.app.data.AudioSourceMode
import com.livetranslate.app.data.SupportedLanguages
import com.livetranslate.app.data.UserSettings
import com.livetranslate.app.data.UserSettingsRepository
import com.livetranslate.app.service.SessionBus
import com.livetranslate.app.util.ExportTranslator
import com.livetranslate.app.util.SrtExporter
import kotlinx.coroutines.Dispatchers
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDateTime

class SubtitleViewModel(
    app: Application,
    private val settingsRepository: UserSettingsRepository,
    private val apiKeyStore: ApiKeyStore,
) : AndroidViewModel(app) {
    val settings: StateFlow<UserSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    private val _exportMessage = MutableStateFlow<String?>(null)
    val exportMessage: StateFlow<String?> = _exportMessage.asStateFlow()

    fun hasApiKey(): Boolean = apiKeyStore.hasApiKey()

    suspend fun setTargetLanguage(code: String) {
        settingsRepository.update {
            it.copy(targetLanguageCode = SupportedLanguages.canonicalOrDefault(code))
        }
    }

    suspend fun setAudioSource(mode: AudioSourceMode) {
        settingsRepository.update { it.copy(audioSourceMode = mode) }
    }

    suspend fun selectAsrModel(model: com.livetranslate.app.data.AiModelConfig) {
        val provider = when (model.engineType) {
            com.livetranslate.app.data.ModelEngineType.GEMINI_ONLINE -> "GEMINI"
            com.livetranslate.app.data.ModelEngineType.GROQ_WHISPER -> "GROQ"
            com.livetranslate.app.data.ModelEngineType.SENSEVOICE_LOCAL -> "SENSEVOICE"
            else -> "CUSTOM"
        }
        settingsRepository.update {
            it.copy(
                independentAiPipelineEnabled = true,
                selectedAsrModelId = model.id,
                asrProvider = provider,
                customBaseUrl = if (provider == "CUSTOM" && model.baseUrl.isNotBlank()) model.baseUrl else it.customBaseUrl,
                customAsrModel = if (provider == "CUSTOM" && model.modelId.isNotBlank()) model.modelId else it.customAsrModel,
                customTranscriptionPath = if (provider == "CUSTOM" && model.endpointPath.isNotBlank()) model.endpointPath else it.customTranscriptionPath,
            )
        }
    }

    suspend fun selectTranslatorModel(model: com.livetranslate.app.data.AiModelConfig) {
        val provider = when (model.engineType) {
            com.livetranslate.app.data.ModelEngineType.GEMINI_ONLINE -> "GEMINI"
            com.livetranslate.app.data.ModelEngineType.GROQ_CHAT -> "GROQ"
            else -> "CUSTOM"
        }
        settingsRepository.update {
            it.copy(
                independentAiPipelineEnabled = true,
                selectedTranslatorModelId = model.id,
                textTranslationProvider = provider,
                customBaseUrl = if (provider == "CUSTOM" && model.baseUrl.isNotBlank()) model.baseUrl else it.customBaseUrl,
                customTranslationModel = if (provider == "CUSTOM" && model.modelId.isNotBlank()) model.modelId else it.customTranslationModel,
                customChatPath = if (provider == "CUSTOM" && model.endpointPath.isNotBlank()) model.endpointPath else it.customChatPath,
            )
        }
    }

    fun exportLastSession() {
        val s = SessionBus.state.value
        if (!s.canExport) {
            _exportMessage.value = getApplication<Application>().getString(R.string.subtitle_export_empty)
            return
        }
        // MediaStore insert + stream write is disk I/O — off the main thread.
        viewModelScope.launch(Dispatchers.IO) {
            val now = LocalDateTime.now()
            val name = ExportTranslator.fileName(now)
            val md = ExportTranslator.buildMarkdown(s.lastInputFull, s.lastOutputFull, now)
            val result = ExportTranslator.saveToDownloads(getApplication(), name, md)
            _exportMessage.value = result.fold(
                onSuccess = { path ->
                    getApplication<Application>().getString(R.string.subtitle_export_ok, path)
                },
                onFailure = { e ->
                    getApplication<Application>().getString(
                        R.string.subtitle_export_fail,
                        e.message.orEmpty(),
                    )
                },
            )
        }
    }

    fun clearExportMessage() {
        _exportMessage.value = null
    }

    fun exportLastSessionAsSrt() {
        val s = SessionBus.state.value
        if (!s.canExport) {
            _exportMessage.value = getApplication<Application>().getString(R.string.subtitle_export_empty)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val now = LocalDateTime.now()
            val name = "Subtitle-${now.format(DateTimeFormatter.ofPattern("MMdd-HH-mm"))}.srt"
            val srt = SrtExporter.buildSrt(bilingual = true)
            if (srt.isBlank()) {
                _exportMessage.value = getApplication<Application>().getString(R.string.subtitle_export_empty)
                return@launch
            }
            val result = ExportTranslator.saveToDownloads(getApplication(), name, srt, "text/subrip")
            _exportMessage.value = result.fold(
                onSuccess = { path ->
                    getApplication<Application>().getString(R.string.subtitle_export_ok, path)
                },
                onFailure = { e ->
                    getApplication<Application>().getString(
                        R.string.subtitle_export_fail,
                        e.message.orEmpty(),
                    )
                },
            )
        }
    }
}

class SubtitleViewModelFactory(
    private val app: Application,
    private val settingsRepository: UserSettingsRepository,
    private val apiKeyStore: ApiKeyStore,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return SubtitleViewModel(app, settingsRepository, apiKeyStore) as T
    }
}
