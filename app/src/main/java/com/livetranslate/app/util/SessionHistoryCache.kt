package com.livetranslate.app.util

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object SessionHistoryCache {
    private val lock = Any()
    private val entries = ArrayList<String>()

    fun record(source: String, translated: String) = synchronized(lock) {
        val s = source.trim()
        val t = translated.trim()
        if (s.isEmpty() && t.isEmpty()) return@synchronized
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        entries.add("[$time] $s -> $t")
    }

    fun flushToDisk(context: Context): File? = synchronized(lock) {
        if (entries.isEmpty()) return@synchronized null
        runCatching {
            val dir = File(context.filesDir, "history_cache").apply { mkdirs() }
            val file = File(dir, "latest_session_subtitles.txt")
            file.writeText(entries.joinToString("\n"))
            file
        }.getOrNull()
    }

    fun clear() = synchronized(lock) {
        entries.clear()
    }
    fun deleteDisk(context: Context) {
        runCatching { File(File(context.filesDir, "history_cache"), "latest_session_subtitles.txt").delete() }
    }
}
