package com.haru.math.data.voice

import android.content.Context
import android.media.MediaPlayer
import android.util.Log
import com.haru.math.data.voice.BffTtsClient
import com.haru.math.domain.ports.IOResult
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.VoiceOutput
import com.haru.math.state.SyntheticEnvelope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * Adaptador de salida de voz utilizando el cliente BFF TTS.
 * Solicita la sintesis de audio al gateway BFF y reproduce el MP3 resultante mediante MediaPlayer,
 * modulando la amplitud con SyntheticEnvelope para el movimiento de la boca del avatar.
 * En caso de falla o error de red, realiza un fallback transparente hacia el TTS nativo.
 */
class BffTtsVoiceOutput(
    context: Context,
    private val bffTtsClient: BffTtsClient = BffTtsClient(),
    private val nativeFallback: () -> NativeTtsEngine,
    private val onError: (String) -> Unit = {},
) : VoiceOutput {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var player: MediaPlayer? = null
    private var amplitudeJob: Job? = null
    private var onAmplitudeCb: ((Float) -> Unit)? = null

    override fun speak(
        text: String,
        emotion: HaruEmotion,
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit,
    ) {
        stop()
        scope.launch {
            when (val result = bffTtsClient.synthesize(text, emotion)) {
                is IOResult.Success -> {
                    try {
                        playBytes(result.data, text, onAmplitude, onDone)
                    } catch (e: Exception) {
                        Log.w(TAG, "Error reproduciendo audio de BFF TTS: " + e.message)
                        onError("Fallo al reproducir audio de BFF TTS")
                        nativeFallback().speak(text, emotion, onAmplitude, onDone)
                    }
                }
                is IOResult.Error -> {
                    Log.w(TAG, "BFF TTS fallo (" + result.message + "); usando fallback nativo")
                    onError("BFF TTS no disponible: " + result.message)
                    nativeFallback().speak(text, emotion, onAmplitude, onDone)
                }
            }
        }
    }

    private fun playBytes(
        bytes: ByteArray,
        text: String,
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit,
    ) {
        val file = File(appContext.cacheDir, "bff_tts_hint.mp3")
        file.writeBytes(bytes)
        onAmplitudeCb = onAmplitude

        val estimatedDuration = (text.length * 62L).coerceIn(700L, 9_000L)
        player = MediaPlayer().apply {
            setDataSource(file.path)
            setOnPreparedListener {
                start()
                amplitudeJob?.cancel()
                amplitudeJob = scope.launch {
                    val startTime = System.currentTimeMillis()
                    while (true) {
                        val elapsed = System.currentTimeMillis() - startTime
                        if (elapsed >= estimatedDuration) break
                        onAmplitude(SyntheticEnvelope.value(elapsed, text))
                        delay(55)
                    }
                }
            }
            setOnCompletionListener {
                amplitudeJob?.cancel()
                amplitudeJob = null
                onAmplitude(0f)
                onAmplitudeCb = null
                onDone()
            }
            setOnErrorListener { _, _, _ ->
                amplitudeJob?.cancel()
                amplitudeJob = null
                onAmplitude(0f)
                onAmplitudeCb = null
                onDone()
                false
            }
            prepareAsync()
        }
    }

    override fun playTest(onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        nativeFallback().playTest(onAmplitude, onDone)
    }

    override fun speakReply(raw: String, onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        nativeFallback().speakReply(raw, onAmplitude, onDone)
    }

    override fun stop() {
        amplitudeJob?.cancel()
        runCatching { player?.stop() }
        player?.release()
        player = null
    }

    private companion object {
        const val TAG = "HaruBffVoice"
    }
}
