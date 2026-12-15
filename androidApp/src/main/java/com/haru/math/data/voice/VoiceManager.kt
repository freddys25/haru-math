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
    ELEVEN_LABS,
    BFF_TTS;

    companion object {
        fun fromStored(value: String?): VoiceMode =
            runCatching { valueOf(value.orEmpty()) }.getOrDefault(SYSTEM)
    }
}

/**
 * Fachada unica de salida de voz.
 *
 * ElevenLabs se usa solo cuando los padres lo eligen y la clave esta configurada.
 * BFF_TTS utiliza el gateway Ktor para TTS neuronal sin exponer claves.
 * Si no hay clave, falla la red o se agota la cuota, se cae silenciosamente al
 * TextToSpeech nativo en espanol, modulando pitch y speechRate segun [EMOCION:...].
 * El TTS nativo prioriza voces femeninas espanolas; ElevenLabs ordena primero
 * las voces con labels.gender = female en el selector parental.
 */
class VoiceManager(
    context: Context,
    private val modeProvider: () -> VoiceMode,
    private val elevenLabs: ElevenLabsVoiceOutput,
    private val bffTts: BffTtsVoiceOutput,
    private val useElevenLabsProvider: () -> Boolean = { modeProvider() == VoiceMode.ELEVEN_LABS },
    private val useBffTtsProvider: () -> Boolean = { modeProvider() == VoiceMode.BFF_TTS },
    private val native: NativeTtsEngine = NativeTtsEngine(context),
    private val promptBuilder: HaruPromptBuilder = HaruPromptBuilder(),
) : VoiceOutput {

    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking

    private val _lastEngine = MutableStateFlow("NONE")
    /** Motor usado en la ultima reproduccion: ELEVEN_LABS, BFF_TTS o NATIVE:<voice>. */
    val lastEngine: StateFlow<String> = _lastEngine

    /** true mientras Haru esta hablando; el microfono debe permanecer cerrado. */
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
        val selected = selectVoiceOutput(tenLabsConfigured = useElevenLabsProvider() && elevenLabs.isConfigured())
        val engineName = _lastEngine.value
        _lastEngine.value = engineName
        selected.speak(text, emotion, onAmplitude, done)
    }

    private fun selectVoiceOutput(tenLabsConfigured: Boolean): VoiceOutput {
        val useBff = useBffTtsProvider()
        val useEleven = tenLabsConfigured
        return when {
            useBff -> {
                _lastEngine.value = "BFF_TTS"
                bffTts
            }
            useEleven -> {
                _lastEngine.value = "ELEVEN_LABS"
                elevenLabs
            }
            else -> {
                _lastEngine.value = "NATIVE:" + naturalSelectedVoiceName()
                native
            }
        }
    }

    private fun naturalSelectedVoiceName(): String = native.selectedVoiceName.value.ifBlank { "system" }

    override fun playTest(onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        stop()
        _speaking.value = true
        val done = {
            _speaking.value = false
            onAmplitude(0f)
            onDone()
        }
        val select = selectVoiceOutput(tenLabsConfigured = useElevenLabsProvider() && elevenLabs.isConfigured())
        select.playTest(onAmplitude, done)
    }

    override fun speakReply(raw: String, onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        stop()
        _speaking.value = true
        val done = {
            _speaking.value = false
            onAmplitude(0f)
            onDone()
        }
        val select = selectVoiceOutput(tenLabsConfigured = useElevenLabsProvider() && elevenLabs.isConfigured())
        select.speakReply(raw, onAmplitude, done)
    }

    override fun stop() {
        elevenLabs.stop()
        bffTts.stop()
        native.stop()
        _speaking.value = false
    }

    fun shutdown() {
        stop()
        native.shutdown()
    }
}
