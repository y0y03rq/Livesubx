package com.livetranslate.app.util

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

data class CachedSession(
    val id: String,
    val title: String,
    val sourceMediaName: String,
    val sourceLanguageCode: String,
    val targetLanguageCode: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val cues: List<SrtCue>,
    val fullSource: String = "",
    val fullTranslation: String = "",
    val complete: Boolean = true,
) {
    val cueCount: Int get() = cues.size
}

object SessionLibraryRepository {
    private const val VERSION = 1
    private const val DIRECTORY = "session_library"
    private const val LEGACY_ID = "legacy-last-session"
    private const val PREFS = "session_cache_storage"
    private const val TREE_URI = "tree_uri"
    private const val EXTERNAL_DIRECTORY = "Livesubx Cache"

    private fun directory(context: Context): File =
        File(context.filesDir, DIRECTORY).apply { mkdirs() }

    fun create(
        title: String,
        sourceMediaName: String = "",
        sourceLanguageCode: String = "auto",
        targetLanguageCode: String = "th",
        nowMs: Long = System.currentTimeMillis(),
    ): CachedSession = CachedSession(
        id = UUID.randomUUID().toString(),
        title = title.trim().ifBlank { "Session-$nowMs" },
        sourceMediaName = sourceMediaName.trim(),
        sourceLanguageCode = sourceLanguageCode,
        targetLanguageCode = targetLanguageCode,
        createdAtMs = nowMs,
        updatedAtMs = nowMs,
        cues = emptyList(),
        complete = false,
    )

