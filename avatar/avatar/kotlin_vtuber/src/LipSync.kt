package com.haru.avatar

import kotlin.math.sqrt

/**
 * Convierte PCM 16-bit little-endian en un valor mouthOpen 0..1.
 * Usar con AudioTrack/streaming TTS o buffers decodificados.
 */
class LipSyncProcessor(
    private val smoothing: Float = 0.35f,
    private val gain: Float = 3.5f,
    private val noiseGate: Float = 0.08f,
) {
    private var currentMouthOpen = 0f

    fun processPcm16Buffer(pcmBytes: ByteArray, bytesRead: Int = pcmBytes.size): Float {
        if (bytesRead <= 1) return currentMouthOpen

        var sumSquares = 0.0
        val sampleCount = bytesRead / 2
        var i = 0
        while (i < bytesRead - 1) {
            val lo = pcmBytes[i].toInt() and 0xFF
            val hi = pcmBytes[i + 1].toInt()
            val sample = ((hi shl 8) or lo).toShort().toInt()
            val normalized = sample / 32768.0
            sumSquares += normalized * normalized
            i += 2
        }

        val rms = sqrt(sumSquares / sampleCount.toDouble()).toFloat()
        var target = (rms * gain).coerceIn(0f, 1f)
        if (target < noiseGate) target = 0f

        // Suavizado exponencial (EMA)
        currentMouthOpen += (target - currentMouthOpen) * smoothing
        return currentMouthOpen
    }

    fun reset() {
        currentMouthOpen = 0f
    }
}
