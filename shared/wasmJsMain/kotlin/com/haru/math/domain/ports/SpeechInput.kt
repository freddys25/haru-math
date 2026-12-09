package com.haru.math.domain.ports

/**
 * Implementacion wasmJs de SpeechInput sobre Web Speech API (SpeechRecognition).
 *
 * El puente JS vive encapsulado aqui; commonMain solo ve el contrato expect.
 *
 * Degradacion segura: si no existe `window` (Node.js) o el navegador no expone
 * `SpeechRecognition` / `webkitSpeechRecognition`, `isSupported()` retorna
 * `false`, `startListening()` no hace nada y nada lanza. La web mantiene la
 * entrada por teclado y botones (RN-04, RN-10).
 *
 * No se captura ni almacena audio: el reconocimiento lo gestiona el navegador
 * y esta capa solo crea, arranca y detiene la sesion.
 */
actual object SpeechInput {

    private var listening = false
    private var recognition: JsAny? = null

    /**
     * Deteccion honesta de la API de reconocimiento de voz del navegador.
     *
     * Es una capacidad de plataforma y no forma parte del contrato comun; la
     * UI web puede usarla para decidir si muestra el control de microfono.
     */
    fun isSupported(): Boolean = jsRecognitionSupported()

    actual fun startListening() {
        if (listening) {
            return
        }
        val session = recognition ?: jsCreateRecognition().also { recognition = it }
        if (session == null) {
            listening = false
            return
        }
        listening = jsStartRecognition(session)
    }

    actual fun stopListening() {
        if (!listening) {
            return
        }
        jsStopRecognition(recognition)
        listening = false
    }

    actual fun isListening(): Boolean = listening
}

/**
 * Crea una sesion de reconocimiento en es-ES. Retorna `null` cuando la API no
 * existe (Node.js o navegadores sin soporte) o si la construccion falla.
 */
@JsFun(
    """
    () => {
        if (typeof window === 'undefined') {
            return null;
        }
        const Recognition = window.SpeechRecognition || window.webkitSpeechRecognition;
        if (typeof Recognition !== 'function') {
            return null;
        }
        try {
            const session = new Recognition();
            session.lang = 'es-ES';
            session.interimResults = false;
            session.continuous = false;
            return session;
        } catch (error) {
            return null;
        }
    }
    """
)
private external fun jsCreateRecognition(): JsAny?

/**
 * Arranca la sesion. Retorna `true` solo si `start()` no lanzo.
 */
@JsFun(
    """
    (session) => {
        if (session === null || session === undefined) {
            return false;
        }
        try {
            session.start();
            return true;
        } catch (error) {
            return false;
        }
    }
    """
)
private external fun jsStartRecognition(session: JsAny?): Boolean

/**
 * Detiene la sesion. Silencioso si ya termino o no hay sesion.
 */
@JsFun(
    """
    (session) => {
        if (session === null || session === undefined) {
            return false;
        }
        try {
            session.stop();
            return true;
        } catch (error) {
            return false;
        }
    }
    """
)
private external fun jsStopRecognition(session: JsAny?): Boolean

/**
 * Comprueba la existencia de la API sin construirla.
 */
@JsFun(
    """
    () => {
        if (typeof window === 'undefined') {
            return false;
        }
        return typeof (window.SpeechRecognition || window.webkitSpeechRecognition) === 'function';
    }
    """
)
private external fun jsRecognitionSupported(): Boolean
