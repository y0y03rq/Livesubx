package com.livetranslate.app.util

import java.util.Locale

enum class CollisionPolicy { REPLACE, SKIP, APPEND_NUMBER }

object ExportFileNaming {
    private val defaultPrefixes = mapOf(
        "th" to "TH", "ja" to "JP", "en" to "EN", "zh" to "ZH",
        "zh-CN" to "ZH", "zh-TW" to "ZH", "ko" to "KO", "ja-JP" to "JP", "ko-KR" to "KO",
    )

    fun sanitizeBaseName(sourceName: String): String {
        val leaf = sourceName.substringAfterLast('/').substringAfterLast('\\')
        val base = leaf.substringBeforeLast('.', leaf)
            .replace(Regex("[\\u0000-\\u001F<>:\"/\\\\|?*]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.', ' ')
        return base.ifBlank { "Live-session" }.take(120)
    }

    fun prefixFor(languageCode: String, customPrefixes: Map<String, String> = emptyMap()): String? {
        val key = languageCode.trim()
        val configured = customPrefixes[key] ?: customPrefixes[key.lowercase(Locale.ROOT)]
        val value = configured?.takeIf { it.isNotBlank() }
            ?: defaultPrefixes[key] ?: defaultPrefixes[key.lowercase(Locale.ROOT)]
            ?: key.take(2).takeIf { it.matches(Regex("[A-Za-z]{2}")) }
        return value?.uppercase(Locale.ROOT)?.replace(Regex("[^A-Z0-9_-]"), "")?.takeIf { it.isNotBlank() }
    }

    fun fileName(
        sourceName: String,
        languageCode: String,
        extension: String = "srt",
        prefixesEnabled: Boolean = true,
        customPrefixes: Map<String, String> = emptyMap(),
    ): String {
        val base = sanitizeBaseName(sourceName)
        val prefix = if (prefixesEnabled) prefixFor(languageCode, customPrefixes) else null
        val ext = extension.trim().removePrefix(".").lowercase(Locale.ROOT)
            .filter { it.isLetterOrDigit() }.ifBlank { "srt" }
        return if (prefix == null) "$base.$ext" else "${prefix}_$base.$ext"
    }

    /** Returns a deterministic non-destructive candidate. The caller applies REPLACE/SKIP policy. */
    fun collisionCandidate(fileName: String, existingNames: Set<String>): String? {
        if (fileName !in existingNames) return fileName
        val dot = fileName.lastIndexOf('.').takeIf { it > 0 } ?: fileName.length
        val base = fileName.substring(0, dot)
        val ext = fileName.substring(dot)
        var n = 2
        while (n < 100_000) {
            val candidate = "$base ($n)$ext"
            if (candidate !in existingNames) return candidate
            n++
        }
        return null
    }

    fun resolveCollision(
        fileName: String,
        existingNames: Set<String>,
        policy: CollisionPolicy,
    ): String? = when {
        fileName !in existingNames -> fileName
        policy == CollisionPolicy.REPLACE -> fileName
        policy == CollisionPolicy.SKIP -> null
        else -> collisionCandidate(fileName, existingNames)
    }
}
