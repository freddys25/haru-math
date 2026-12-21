package com.haru.math.domain.ports

import kotlinx.browser.window

/**
 * Implementation of the expect SpeechInput object for WasmJs.
 *
 * Uses the Web Speech API (SpeechRecognition) for voice input.
 * Falls back gracefully when the API is unavailable.
 *
 * Degradation: if SpeechRecognition is not supported, `isListening()` returns false
 * and `startListening()`/`stopListening()` are no-ops.
 *
 * No audio is captured or stored - recognition is managed by the browser.
 */
actual object SpeechInput {

    private var listening = false

    /**
     * Detection of the browser's speech recognition API.
     */
    fun isSupported(): Boolean = jsIsSpeechSupported()

    actual fun startListening() {
        if (!isSupported() || listening) return
        jsStartRecognition()
        listening = true
    }

    actual fun stopListening() {
        jsStopRecognition()
        listening = false
    }

    actual fun isListening(): Boolean = listening
}

// Check if speech recognition API is available
@JsFun("() => typeof window !== 'undefined' && (window.SpeechRecognition || window.webkitSpeechRecognition)")
private external fun jsIsSpeechSupported(): Boolean

// Start speech recognition
@JsFun("() => { try { const R = (window.SpeechRecognition || window.webkitSpeechRecognition); if (R) { const r = new R(); r.lang = 'es-ES'; window._haruRecognition = r; r.start(); return true; } } catch(e) {} return false; }")
private external fun jsStartRecognition(): Boolean

// Stop speech recognition
@JsFun("() => { try { if (window._haruRecognition) { window._haruRecognition.stop(); window._haruRecognition = null; } } catch(e) {} }")
private external fun jsStopRecognition(): Boolean