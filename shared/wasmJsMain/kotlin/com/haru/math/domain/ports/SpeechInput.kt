package com.haru.math.domain.ports

/**
 * Implementacion wasmJs de SpeechInput.
 *
 * Pendiente: Web Speech API (SpeechRecognition) requiere interop JS tipado que
 * no existe en la biblioteca estandar de Kotlin/Wasm 1.9.24. El estado se
 * mantiene para no romper el contrato mientras se habilita el puente tipado.
 */
actual object SpeechInput {

    private var listening = false

    actual fun startListening() {
        listening = true
    }

    actual fun stopListening() {
        listening = false
    }

    actual fun isListening(): Boolean = listening
}
