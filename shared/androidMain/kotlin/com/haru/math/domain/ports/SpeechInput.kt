package com.haru.math.domain.ports

import android.content.Context
import android.speech.SpeechRecognizer

/**
 * Android implementation of SpeechInput using SpeechRecognizer.
 */
actual object SpeechInput {
    private var recognizer: SpeechRecognizer? = null
    private var initialized = false

    fun init(context: Context) {
        if (!initialized) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            initialized = true
        }
    }

    actual fun startListening() {
        // Stub implementation - requires proper Intent setup for real use
    }

    actual fun stopListening() {
        recognizer?.stopListening()
    }

    actual fun isListening(): Boolean {
        return initialized && recognizer != null
    }

    fun shutdown() {
        if (initialized) {
            recognizer?.destroy()
            initialized = false
        }
    }
}