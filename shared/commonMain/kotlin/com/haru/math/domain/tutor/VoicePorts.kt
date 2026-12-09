package com.haru.math.domain.tutor

/** Entrada de voz del niño. La implementación por defecto no necesita Vosk ni GMS. */
interface SpeechInput {
    val available: Boolean
    fun startListening()
    /** 0..1,para mover la boca del avatar mientras el niño habla. */
    fun amplitude(): Float
    suspend fun stopAndTranscribe(): SpeechResult

    /** Espera a que termine la captura por silencio. Por defecto se detiene manualmente. */
    suspend fun awaitTranscript(): SpeechResult = stopAndTranscribe()

    fun close()
}

data class SpeechResult(
    val transcript: String?,
    /** Motivo por el que no hay transcripción; se muestra con cariño al niño. */
    val note: String = "",
)

/** Salida de voz de Haru. La amplitud alimenta el lip-sync. */
interface VoiceOutput {
    fun speak(
        text: String,
        emotion: HaruEmotion,
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit = {},
    )
    fun stop()
    
    /** Prueba parental: saluda con euforia y alimenta el lip-sync del avatar. */
    fun playTest(
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit = {},
    )
    
    /** Habla una respuesta cruda de Gemini, extrayendo su etiqueta emocional. */
    fun speakReply(
        raw: String,
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit = {},
    )
}

/** Puente hacia HaruAvatarWidget, desacoplado de Compose. */
interface AvatarController {
    fun setEmotion(emotion: HaruEmotion)
    fun setMouthAmplitude(value: Float)
    fun setEyeTarget(x: Float, y: Float)
    fun setListening(active: Boolean)
}