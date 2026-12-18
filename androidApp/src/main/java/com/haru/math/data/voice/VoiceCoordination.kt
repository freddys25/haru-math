package com.haru.math.data.voice

/**
 * Coordinación pura entre la salida de voz de Haru (TTS) y la entrada de voz
 * (micrófono). Garantiza pausa mutua: hablar cancela la escucha y escuchar
 * detiene cualquier reproducción en curso.
 *
 * No importa Android: se prueba en JVM y se usa desde `VoiceManager` y desde
 * el listener de voz nativo.
 */
class VoiceCoordination {

    private var speaking = false
    private var listening = false

    /** Efecto solicitado cuando Haru empieza a hablar y el micrófono estaba abierto. */
    var onCancelListening: () -> Unit = {}

    /** Efecto solicitado cuando se abre el micrófono y Haru estaba hablando. */
    var onStopTts: () -> Unit = {}

    val isSpeaking: Boolean get() = speaking
    val isListening: Boolean get() = listening

    fun onSpeechStarted() {
        if (listening) {
            listening = false
            onCancelListening()
        }
        speaking = true
    }

    fun onSpeechEnded() {
        speaking = false
    }

    fun onListeningStarted() {
        if (speaking) {
            speaking = false
            onStopTts()
        }
        listening = true
    }

    fun onListeningEnded() {
        listening = false
    }

    /** Cancelación explícita (por ejemplo, al iniciar una respuesta del tutor). */
    fun cancelListening() {
        if (listening) {
            listening = false
            onCancelListening()
        }
    }

    fun reset() {
        speaking = false
        listening = false
    }
}
