package com.haru.math.data.voice

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaPlayer
import android.util.Log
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
import java.nio.ByteBuffer

/**
 * Salida de voz basada en `BFF_TTS`. Solicita MP3 al gateway (con la sesion
 * activa), lo reproduce con `MediaPlayer` y mueve la boca del avatar con una
 * envolvente RMS real decodificada del propio audio.
 *
 * `SyntheticEnvelope` solo se usa si la decodificacion falla. El TTS nativo es
 * el unico fallback, y solo ante error de red, timeout o servidor del BFF.
 */
class BffTtsVoiceOutput(
    context: Context,
    private val bffTtsClient: BffTtsClient = BffTtsClient(),
    private val nativeFallback: () -> NativeTtsEngine,
    private val onError: (String) -> Unit = {},
    private val onFallback: () -> Unit = {},
) : VoiceOutput {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var player: MediaPlayer? = null
    private var amplitudeJob: Job? = null
    private var amplitudeCallback: ((Float) -> Unit)? = null
    private val playbackEnvelope = PlaybackEnvelope()
    private var activeEnvelope: FloatArray = FloatArray(0)
    private var useSyntheticEnvelope = true
    private var finished = true

    override fun speak(
        text: String,
        emotion: HaruEmotion,
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit,
    ) {
        speakWithBff(text, emotion, onAmplitude, onDone)
    }

    override fun playTest(onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        val (text, emotion) = VoiceRoutingPolicy.playTest()
        speakWithBff(text, emotion, onAmplitude, onDone)
    }

    override fun speakReply(raw: String, onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        val reply = VoiceRoutingPolicy.resolveReply(raw)
        speakWithBff(reply.text, reply.emotion, onAmplitude, onDone)
    }

    private fun speakWithBff(
        text: String,
        emotion: HaruEmotion,
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit,
    ) {
        stop()
        if (text.isBlank()) {
            onAmplitude(0f)
            onDone()
            return
        }
        scope.launch {
            when (val result = bffTtsClient.synthesize(text, emotion)) {
                is IOResult.Success -> try {
                    playBytes(result.data, text, onAmplitude, onDone)
                } catch (error: Exception) {
                    Log.w(TAG, "Fallo reproduciendo audio BFF: " + error.message)
                    fallbackToNative(text, emotion, onAmplitude, onDone)
                }
                is IOResult.Error -> {
                    Log.w(TAG, "BFF TTS no disponible: " + result.message)
                    fallbackToNative(text, emotion, onAmplitude, onDone)
                }
            }
        }
    }

    private fun fallbackToNative(
        text: String,
        emotion: HaruEmotion,
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit,
    ) {
        onError("BFF TTS no disponible; usando voz nativa")
        onFallback()
        nativeFallback().speak(text, emotion, onAmplitude, onDone)
    }

    private fun playBytes(
        bytes: ByteArray,
        text: String,
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit,
    ) {
        val decoded = runCatching { decodeEnvelope(bytes) }.getOrNull()
        useSyntheticEnvelope = decoded == null || decoded.isEmpty()
        activeEnvelope = decoded ?: FloatArray(0)
        playbackEnvelope.close()
        amplitudeCallback = onAmplitude
        finished = false

        val file = File.createTempFile("haru_bff_tts_", ".mp3", appContext.cacheDir)
        file.writeBytes(bytes)

        player = MediaPlayer().apply {
            setDataSource(file.path)
            setOnPreparedListener {
                start()
                amplitudeJob?.cancel()
                amplitudeJob = scope.launch {
                    val startedAt = System.currentTimeMillis()
                    while (player?.isPlaying == true) {
                        val elapsed = System.currentTimeMillis() - startedAt
                        val amplitude = if (useSyntheticEnvelope) {
                            SyntheticEnvelope.value(elapsed, text)
                        } else {
                            playbackEnvelope.update((player?.currentPosition ?: 0).toLong(), activeEnvelope)
                            playbackEnvelope.value
                        }
                        onAmplitude(amplitude.coerceIn(0f, 1f))
                        delay(AMPLITUDE_TICK_MS)
                    }
                    playbackEnvelope.close()
                    onAmplitude(0f)
                }
            }
            setOnCompletionListener { finishPlayback(onAmplitude, onDone) }
            setOnErrorListener { _, _, _ ->
                finishPlayback(onAmplitude, onDone)
                false
            }
            prepareAsync()
        }
    }

    private fun finishPlayback(onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        if (finished) return
        finished = true
        amplitudeJob?.cancel()
        amplitudeJob = null
        playbackEnvelope.close()
        onAmplitude(0f)
        amplitudeCallback = null
        onDone()
    }

    /** Decodifica el MP3 del BFF a PCM16 y construye la envolvente RMS por ventanas. */
    private fun decodeEnvelope(bytes: ByteArray): FloatArray? {
        val file = File.createTempFile("haru_bff_decode_", ".mp3", appContext.cacheDir)
        try {
            file.writeBytes(bytes)
            val extractor = MediaExtractor()
            extractor.setDataSource(file.path)
            val track = (0 until extractor.trackCount).firstOrNull { index ->
                extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: run {
                extractor.release()
                return null
            }
            val format = extractor.getTrackFormat(track)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: run {
                extractor.release()
                return null
            }
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            extractor.selectTrack(track)

            val codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()
            val info = MediaCodec.BufferInfo()
            val pcm = PcmAccumulator()
            var inputEnded = false
            var outputEnded = false
            try {
                while (!outputEnded) {
                    if (!inputEnded) {
                        val inputIndex = codec.dequeueInputBuffer(DECODE_TIMEOUT_US)
                        if (inputIndex >= 0) {
                            val input = codec.getInputBuffer(inputIndex) ?: break
                            input.clear()
                            val size = extractor.readSampleData(input, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(
                                    inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                                )
                                inputEnded = true
                            } else {
                                codec.queueInputBuffer(inputIndex, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                    when (val outputIndex = codec.dequeueOutputBuffer(info, DECODE_TIMEOUT_US)) {
                        MediaCodec.INFO_TRY_AGAIN_LATER,
                        MediaCodec.INFO_OUTPUT_FORMAT_CHANGED,
                        MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED -> Unit
                        else -> if (outputIndex >= 0) {
                            val output: ByteBuffer? = codec.getOutputBuffer(outputIndex)
                            if (output != null && info.size > 1 &&
                                info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM == 0
                            ) {
                                output.position(info.offset)
                                output.limit(info.offset + info.size)
                                val samples = ShortArray(info.size / 2)
                                output.asShortBuffer().get(samples)
                                pcm.append(samples)
                            }
                            val reachedEnd = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                            codec.releaseOutputBuffer(outputIndex, false)
                            if (reachedEnd) outputEnded = true
                        }
                    }
                }
            } finally {
                runCatching { codec.stop() }
                codec.release()
                extractor.release()
            }
            return if (pcm.size == 0) null else RmsEnvelope.fromPcm16(pcm.toArray(), sampleRate)
        } finally {
            runCatching { file.delete() }
        }
    }

    override fun stop() {
        amplitudeJob?.cancel()
        amplitudeJob = null
        playbackEnvelope.close()
        val current = player
        player = null
        if (current != null) {
            runCatching { current.stop() }
            runCatching { current.release() }
        }
        amplitudeCallback = null
    }

    private class PcmAccumulator {

        private var data = ShortArray(INITIAL_SAMPLES)

        var size: Int = 0
            private set

        fun append(samples: ShortArray) {
            ensureCapacity(samples.size)
            samples.copyInto(data, size)
            size += samples.size
        }

        fun toArray(): ShortArray = data.copyOf(size)

        private fun ensureCapacity(extra: Int) {
            if (size + extra <= data.size) return
            val needed = maxOf(data.size * 2, size + extra)
            data = data.copyOf(needed)
        }

        private companion object {
            const val INITIAL_SAMPLES = 8_192
        }
    }

    private companion object {
        const val TAG = "HaruBffVoice"
        const val AMPLITUDE_TICK_MS = 45L
        const val DECODE_TIMEOUT_US = 10_000L
    }
}
