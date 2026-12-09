package com.haru.math.data.voice

import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.HaruPromptBuilder
import com.haru.math.domain.tutor.TutorReply
import com.haru.math.domain.tutor.VoiceOutput
import com.haru.math.state.SyntheticEnvelope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/** TextToSpeech nativo en español, sin Google Play Services. */
class NativeTtsEngine(context: Context) : VoiceOutput {
    private val promptBuilder = HaruPromptBuilder()

    private var tts: TextToSpeech? = null
    private var ready = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var amplitudeJob: Job? = null
    private var pendingAmplitude: ((Float) -> Unit)? = null
    private var pendingDone: (() -> Unit)? = null

    private val _selectedVoiceName = MutableStateFlow("")
    /** Voz femenina española efectivamente seleccionada, para los logs QA. */
    val selectedVoiceName: StateFlow<String> = _selectedVoiceName

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = tts?.setLanguage(Locale("es", "ES")) != TextToSpeech.LANG_MISSING_DATA
                tts?.let(::selectBestFemaleSpanishVoice)?.let { selected ->
                    tts?.setVoice(selected)
                    _selectedVoiceName.value = selected.name
                }
                tts?.setPitch(FEMALE_BASE_PITCH)
                tts?.setSpeechRate(rateFor(HaruEmotion.EXPLICANDO))
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) {
                        amplitudeJob?.cancel()
                        pendingAmplitude?.invoke(0f)
                        pendingDone?.invoke()
                    }
                    override fun onError(utteranceId: String?) {
                        amplitudeJob?.cancel()
                        pendingAmplitude?.invoke(0f)
                        pendingDone?.invoke()
                    }
                    @Deprecated("Método obsoleto de TextToSpeech")
                    override fun onError(utteranceId: String?, errorCode: Int) = onError(utteranceId)
                })
            }
        }
    }

    /**
     * Elige una voz española femenina. Las voces sin etiqueta de género se dejan
     * como fallback y se compensan con [FEMALE_BASE_PITCH].
     */
    fun selectBestFemaleSpanishVoice(engine: TextToSpeech): Voice? = engine.voices
        ?.filter { it.locale?.language?.startsWith("es", ignoreCase = true) == true }
        ?.filterNot { voice -> maleMarkers.any { voice.matches(it) } }
        ?.sortedWith(
            compareByDescending<Voice> { voice -> femaleMarkers.count { voice.matches(it) } }
                .thenBy { it.name },
        )
        ?.firstOrNull()

    private fun Voice.matches(marker: String): Boolean =
        name.contains(marker, ignoreCase = true) || features.any { it.contains(marker, ignoreCase = true) }

    /** Velocidad según la emoción: explicar despacio, celebrar rápido. */
    private fun rateFor(emotion: HaruEmotion): Float = when (emotion) {
        HaruEmotion.EUFORIA -> 1.06f
        HaruEmotion.ANIMO_CURIOSO -> 1.02f
        HaruEmotion.EXPLICANDO -> 0.90f
        HaruEmotion.EMPATIA_SUAVE -> 0.86f
        HaruEmotion.CELEBRACION_NIVEL -> 1.12f
    }

    /** Rango femenino juvenil: 1.06 (empatía) a 1.22 (euforia), base 1.15. */
    private fun pitchFor(emotion: HaruEmotion): Float = when (emotion) {
        HaruEmotion.EUFORIA -> 1.22f
        HaruEmotion.ANIMO_CURIOSO -> 1.15f
        HaruEmotion.EXPLICANDO -> 1.12f
        HaruEmotion.EMPATIA_SUAVE -> 1.06f
        HaruEmotion.CELEBRACION_NIVEL -> 1.22f
    }

    override fun speak(
        text: String,
        emotion: HaruEmotion,
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit,
    ) {
        amplitudeJob?.cancel()
        pendingAmplitude = onAmplitude
        pendingDone = onDone
        if (ready) {
            tts?.setPitch(pitchFor(emotion))
            tts?.setSpeechRate(rateFor(emotion))
            val utteranceId = "haru-${SystemClock.elapsedRealtime()}"
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), utteranceId)
        } else {
            scope.launch {
                val estimated = (text.length * 62L).coerceIn(700L, 9_000L)
                delay(estimated)
                onDone()
            }
        }

        val estimatedDuration = (text.length * 62L).coerceIn(700L, 9_000L)
        amplitudeJob = scope.launch {
            val start = SystemClock.elapsedRealtime()
            while (true) {
                val elapsed = SystemClock.elapsedRealtime() - start
                if (elapsed >= estimatedDuration) break
                onAmplitude(SyntheticEnvelope.value(elapsed, text))
                delay(55)
            }
            onAmplitude(0f)
        }
    }

    override fun stop() {
        amplitudeJob?.cancel()
        tts?.stop()
    }

    fun shutdown() {
        stop()
        tts?.shutdown()
        tts = null
    }

    override fun playTest(onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        speak(
            text = "¡Hola! Soy Haru. Tu voz suena muy bien.",
            emotion = HaruEmotion.EUFORIA,
            onAmplitude = onAmplitude,
            onDone = onDone,
        )
    }

    override fun speakReply(raw: String, onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        val reply: TutorReply = promptBuilder.parseReply(raw)
        speak(reply.text, reply.emotion, onAmplitude, onDone)
    }

    private companion object {
        const val FEMALE_BASE_PITCH = 1.15f
        val femaleMarkers = listOf(
            "female", "femenina", "eea", "eec", "sfb",
            "monica", "paulina", "lucia", "helena", "sabina", "laura",
        )
        val maleMarkers = listOf(
            "male", "masculina", "eed", "sfg",
            "jorge", "carlos", "diego", "enrique",
        )
    }
}
