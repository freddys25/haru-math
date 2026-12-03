package com.haru.math.data.voice

import android.content.Context
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.HaruPromptBuilder
import com.haru.math.domain.tutor.TutorReply
import com.haru.math.domain.tutor.VoiceOutput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Origen elegido por los padres en la tarjeta "Voz de Haru (Opcional)". */
enum class VoiceMode {
    SYSTEM,
    ELEVEN_LABS;

    companion object {
        fun fromStored(value: String?): VoiceMode =
            runCatching { valueOf(value.orEmpty()) }.getOrDefault(SYSTEM)
    }
}

/**
 * Fachada única de salida de voz.
 *
 * ElevenLabs se usa solo cuando los padres lo eligen y la clave está configurada.
 * Si no hay clave, falla la red o se agota la cuota, se cae silenciosamente al
 * TextToSpeech nativo en español, modulando pitch y speechRate según [EMOCION:...].
 * El TTS nativo prioriza voces femeninas españolas; ElevenLabs ordena primero
 * las voces con labels.gender = female en el selector parental.
 */
class VoiceManager(
    context: Context,
    private val modeProvider: () -> VoiceMode,
    private val elevenLabs: ElevenLabsVoiceOutput,
    private val useElevenLabsProvider: () -> Boolean = { modeProvider() == VoiceMode.ELEVEN_LABS },
    private val native: NativeTtsEngine = NativeTtsEngine(context),
    private val promptBuilder: HaruPromptBuilder = HaruPromptBuilder(),
) : VoiceOutput {

    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking

    private val _lastEngine = MutableStateFlow("NONE")
    /** Motor usado en la última reproducción: ELEVEN_LABS o NATIVE:<voice>. */
    val lastEngine: StateFlow<String> = _lastEngine

    /** true mientras Haru está hablando; el micrófono debe permanecer cerrado. */
    val isSpeaking: Boolean get() = _speaking.value

    override fun speak(
        text: String,
        emotion: HaruEmotion,
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit,
    ) {
        stop()
        _speaking.value = true
        val done = {
            _speaking.value = false
            onAmplitude(0f)
            onDone()
        }
        val useElevenLabs = useElevenLabsProvider() && elevenLabs.isConfigured()
        val selected = if (useElevenLabs) elevenLabs else native
        _lastEngine.value = if (useElevenLabs) {
            "ELEVEN_LABS"
        } else {
            "NATIVE:${native.selectedVoiceName.value.ifBlank { "system" }}"
        }
        selected.speak(text, emotion, onAmplitude, done)
    }

    /**
     * Frase pedagógica corta del nivel (bienvenida, enunciado, conteo o feedback).
     * Usa exactamente la misma ruta de voz femenina y lip-sync que el resto de Haru.
     */
    fun speakLesson(
        text: String,
        emotion: HaruEmotion,
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit = {},
    ) {
        speak(text, emotion, onAmplitude, onDone)
    }

    /** Habla una respuesta cruda de Gemini, extrayendo su etiqueta emocional. */
    fun speakReply(raw: String, onAmplitude: (Float) -> Unit, onDone: () -> Unit = {}) {
        val reply: TutorReply = promptBuilder.parseReply(raw)
        speak(reply.text, reply.emotion, onAmplitude, onDone)
    }

    /** Prueba parental: saluda con euforia y alimenta el lip-sync del avatar. */
    fun playTest(onAmplitude: (Float) -> Unit, onDone: () -> Unit = {}) {
        speak(
            text = "¡Hola! Soy Haru. Tu voz suena muy bien.",
            emotion = HaruEmotion.EUFORIA,
            onAmplitude = onAmplitude,
            onDone = onDone,
        )
    }

    override fun stop() {
        elevenLabs.stop()
        native.stop()
        _speaking.value = false
    }

    fun shutdown() {
        stop()
        native.shutdown()
    }
}
