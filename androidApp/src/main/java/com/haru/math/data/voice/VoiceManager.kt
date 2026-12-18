package com.haru.math.data.voice

import android.content.Context
import com.haru.math.domain.tutor.HaruEmotion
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
 * Fachada única de salida de voz.
 *
 * Toda la voz neuronal de Haru pasa por `BFF_TTS`: el gateway custodia la clave
 * de ElevenLabs, aplica caché y recibe la sesión activa. `NativeTtsEngine` queda
 * reservado como único fallback automático dentro de [BffTtsVoiceOutput] ante
 * error de red, timeout o servidor del BFF.
 *
 * Además coordina la pausa mutua con el micrófono: hablar cancela la escucha y
 * abrir el micrófono detiene cualquier reproducción en curso.
 */
class VoiceManager(
    context: Context,
    private val bffTts: BffTtsVoiceOutput,
    private val native: NativeTtsEngine = NativeTtsEngine(context),
    private val coordination: VoiceCoordination = VoiceCoordination(),
) : VoiceOutput {

    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking

    private val _lastEngine = MutableStateFlow("NONE")
    /** Motor usado en la última reproducción: BFF_TTS o NATIVE_FALLBACK. */
    val lastEngine: StateFlow<String> = _lastEngine

    /** true mientras Haru está hablando; el micrófono debe permanecer cerrado. */
    val isSpeaking: Boolean get() = _speaking.value

    /** Coordinación compartida con el listener de voz nativo. */
    val voiceCoordination: VoiceCoordination get() = coordination

    override fun speak(
        text: String,
        emotion: HaruEmotion,
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit,
    ) {
        beginSpeech()
        bffTts.speak(text, emotion, onAmplitude, finishCallback(onAmplitude, onDone))
    }

    override fun playTest(onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        beginSpeech()
        bffTts.playTest(onAmplitude, finishCallback(onAmplitude, onDone))
    }

    override fun speakReply(raw: String, onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        beginSpeech()
        bffTts.speakReply(raw, onAmplitude, finishCallback(onAmplitude, onDone))
    }

    private fun beginSpeech() {
        stop()
        _lastEngine.value = when (VoiceRoutingPolicy.route()) {
            VoiceRoute.BFF_TTS -> "BFF_TTS"
            VoiceRoute.ELEVEN_LABS -> "BFF_TTS"
            VoiceRoute.NATIVE_FALLBACK -> "NATIVE_FALLBACK"
        }
        coordination.onSpeechStarted()
        _speaking.value = true
    }

    /** Lo marca [BffTtsVoiceOutput] cuando el BFF falla y entra el TTS nativo. */
    fun markNativeFallback() {
        _lastEngine.value = "NATIVE_FALLBACK"
    }

    private fun finishCallback(
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit,
    ): () -> Unit = {
        _speaking.value = false
        coordination.onSpeechEnded()
        onAmplitude(0f)
        onDone()
    }

    override fun stop() {
        bffTts.stop()
        native.stop()
        _speaking.value = false
        coordination.onSpeechEnded()
    }

    fun shutdown() {
        stop()
        native.shutdown()
    }
}
