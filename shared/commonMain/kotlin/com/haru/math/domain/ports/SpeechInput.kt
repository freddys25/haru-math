package com.haru.math.domain.ports

/**
 * Entrada de voz (STT) portable.
 */
expect object SpeechInput {
    fun startListening()
    fun stopListening()
    fun isListening(): Boolean
}