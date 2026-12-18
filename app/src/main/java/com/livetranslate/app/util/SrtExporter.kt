package com.livetranslate.app.util

import java.util.Locale

data class SrtCue(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val sourceText: String,
    val translatedText: String,
)

object SrtExporter {
    private val lock = Any()
    private val cues = ArrayList<SrtCue>()
    private var sessionStartMs: Long = 0L

    fun startSession() = synchronized(lock) {
        cues.clear()
        sessionStartMs = System.currentTimeMillis()
    }

    fun recordCue(sourceText: String, translatedText: String, durationMs: Long = 3_000L) = synchronized(lock) {
        val cleanTr = translatedText.trim()
        val cleanSrc = sourceText.trim()
        if (cleanTr.isEmpty() && cleanSrc.isEmpty()) return@synchronized
        if (sessionStartMs == 0L) sessionStartMs = System.currentTimeMillis()
        val nowOffset = (System.currentTimeMillis() - sessionStartMs).coerceAtLeast(0L)
        val prevEnd = cues.lastOrNull()?.endMs ?: 0L
        val start = maxOf(prevEnd, (nowOffset - durationMs).coerceAtLeast(0L))
        val end = maxOf(start + 1_200L, nowOffset)
        cues.add(
            SrtCue(
                index = cues.size + 1,
                startMs = start,
                endMs = end,
                sourceText = cleanSrc,
                translatedText = cleanTr,
            )
        )
    }

    fun cueCount(): Int = synchronized(lock) { cues.size }

    fun buildSrt(bilingual: Boolean = false): String = synchronized(lock) {
        if (cues.isEmpty()) return ""
        buildString {
            cues.forEachIndexed { idx, cue ->
                append(idx + 1).append('\n')
                append(formatTimestamp(cue.startMs))
                    .append(" --> ")
                    .append(formatTimestamp(cue.endMs))
                    .append('\n')
                if (bilingual && cue.sourceText.isNotBlank() && cue.translatedText.isNotBlank()) {
                    append(cue.sourceText).append('\n')
                    append(cue.translatedText).append('\n')
                } else {
                    append(cue.translatedText.ifBlank { cue.sourceText }).append('\n')
                }
                append('\n')
            }
        }
    }

    private fun formatTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val minutes = (safe % 3_600_000L) / 60_000L
        val seconds = (safe % 60_000L) / 1_000L
        val millis = safe % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }
}
