package com.livetranslate.app.util

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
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
    fun snapshot(): List<SrtCue> = synchronized(lock) { cues.toList() }
    data class CacheInfo(val count: Int, val savedAtMs: Long)
    private fun cacheFile(context: Context): File =
        File(File(context.filesDir, "history_cache").apply { mkdirs() }, "last_session_cues.json")
    /** Saves the current session's cues so they can be exported after the app is closed. */
    fun persist(context: Context): Boolean {
        val list = snapshot()
        if (list.isEmpty()) return false
        return runCatching {
            val arr = JSONArray()
            list.forEach { c ->
                arr.put(
                    JSONObject()
                        .put("s", c.startMs)
                        .put("e", c.endMs)
                        .put("src", c.sourceText)
                        .put("tr", c.translatedText),
                )
            }
            val root = JSONObject().put("savedAt", System.currentTimeMillis()).put("cues", arr)
            cacheFile(context).writeText(root.toString())
            true
        }.getOrDefault(false)
    }
    fun cachedInfo(context: Context): CacheInfo? {
        val file = cacheFile(context)
        if (!file.exists()) return null
        return runCatching {
            val root = JSONObject(file.readText())
            CacheInfo(root.getJSONArray("cues").length(), root.optLong("savedAt", file.lastModified()))
        }.getOrNull()
    }
    fun loadCache(context: Context): List<SrtCue> {
        val file = cacheFile(context)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONObject(file.readText()).getJSONArray("cues")
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SrtCue(
                    index = i + 1,
                    startMs = o.optLong("s"),
                    endMs = o.optLong("e"),
                    sourceText = o.optString("src"),
                    translatedText = o.optString("tr"),
                )
            }
        }.getOrDefault(emptyList())
    }
    fun clearCache(context: Context) {
        runCatching { cacheFile(context).delete() }
    }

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

    internal fun formatTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val minutes = (safe % 3_600_000L) / 60_000L
        val seconds = (safe % 60_000L) / 1_000L
        val millis = safe % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }
}
