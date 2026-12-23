package com.livetranslate.app.ui.subtitle

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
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
import com.livetranslate.app.util.ExportContent
import com.livetranslate.app.util.ExportFormat
import com.livetranslate.app.util.ExportTranslator
import com.livetranslate.app.util.SessionExport
import com.livetranslate.app.util.SrtExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

    private val _cacheInfo = MutableStateFlow<SrtExporter.CacheInfo?>(null)
    val cacheInfo: StateFlow<SrtExporter.CacheInfo?> = _cacheInfo.asStateFlow()
    fun refreshCacheInfo() {
        viewModelScope.launch(Dispatchers.IO) {
            _cacheInfo.value = SrtExporter.cachedInfo(getApplication())
        }
    }
    /**
     * Save or copy the finished session. [content] picks original / translation / both;
     * [fromCache] reads the copy kept on disk instead of the in-memory session.
     */
    fun exportSession(
        content: ExportContent,
        format: ExportFormat,
        fromCache: Boolean,
        toClipboard: Boolean,
    ) {
        val app = getApplication<Application>()
        val state = SessionBus.state.value
        viewModelScope.launch(Dispatchers.IO) {
            val cues = if (fromCache) SrtExporter.loadCache(app) else SrtExporter.snapshot()
            val fullIn = if (fromCache) "" else state.lastInputFull
            val fullOut = if (fromCache) "" else state.lastOutputFull
            if (cues.isEmpty() && fullIn.isBlank() && fullOut.isBlank()) {
                _exportMessage.value = app.getString(R.string.subtitle_export_empty)
                return@launch
            }
            val body = when (format) {
                ExportFormat.SRT -> SessionExport.buildSrt(cues, content)
                ExportFormat.TXT ->
                    if (cues.isNotEmpty()) SessionExport.buildTxt(cues, content)
                    else SessionExport.buildPlainFromFull(fullIn, fullOut, content)
                ExportFormat.MD -> {
                    val src = fullIn.ifBlank { cues.joinToString("\n") { it.sourceText } }
                    val tr = fullOut.ifBlank { cues.joinToString("\n") { it.translatedText } }
                    ExportTranslator.buildMarkdown(
                        src,
                        tr,
                        LocalDateTime.now(),
                        includeSource = content != ExportContent.TRANSLATION,
                        includeTranslation = content != ExportContent.SOURCE,
                    )
                }
            }
            if (body.isBlank()) {
                _exportMessage.value = app.getString(
                    if (format == ExportFormat.SRT) R.string.subtitle_export_srt_unavailable
                    else R.string.subtitle_export_empty,
                )
                return@launch
            }
            if (toClipboard) {
                val ok = runCatching {
                    withContext(Dispatchers.Main) {
                        val cm = app.getSystemService(ClipboardManager::class.java)
                        cm?.setPrimaryClip(ClipData.newPlainText("subtitles", body))
                    }
                }.isSuccess
                _exportMessage.value = if (ok) {
                    app.getString(R.string.subtitle_export_copied)
                } else {
                    app.getString(R.string.subtitle_export_fail, "clipboard")
                }
                return@launch
            }
            val name = SessionExport.fileName(format, content)
            val result = ExportTranslator.saveToDownloads(app, name, body, format.mimeType)
            _exportMessage.value = result.fold(
                onSuccess = { path -> app.getString(R.string.subtitle_export_ok, path) },
                onFailure = { e -> app.getString(R.string.subtitle_export_fail, e.message.orEmpty()) },
            )
        }
    }
    fun saveCurrentSessionManually() {
        val app = getApplication<Application>()
        val state = SessionBus.state.value
        val target = settings.value.targetLanguageCode
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                com.livetranslate.app.util.SessionLibraryRepository.saveActiveSnapshot(
                    app,
                    SrtExporter.snapshot(),
                    state.lastInputFull,
                    state.lastOutputFull,
                    target,
                )
            }.onSuccess {
                _exportMessage.value = app.getString(R.string.subtitle_export_ok, it.title)
            }.onFailure {
                _exportMessage.value = app.getString(R.string.subtitle_export_fail, it.message.orEmpty())
            }
        }
    }

    fun clearExportMessage() {
        _exportMessage.value = null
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
