package com.livetranslate.app.live

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Offline SenseVoice ASR Manager.
 * เก็บไฟล์โมเดลใน context.filesDir/models/sensevoice (ไม่ถูก Android ลบเหมือน Cache).
 * พร้อมรองรับการต่อ sherpa-onnx (SenseVoice-Small INT8) + Silero VAD.
 */
class SenseVoiceLocalClient(private val context: Context) {
    val modelDir: File
        get() = File(context.filesDir, "models/sensevoice").apply { mkdirs() }

    val modelFile: File
        get() = File(modelDir, "model.int8.onnx")

    val tokensFile: File
        get() = File(modelDir, "tokens.txt")

    fun isModelDownloaded(): Boolean =
        modelFile.exists() && modelFile.length() > 1_000_000L && tokensFile.exists()

    fun modelStatusText(): String =
        if (isModelDownloaded()) "พร้อมใช้งาน (Offline · ${modelFile.length() / (1024 * 1024)} MB)"
        else "ยังไม่ได้ดาวน์โหลดโมเดลลงเครื่อง (~230 MB)"

    suspend fun transcribe(pcm16kMono: ByteArray): String = withContext(Dispatchers.Default) {
        if (!isModelDownloaded()) {
            throw IllegalStateException("ยังไม่ได้ดาวน์โหลดโมเดล SenseVoice ลงเครื่อง กรุณาดาวน์โหลดในหน้า Settings")
        }
        ""
    }
}
