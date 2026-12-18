package com.haru.math.data.voice

import kotlin.math.sqrt

/**
 * Envolvente RMS de audio PCM real, sin depender de Android.
 *
 * Convierte muestras PCM16 en ventanas de ~45 ms normalizadas a `0f..1f`.
 * Se usa con el PCM decodificado del MP3 que devuelve `BFF_TTS`; el valor se
 * consulta con `mediaPlayer.currentPosition` para mover la boca del avatar.
 */
object RmsEnvelope {

    const val DEFAULT_WINDOW_MS = 45

    fun fromPcm16(
        samples: ShortArray,
        sampleRateHz: Int,
        windowMs: Int = DEFAULT_WINDOW_MS,
    ): FloatArray {
        if (samples.isEmpty() || sampleRateHz <= 0 || windowMs <= 0) return FloatArray(0)
        val windowSamples = (sampleRateHz.toLong() * windowMs / 1000L).coerceAtLeast(1L).toInt()
        val windowCount = (samples.size + windowSamples - 1) / windowSamples
        val result = FloatArray(windowCount)
        var peak = 0f
        for (window in 0 until windowCount) {
            val start = window * windowSamples
            val end = minOf(start + windowSamples, samples.size)
            var sumSquares = 0.0
            var count = 0
            for (index in start until end) {
                val normalized = samples[index] / 32768.0
                sumSquares += normalized * normalized
                count++
            }
            val rms = if (count == 0) 0f else sqrt(sumSquares / count).toFloat()
            result[window] = rms
            if (rms > peak) peak = rms
        }
        if (peak > 0f) {
            for (index in result.indices) result[index] = (result[index] / peak).coerceIn(0f, 1f)
        }
        return result
    }

    /** Amplitud en un instante. Fuera del audio (o antes de empezar) la boca queda cerrada. */
    fun amplitudeAt(
        envelope: FloatArray,
        positionMs: Long,
        windowMs: Int = DEFAULT_WINDOW_MS,
    ): Float {
        if (envelope.isEmpty() || positionMs < 0L) return 0f
        val index = (positionMs / windowMs).toInt()
        return if (index >= envelope.size) 0f else envelope[index].coerceIn(0f, 1f)
    }
}

/** Estado de reproducción de la envolvente; `close()` fuerza la boca a 0. */
class PlaybackEnvelope {

    @Volatile
    var value: Float = 0f
        private set

    fun update(positionMs: Long, envelope: FloatArray) {
        value = RmsEnvelope.amplitudeAt(envelope, positionMs)
    }

    fun close() {
        value = 0f
    }
}
