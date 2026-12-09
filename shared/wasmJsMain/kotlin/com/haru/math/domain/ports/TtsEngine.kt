package com.haru.math.domain.ports

/**
 * Implementacion wasmJs de TtsEngine sobre Web Speech API (speechSynthesis).
 *
 * El puente JS vive encapsulado aqui; commonMain solo ve el contrato expect.
 *
 * Degradacion segura: si no existe `window` (Node.js) o el navegador no expone
 * `speechSynthesis`, las funciones retornan sin lanzar y la app continua con el
 * texto en pantalla. La voz es siempre una mejora opcional (RN-04, RN-10).
 *
 * Idioma fijado en `es-ES`; no se persiste texto, audio ni datos del menor.
 */
actual object TtsEngine {

    actual fun speak(text: String) {
        if (text.isBlank()) {
            return
        }
        jsSpeak(text)
    }

    actual fun stop() {
        jsStop()
    }
}

/**
 * Sintetiza `text` en es-ES. Retorna `true` solo si el navegador acepto la
 * locucion. Nunca propaga excepciones al dominio.
 */
@JsFun(
    """
    (text) => {
        if (typeof window === 'undefined' || !('speechSynthesis' in window)) {
            return false;
        }
        try {
            const synth = window.speechSynthesis;
            if (!synth) {
                return false;
            }
            synth.cancel();
            const utterance = new SpeechSynthesisUtterance(String(text));
            utterance.lang = 'es-ES';
            synth.speak(utterance);
            return true;
        } catch (error) {
            return false;
        }
    }
    """
)
private external fun jsSpeak(text: String): Boolean

/**
 * Detiene cualquier locucion en curso. Silencioso si no hay API disponible.
 */
@JsFun(
    """
    () => {
        if (typeof window === 'undefined' || !('speechSynthesis' in window)) {
            return false;
        }
        try {
            window.speechSynthesis.cancel();
            return true;
        } catch (error) {
            return false;
        }
    }
    """
)
private external fun jsStop(): Boolean
