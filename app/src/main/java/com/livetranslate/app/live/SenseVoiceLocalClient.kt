package com.livetranslate.app.live

import android.content.Context
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineSenseVoiceModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Offline SenseVoice ASR Manager (เชื่อม sherpa-onnx ของจริง).
 * เก็บไฟล์โมเดลใน context.filesDir/models/sensevoice (ไม่ถูก Android ลบเหมือน Cache).
 */
class SenseVoiceLocalClient(private val context: Context) {
    val modelDir: File
        get() = File(context.filesDir, "models/sensevoice").apply { mkdirs() }

    val modelFile: File
        get() = File(modelDir, "model.int8.onnx")

    val tokensFile: File
        get() = File(modelDir, "tokens.txt")

    private val recognizerLock = Any()
    private var recognizer: OfflineRecognizer? = null

    fun isModelDownloaded(): Boolean =
        modelFile.exists() && modelFile.length() > 1_000_000L && tokensFile.exists()

    fun modelStatusText(): String =
        if (isModelDownloaded()) "พร้อมใช้งาน (Offline · ${modelFile.length() / (1024 * 1024)} MB)"
        else "ยังไม่ได้ดาวน์โหลดโมเดลลงเครื่อง (~230 MB)"

    fun release() = synchronized(recognizerLock) {
        runCatching { recognizer?.release() }
        recognizer = null
    }

    private fun getOrCreateRecognizer(): OfflineRecognizer = synchronized(recognizerLock) {
        recognizer?.let { return it }
        val config = OfflineRecognizerConfig(
            modelConfig = OfflineModelConfig(
                senseVoice = OfflineSenseVoiceModelConfig(
                    model = modelFile.absolutePath,
                    language = "",
                    useInverseTextNormalization = true,
                ),
                tokens = tokensFile.absolutePath,
                numThreads = 2,
                provider = "cpu",
            ),
        )
        OfflineRecognizer(assetManager = null, config = config).also { recognizer = it }
    }

    suspend fun transcribe(pcm16kMono: ByteArray): String = withContext(Dispatchers.Default) {
        if (!isModelDownloaded()) {
            throw IllegalStateException("ยังไม่ได้ดาวน์โหลดโมเดล SenseVoice ลงเครื่อง กรุณาดาวน์โหลดในหน้า Settings")
        }
        val sampleCount = pcm16kMono.size / 2
        if (sampleCount <= 0) return@withContext ""
        val bb = ByteBuffer.wrap(pcm16kMono).order(ByteOrder.LITTLE_ENDIAN)
        val floats = FloatArray(sampleCount) { bb.short / 32768.0f }
        val rec = getOrCreateRecognizer()
        val stream = rec.createStream()
        try {
            stream.acceptWaveform(samples = floats, sampleRate = 16000)
            rec.decode(stream)
            rec.getResult(stream).text.trim()
        } finally {
            stream.release()
        }
    }
}
