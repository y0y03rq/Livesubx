package com.livetranslate.app.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.livetranslate.app.R
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object ExportTranslator {
    /**
     * Export session as Markdown.
     *
     * Format (two sections): full source block, then full translation block.
     * Continuous Live transcripts are not reliably sentence-aligned, so pairing
     * line-by-line would invent structure. Two sections stay faithful to the stream.
     */
    fun buildMarkdown(
        sourceText: String,
        translationText: String,
        stoppedAt: LocalDateTime = LocalDateTime.now(),
        includeSource: Boolean = true,
        includeTranslation: Boolean = true,
    ): String {
        val timeLabel = stoppedAt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
        return buildString {
            appendLine(AppStrings.get(R.string.export_title))
            appendLine()
            appendLine(AppStrings.get(R.string.export_stopped_at, timeLabel))
            appendLine()
            if (includeSource) {
                appendLine(AppStrings.get(R.string.export_source))
                appendLine()
                appendLine(formatExportBody(sourceText))
                appendLine()
            }
            if (includeTranslation) {
                appendLine(AppStrings.get(R.string.export_translation))
                appendLine()
                appendLine(formatExportBody(translationText))
                appendLine()
            }
        }
    }

    private fun formatExportBody(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return AppStrings.get(R.string.export_empty)
        return TranscriptLineBreaker.formatForMarkdown(trimmed)
    }

    /** e.g. zh: 7月14日-22:35-翻译结果.md · en: Translation-0714-22-35.md */
    fun fileName(stoppedAt: LocalDateTime = LocalDateTime.now()): String {
        val month = stoppedAt.monthValue
        val day = stoppedAt.dayOfMonth
        val hm = stoppedAt.format(DateTimeFormatter.ofPattern("HH:mm"))
        return AppStrings.get(R.string.export_file_name, month, day, hm)
    }

    /**
     * Write to public Downloads. Returns display path or content URI string.
     */

    fun existingTreeNames(context: Context, treeUri: Uri): Set<String> = runCatching {
        DocumentFile.fromTreeUri(context, treeUri)?.listFiles()
            ?.mapNotNull { it.name }?.toSet().orEmpty()
    }.getOrDefault(emptySet())

    fun saveToTree(
        context: Context,
        treeUri: Uri,
        fileName: String,
        content: String,
        mimeType: String,
        replaceExisting: Boolean = false,
    ): Result<String> = runCatching {
        require(fileName.isNotBlank() && !fileName.contains('/') && !fileName.contains(92.toChar()))
        val directory = DocumentFile.fromTreeUri(context, treeUri) ?: error("Selected folder is unavailable")
        require(directory.canWrite()) { "Selected folder is read-only" }
        val previous = directory.findFile(fileName)
        if (previous != null && !replaceExisting) error("File already exists: $fileName")
        val suffix = java.util.UUID.randomUUID().toString()
        val created = directory.createFile(mimeType, "$fileName.tmp-$suffix")
            ?: error("Could not create temporary export file")
        var backup: DocumentFile? = null
        try {
            context.contentResolver.openOutputStream(created.uri, "wt")?.use { stream ->
                stream.write(content.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Could not write export file")

            if (previous != null) {
                val backupName = "$fileName.bak-$suffix"
                if (!previous.renameTo(backupName)) error("Could not preserve existing export file")
                backup = directory.findFile(backupName)
                    ?: error("Existing export backup disappeared")
            }
            if (!created.renameTo(fileName)) error("Could not finalize export file")
            backup?.delete()
        } catch (failure: Throwable) {
            backup?.let { old ->
                runCatching {
                    directory.findFile(fileName)?.delete()
                    old.renameTo(fileName)
                }
            }
            throw failure
        } finally {
            created.delete()
        }
        "${directory.name ?: "Selected folder"}/$fileName"
    }

    fun existingDownloadNames(context: Context): Set<String> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val names = linkedSetOf<String>()
            context.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                "${MediaStore.MediaColumns.RELATIVE_PATH}=?",
                arrayOf("${Environment.DIRECTORY_DOWNLOADS}/"),
                null,
            )?.use { cursor ->
                val column = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                while (cursor.moveToNext()) if (column >= 0) names += cursor.getString(column)
            }
            names
        } else {
            @Suppress("DEPRECATION")
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                .listFiles().orEmpty().map { it.name }.toSet()
        }
    }.getOrDefault(emptySet())

    fun saveToDownloads(
        context: Context,
        fileName: String,
        content: String,
        mimeType: String = "text/markdown",
        replaceExisting: Boolean = false,
    ): Result<String> {
        return runCatching {
            val bytes = content.toByteArray(Charsets.UTF_8)
            require(fileName.isNotBlank() && !fileName.contains('/') && !fileName.contains(92.toChar())) {
                "Invalid export filename"
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                if (replaceExisting) {
                    resolver.query(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        arrayOf(android.provider.BaseColumns._ID),
                        "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?",
                        arrayOf(fileName, "${Environment.DIRECTORY_DOWNLOADS}/"),
                        null,
                    )?.use { cursor ->
                        val idColumn = cursor.getColumnIndex(android.provider.BaseColumns._ID)
                        while (cursor.moveToNext()) {
                            if (idColumn >= 0) {
                                val id = cursor.getLong(idColumn)
                                resolver.delete(
                                    android.content.ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id),
                                    null, null,
                                )
                            }
                        }
                    }
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error(AppStrings.get(R.string.export_error_create))
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: error(AppStrings.get(R.string.export_error_write))
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Download/$fileName"
            } else {
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!dir.exists()) dir.mkdirs()
                val file = File(dir, fileName)
                if (file.exists() && !replaceExisting) error("File already exists: $fileName")
                FileOutputStream(file).use { it.write(bytes); it.fd.sync() }
                file.absolutePath
            }
        }
    }
}
