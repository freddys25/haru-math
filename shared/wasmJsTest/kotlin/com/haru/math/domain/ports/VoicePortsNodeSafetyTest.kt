package com.haru.math.domain.ports

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Pruebas de degradacion segura de los puertos de voz en wasmJs.
 *
 * El target se ejecuta en Node.js, que no expone `window`. Estas pruebas
 * verifican que TtsEngine y SpeechInput no lanzan cuando falta la API del
 * navegador y que `isSupported()` informa la capacidad real. En un navegador
 * con Web Speech las aserciones especificas del entorno Node se omiten por
 * diseno, sin relajar el resto de la suite.
 */
class VoicePortsNodeSafetyTest {

    @Test
    fun tts_degrades_silently_without_dom_window() {
        if (hasDomWindow()) {
            return
        }
        assertTrue(runCatching { TtsEngine.speak("Hola, soy Haru") }.isSuccess)
        assertTrue(runCatching { TtsEngine.stop() }.isSuccess)
    }

    @Test
    fun tts_ignores_blank_text_safely() {
        assertTrue(runCatching { TtsEngine.speak("   ") }.isSuccess)
        assertTrue(runCatching { TtsEngine.speak("") }.isSuccess)
    }

    @Test
    fun speech_recognition_is_reported_unsupported_without_dom_window() {
        if (hasDomWindow()) {
            return
        }
        assertFalse(SpeechInput.isSupported())
    }

    @Test
    fun start_and_stop_never_throw_without_voice_api() {
        if (SpeechInput.isSupported()) {
            return
        }
        assertTrue(runCatching { SpeechInput.startListening() }.isSuccess)
        assertFalse(SpeechInput.isListening())
        assertTrue(runCatching { SpeechInput.stopListening() }.isSuccess)
        assertFalse(SpeechInput.isListening())
    }

    @Test
    fun repeated_start_and_stop_remain_idempotent_and_safe() {
        if (SpeechInput.isSupported()) {
            return
        }
        repeat(3) { SpeechInput.startListening() }
        assertFalse(SpeechInput.isListening())
        repeat(3) { SpeechInput.stopListening() }
        assertFalse(SpeechInput.isListening())
    }
}

@JsFun("() => typeof window !== 'undefined'")
private external fun hasDomWindow(): Boolean
