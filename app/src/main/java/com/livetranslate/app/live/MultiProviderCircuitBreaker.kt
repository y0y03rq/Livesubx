package com.livetranslate.app.live

import java.util.concurrent.ConcurrentHashMap

/**
 * จัดการ ProviderCircuitBreaker แยกตามค่าย (GEMINI, GROQ, CUSTOM, SENSEVOICE)
 * เพื่อให้ระบบสลับค่ายสำรอง (Auto-Fallback) ได้ทันทีเมื่อค่ายหลักติด 429 หรือ Timeout
 */
class MultiProviderCircuitBreaker(
    private val failureThreshold: Int = 2,
    private val cooldownMs: Long = 30_000L,
) {
    private val breakers = ConcurrentHashMap<String, ProviderCircuitBreaker>()

    private fun forProvider(key: String): ProviderCircuitBreaker =
        breakers.computeIfAbsent(key.uppercase()) {
            ProviderCircuitBreaker(
                failureThreshold = failureThreshold,
                cooldownMs = cooldownMs,
            )
        }

    fun isAvailable(providerKey: String): Boolean = forProvider(providerKey).allowRequest()

    fun recordSuccess(providerKey: String) = forProvider(providerKey).recordSuccess()

    fun recordFailure(providerKey: String) = forProvider(providerKey).recordFailure()

    fun resetAll() = breakers.values.forEach { it.recordSuccess() }
}
