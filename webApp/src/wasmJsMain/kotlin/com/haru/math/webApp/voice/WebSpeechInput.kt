package com.haru.math.webApp.voice

import com.haru.math.domain.tutor.SpeechInput
import com.haru.math.domain.tutor.SpeechResult
import kotlinx.coroutines.delay

/**
 * Implementacion de SpeechInput para WasmJs usando Web Speech API.
 *
 * Usa SpeechRecognition del navegador. Si no esta disponible, available=false
 * y la UI debe degradar a entrada por teclado.
 */
class WebSpeechInput : SpeechInput {

    override val available: Boolean
        get() = jsSpeechSupported()

    private var currentTranscript: String = ""
    private var currentNote: String = ""

    override fun startListening() {
        if (!available) {
            currentNote = "Microfono no disponible en este navegador"
            return
        }
        currentTranscript = ""
        currentNote = ""
        val started = jsStartRecognition { transcript, error ->
            if (error.isNotBlank()) {
                currentNote = error
            } else {
                currentTranscript = transcript
            }
        }
        if (!started) {
            currentNote = "No se pudo iniciar el reconocimiento de voz"
        }
    }

    override fun amplitude(): Float = 0f

    override suspend fun stopAndTranscribe(): SpeechResult {
        if (!available) {
            return SpeechResult(null, "Microfono no disponible en este navegador")
        }
        jsStopRecognition()
        // Espera breve para que el callback del navegador entregue el resultado final.
        delay(250)
        val transcript = currentTranscript.trim().takeIf { it.isNotBlank() }
        val note = when {
            transcript != null -> ""
            currentNote.isNotBlank() -> currentNote
            else -> "No te he entendido bien"
        }
        currentTranscript = ""
        currentNote = ""
        return SpeechResult(transcript, note)
    }

    override fun close() {
        jsStopRecognition()
        currentTranscript = ""
        currentNote = ""
    }
}

@JsFun(
    """
    () => !!(window.SpeechRecognition || window.webkitSpeechRecognition)
    """
)
private external fun jsSpeechSupported(): Boolean

@JsFun(
    """
    (onResult) => {
        try {
            const R = window.SpeechRecognition || window.webkitSpeechRecognition;
            if (!R) return false;
            const recognition = new R();
            recognition.lang = 'es-ES';
            recognition.interimResults = false;
            recognition.continuous = false;
            recognition.onresult = (event) => {
                let transcript = '';
                for (let i = 0; i < event.results.length; i++) {
                    transcript += event.results[i][0].transcript;
                }
                onResult(String(transcript || ''), '');
            };
            recognition.onerror = (event) => {
                const code = event && event.error ? String(event.error) : 'error';
                onResult('', code === 'not-allowed' ? 'Permiso de microfono denegado' : 'No te he entendido bien');
            };
            recognition.onend = () => {
                window._haruRecognition = null;
            };
            window._haruRecognition = recognition;
            recognition.start();
            return true;
        } catch (e) {
            onResult('', 'No se pudo iniciar el reconocimiento de voz');
            return false;
        }
    }
    """
)
private external fun jsStartRecognition(onResult: (String, String) -> Unit): Boolean

@JsFun(
    """
    () => {
        try {
            if (window._haruRecognition) {
                window._haruRecognition.stop();
                window._haruRecognition = null;
            }
        } catch (e) {}
    }
    """
)
private external fun jsStopRecognition()
