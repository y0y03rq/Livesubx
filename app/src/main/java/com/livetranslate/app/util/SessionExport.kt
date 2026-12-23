package com.livetranslate.app.util
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
/** Which language(s) to keep when saving a session. */
enum class ExportContent { SOURCE, TRANSLATION, BOTH }
enum class ExportFormat(val extension: String, val mimeType: String) {
    SRT("srt", "text/subrip"),
    TXT("txt", "text/plain"),
    MD("md", "text/markdown"),
}
/** Builds SRT / TXT output from recorded cues with a choice of original, translation or both. */
object SessionExport {
    fun fileName(
        format: ExportFormat,
        content: ExportContent,
        now: LocalDateTime = LocalDateTime.now(),
    ): String {
        val stamp = now.format(DateTimeFormatter.ofPattern("MMdd-HH-mm", Locale.US))
        val tag = when (content) {
            ExportContent.SOURCE -> "source"
            ExportContent.TRANSLATION -> "translation"
            ExportContent.BOTH -> "bilingual"
        }
        return "Subtitle-$stamp-$tag.${format.extension}"
    }
    private fun linesFor(cue: SrtCue, content: ExportContent): List<String> {
        val src = cue.sourceText.trim()
        val tr = cue.translatedText.trim()
        return when (content) {
            ExportContent.SOURCE -> listOf(src)
            ExportContent.TRANSLATION -> listOf(tr)
            ExportContent.BOTH -> listOf(src, tr).distinct()
        }.filter { it.isNotEmpty() }
    }
    fun buildSrt(cues: List<SrtCue>, content: ExportContent): String {
        val sb = StringBuilder()
        var n = 0
        for (cue in cues) {
            val lines = linesFor(cue, content)
            if (lines.isEmpty()) continue
            n++
            sb.append(n).append('\n')
            sb.append(SrtExporter.formatTimestamp(cue.startMs))
                .append(" --> ")
                .append(SrtExporter.formatTimestamp(cue.endMs))
                .append('\n')
            lines.forEach { sb.append(it).append('\n') }
            sb.append('\n')
        }
        return sb.toString()
    }
    fun buildTxt(cues: List<SrtCue>, content: ExportContent): String {
        val blocks = cues.map { linesFor(it, content) }.filter { it.isNotEmpty() }
        val separator = if (content == ExportContent.BOTH) "\n\n" else "\n"
        return blocks.joinToString(separator) { it.joinToString("\n") }
    }
    /** Fallback for providers that only keep a continuous transcript (no per-line cues). */
    /** Package original and translated subtitle tracks as one ZIP archive. */
    fun buildZip(cues: List<SrtCue>): ByteArray {
        require(cues.any { it.sourceText.isNotBlank() } || cues.any { it.translatedText.isNotBlank() }) {
            "Session has no subtitle content"
        }
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            val original = buildSrt(cues, ExportContent.SOURCE)
            if (original.isNotBlank()) {
                zip.putNextEntry(ZipEntry("original.srt"))
                zip.write(original.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            val translated = buildSrt(cues, ExportContent.TRANSLATION)
            if (translated.isNotBlank()) {
                zip.putNextEntry(ZipEntry("translation.srt"))
                zip.write(translated.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            val manifest = "format=Livesubx Session ZIP\nsource_cues=${cues.count { it.sourceText.isNotBlank() }}\ntranslated_cues=${cues.count { it.translatedText.isNotBlank() }}\n"
            zip.putNextEntry(ZipEntry("manifest.txt"))
            zip.write(manifest.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return output.toByteArray()
    }

    fun buildPlainFromFull(source: String, translation: String, content: ExportContent): String {
        val s = source.trim()
        val t = translation.trim()
        return when (content) {
            ExportContent.SOURCE -> s
            ExportContent.TRANSLATION -> t
            ExportContent.BOTH -> listOf(s, t).filter { it.isNotEmpty() }.joinToString("\n\n----\n\n")
        }
    }
}
