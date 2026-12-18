package com.livetranslate.app.util

import java.util.Collections
import java.util.LinkedHashMap

object TranslationCache {
    private const val MAX_ENTRIES = 500
    private val cache: MutableMap<String, String> = Collections.synchronizedMap(
        object : LinkedHashMap<String, String>(MAX_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean {
                return size > MAX_ENTRIES
            }
        }
    )

    fun get(source: String): String? {
        val key = source.trim().lowercase().replace(Regex("\\s+"), " ")
        if (key.isBlank()) return null
        return cache[key]
    }

    fun put(source: String, translation: String) {
        val key = source.trim().lowercase().replace(Regex("\\s+"), " ")
        val value = translation.trim()
        if (key.isNotBlank() && value.isNotBlank()) {
            cache[key] = value
        }
    }

    fun clear() = cache.clear()
}
