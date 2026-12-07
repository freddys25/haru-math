package com.haru.math.domain.ports

/**
 * Implementacion wasmJs de TtsEngine.
 *
 * Pendiente: speechSynthesis no tiene binding tipado en Kotlin/Wasm 1.9.24.
 * El contrato se conserva con estado controlado hasta habilitar el interop.
 */
actual object TtsEngine {

    private var speaking = false

    actual fun speak(text: String) {
        speaking = text.isNotBlank()
    }

    actual fun stop() {
        speaking = false
    }
}