    /** Atomic per-session persistence. A failed write leaves the previous valid record untouched. */
    fun save(context: Context, session: CachedSession): CachedSession {
        require(session.id.matches(Regex("[A-Za-z0-9_-]{1,80}"))) { "Invalid session id" }
        require(session.cues.all { it.startMs >= 0 && it.endMs > it.startMs }) { "Invalid cue timestamps" }
        val updated = session.copy(updatedAtMs = System.currentTimeMillis())
        val target = File(directory(context), "${updated.id}.json")
        val temp = File(directory(context), "${updated.id}.json.tmp")
        val bytes = encode(updated).toByteArray(Charsets.UTF_8)
        FileOutputStream(temp).use { stream ->
            stream.write(bytes)
            stream.fd.sync()
        }
        try {
            Files.move(
                temp.toPath(),
                target.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
        runCatching { writeExternal(context, updated.id, encode(updated)) }
        return updated
    }

    fun list(context: Context): List<CachedSession> {
        migrateLegacy(context)
        val local = readLocalSessions(context)
        val external = readExternal(context)
        return (local + external).groupBy { it.id }.map { (_, copies) ->
            copies.maxBy { it.updatedAtMs }
        }.sortedByDescending { it.updatedAtMs }
    }

    /**
     * Reads valid internal records and quarantines malformed JSON instead of silently
     * leaving it to block legacy migration on every subsequent launch.
     */
    private fun readLocalSessions(context: Context): List<CachedSession> =
        directory(context).listFiles().orEmpty()
            .filter { it.isFile && it.extension == "json" }
            .mapNotNull { file ->
                runCatching { decode(file.readText()) }.getOrNull() ?: run {
                    val quarantined = File(
                        file.parentFile,
                        "${file.name}.corrupt-${System.currentTimeMillis()}-${UUID.randomUUID()}",
                    )
                    file.renameTo(quarantined)
                    null
                }
            }

    fun get(context: Context, id: String): CachedSession? {
        require(id.matches(Regex("[A-Za-z0-9_-]{1,80}")))
        val file = File(directory(context), "$id.json")
        val local = runCatching { if (file.isFile) decode(file.readText()) else null }.getOrNull()
        return local ?: readExternal(context).firstOrNull { it.id == id }
    }

    fun delete(context: Context, id: String): Boolean {
        require(id.matches(Regex("[A-Za-z0-9_-]{1,80}")))
        val local = File(directory(context), "$id.json").let { !it.exists() || it.delete() }
        val external = runCatching {
            val dir = externalDirectory(context) ?: return@runCatching true
            dir.findFile("$id.json")?.delete() ?: true
        }.getOrDefault(false)
        return local && external
    }

    fun clearAll(context: Context): Int {
        val files = directory(context).listFiles().orEmpty().filter { it.isFile && it.extension == "json" }
        val localDeleted = files.count { it.delete() }
        runCatching {
            externalDirectory(context)?.listFiles()?.filter { it.name?.endsWith(".json") == true }?.forEach { it.delete() }
        }
        return localDeleted
    }

    /** Imports the old single-session cache without deleting or modifying the legacy files. */
    @Synchronized
    fun migrateLegacy(context: Context): Boolean {
        if (readLocalSessions(context).isNotEmpty()) return false
        val legacy = SrtExporter.loadCache(context)
        if (legacy.isEmpty()) return false
        val info = SrtExporter.cachedInfo(context)
        val created = (info?.savedAtMs ?: System.currentTimeMillis()).coerceAtLeast(1L)
        val record = CachedSession(
            id = LEGACY_ID,
            title = "Recovered previous session",
            sourceMediaName = "",
            sourceLanguageCode = "auto",
            targetLanguageCode = "th",
            createdAtMs = created,
            updatedAtMs = created,
            cues = legacy,
            complete = true,
        )
        return runCatching { save(context, record.copy(updatedAtMs = created)); true }.getOrDefault(false)
    }


    fun setActiveSessionId(context: Context, id: String?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("active_session_id", id)
            .apply()
    }

    fun saveActiveSnapshot(
        context: Context,
        cues: List<SrtCue>,
        fullSource: String,
        fullTranslation: String,
        targetLanguageCode: String,
    ): CachedSession {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val activeId = prefs.getString("active_session_id", null)
        val existing = activeId?.let { get(context, it) }
        val base = existing ?: create(
            title = "Manual session",
            targetLanguageCode = targetLanguageCode,
        )
        val saved = save(
            context,
            base.copy(
                cues = cues,
                fullSource = fullSource,
                fullTranslation = fullTranslation,
                targetLanguageCode = targetLanguageCode,
                complete = false,
            ),
        )
        setActiveSessionId(context, saved.id)
        return saved
    }

    fun setStorageTreeUri(context: Context, uri: Uri?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(TREE_URI, uri?.toString())
            .apply()
    }

    fun storageTreeUri(context: Context): Uri? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(TREE_URI, null)?.let(Uri::parse)

    fun storageFolderName(context: Context): String? =
        runCatching { DocumentFile.fromTreeUri(context, storageTreeUri(context) ?: return null)?.name }.getOrNull()

    private fun externalDirectory(context: Context): DocumentFile? {
        val tree = storageTreeUri(context) ?: return null
        val root = DocumentFile.fromTreeUri(context, tree) ?: return null
        if (!root.canWrite()) return null
        return root.findFile(EXTERNAL_DIRECTORY) ?: root.createDirectory(EXTERNAL_DIRECTORY)
    }

    /**
     * SAF providers do not expose an atomic replace primitive. Keep the previous valid
     * record under a temporary backup name until the fully-written new record is in place.
     */
    private fun writeExternal(context: Context, id: String, raw: String) {
        val dir = externalDirectory(context) ?: return
        val suffix = UUID.randomUUID().toString()
        val temp = dir.createFile("application/json", "$id.json.tmp-$suffix")
            ?: error("Could not create temporary SAF cache")
        var backup: DocumentFile? = null
        try {
            context.contentResolver.openOutputStream(temp.uri, "wt")?.use { stream ->
                stream.write(raw.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Could not write SAF cache")

            val previous = dir.findFile("$id.json")
            if (previous != null) {
                val backupName = "$id.json.bak-$suffix"
                if (!previous.renameTo(backupName)) error("Could not preserve previous SAF cache")
                backup = dir.findFile(backupName)
                    ?: error("Previous SAF cache backup disappeared")
            }
            if (!temp.renameTo("$id.json")) error("Could not finalize SAF cache")
            backup?.delete()
        } catch (failure: Throwable) {
            backup?.let { old ->
                runCatching {
                    dir.findFile("$id.json")?.delete()
                    old.renameTo("$id.json")
                }
            }
            throw failure
        } finally {
            temp.delete()
        }
    }

    private fun readExternal(context: Context): List<CachedSession> = runCatching {
        val dir = externalDirectory(context) ?: return@runCatching emptyList()
        dir.listFiles().filter { it.isFile && it.name?.endsWith(".json") == true }
            .mapNotNull { file ->
                runCatching {
                    context.contentResolver.openInputStream(file.uri)?.bufferedReader()?.use { decode(it.readText()) }
                }.getOrNull()
            }
    }.getOrDefault(emptyList())

    private fun encode(session: CachedSession): String {
        val cues = JSONArray()
        session.cues.forEach { cue ->
            cues.put(JSONObject()
                .put("i", cue.index)
                .put("s", cue.startMs)
                .put("e", cue.endMs)
                .put("src", cue.sourceText)
                .put("tr", cue.translatedText))
        }
        return JSONObject()
            .put("version", VERSION)
            .put("id", session.id)
            .put("title", session.title)
            .put("media", session.sourceMediaName)
            .put("sourceLanguage", session.sourceLanguageCode)
            .put("targetLanguage", session.targetLanguageCode)
            .put("createdAt", session.createdAtMs)
            .put("updatedAt", session.updatedAtMs)
            .put("fullSource", session.fullSource)
            .put("fullTranslation", session.fullTranslation)
            .put("complete", session.complete)
            .put("cues", cues)
            .toString()
    }

    private fun decode(raw: String): CachedSession {
        val root = JSONObject(raw)
        require(root.optInt("version") in 1..VERSION) { "Unsupported cache version" }
        val id = root.getString("id")
        require(id.matches(Regex("[A-Za-z0-9_-]{1,80}")))
        val array = root.getJSONArray("cues")
        val cues = (0 until array.length()).map { index ->
            val cue = array.getJSONObject(index)
            val start = cue.getLong("s")
            val end = cue.getLong("e")
            require(start >= 0 && end > start) { "Invalid cue timestamp" }
            SrtCue(index + 1, start, end, cue.optString("src"), cue.optString("tr"))
        }
        return CachedSession(
            id = id,
            title = root.optString("title", "Recovered session"),
            sourceMediaName = root.optString("media"),
            sourceLanguageCode = root.optString("sourceLanguage", "auto"),
            targetLanguageCode = root.optString("targetLanguage", "th"),
            createdAtMs = root.optLong("createdAt", 0L),
            updatedAtMs = root.optLong("updatedAt", 0L),
            cues = cues,
            fullSource = root.optString("fullSource"),
            fullTranslation = root.optString("fullTranslation"),
            complete = root.optBoolean("complete", true),
        )
    }
}
