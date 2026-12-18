package com.livetranslate.app.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SessionUsage(
    val asrRequests: Int = 0,
    val translatorRequests: Int = 0,
    val estimatedTokens: Long = 0L,
) {
    val totalRequests: Int get() = asrRequests + translatorRequests
    fun summaryText(): String {
        val tokText = if (estimatedTokens >= 1_000L) {
            String.format("~%.1fK tokens", estimatedTokens / 1000.0)
        } else {
            "~$estimatedTokens tokens"
        }
        return "$totalRequests reqs · $tokText"
    }
}

object SessionUsageTracker {
    private val _usage = MutableStateFlow(SessionUsage())
    val usage: StateFlow<SessionUsage> = _usage.asStateFlow()

    fun reset() {
        _usage.value = SessionUsage()
    }

    fun recordAsr(audioBytes: Int) {
        val estTokens = (audioBytes / 320).coerceAtLeast(10).toLong()
        _usage.update {
            it.copy(
                asrRequests = it.asrRequests + 1,
                estimatedTokens = it.estimatedTokens + estTokens,
            )
        }
    }

    fun recordTranslation(inputChars: Int, outputChars: Int) {
        val estTokens = ((inputChars + outputChars) / 3.5).toLong().coerceAtLeast(5L)
        _usage.update {
            it.copy(
                translatorRequests = it.translatorRequests + 1,
                estimatedTokens = it.estimatedTokens + estTokens,
            )
        }
    }
}
