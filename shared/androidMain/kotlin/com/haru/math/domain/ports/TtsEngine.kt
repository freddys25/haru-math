package com.haru.math.domain.ports

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

actual object TtsEngine {
    private var tts: TextToSpeech? = null
    private var initialized = false

    fun init(context: Context) {
        if (!initialized) {
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.getDefault()
                    initialized = true
                }
            }
        }
    }

    actual fun speak(text: String) {
        if (initialized) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "haru_tts")
        }
    }

    actual fun stop() {
        if (initialized) {
            tts?.stop()
        }
    }

    fun shutdown() {
        if (initialized) {
            tts?.shutdown()
            initialized = false
        }
    }
}