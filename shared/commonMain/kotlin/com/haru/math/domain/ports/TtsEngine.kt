package com.haru.math.domain.ports

/**
 * Contrato de salida de voz (TTS) portable.
 */
expect object TtsEngine {
    fun speak(text: String)
    fun stop()
}