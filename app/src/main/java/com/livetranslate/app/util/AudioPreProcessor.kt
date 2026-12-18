package com.livetranslate.app.util

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

object AudioPreProcessor {
    fun calculateRms(pcm16kMono: ByteArray): Float {
        val sampleCount = pcm16kMono.size / 2
        if (sampleCount <= 0) return 0f
        val bb = ByteBuffer.wrap(pcm16kMono).order(ByteOrder.LITTLE_ENDIAN)
        var sumSquare = 0.0
        for (i in 0 until sampleCount) {
            val sample = bb.short / 32768.0
            sumSquare += sample * sample
        }
        return sqrt(sumSquare / sampleCount).toFloat()
    }

    fun isSilence(pcm16kMono: ByteArray, threshold: Float = 0.012f): Boolean {
        return calculateRms(pcm16kMono) < threshold
    }
}
