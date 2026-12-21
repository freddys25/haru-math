package com.haru.math.webApp.voice

import com.haru.math.data.voice.BffTtsClient
import com.haru.math.domain.ports.IOResult
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.VoiceOutput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Salida de voz web basada en BFF TTS.
 *
 * Solicita audio al BFF y lo reproduce en el navegador. Los bytes se envian
 * como base64 (tipo String, soportado por interop wasm) para evitar limites
 * de ByteArray en @JsFun. Si falla, degrada en silencio y notifica fallback.
 */
class WebBffVoiceOutput(
    private val bffTtsClient: BffTtsClient = BffTtsClient(),
    private val onError: (String) -> Unit = {},
    private val onFallback: () -> Unit = {},
) : VoiceOutput {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var amplitudeJob: Job? = null
    private var speaking: Boolean = false

    override fun speak(
        text: String,
        emotion: HaruEmotion,
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit,
    ) {
        stop()
        val clean = text.trim()
        if (clean.isBlank()) {
            onAmplitude(0f)
            onDone()
            return
        }
        speaking = true
        scope.launch {
            when (val result = bffTtsClient.synthesize(clean, emotion)) {
                is IOResult.Success -> playBytes(result.data, onAmplitude, onDone)
                is IOResult.Error -> {
                    onError("BFF TTS no disponible: ${result.message}")
                    onFallback()
                    onAmplitude(0f)
                    speaking = false
                    onDone()
                }
            }
        }
    }

    override fun playTest(onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        speak("Hola! Soy Haru, tu amigo de matematicas.", HaruEmotion.EUFORIA, onAmplitude, onDone)
    }

    override fun speakReply(raw: String, onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        val (text, emotion) = extractReply(raw)
        speak(text, emotion, onAmplitude, onDone)
    }

    private fun extractReply(raw: String): Pair<String, HaruEmotion> {
        val clean = raw.trim()
        val emotion = when {
            clean.contains("felic", ignoreCase = true) -> HaruEmotion.EUFORIA
            clean.contains("bien", ignoreCase = true) -> HaruEmotion.ANIMO_CURIOSO
            clean.contains("intent", ignoreCase = true) -> HaruEmotion.EMPATIA_SUAVE
            else -> HaruEmotion.ANIMO_CURIOSO
        }
        return clean to emotion
    }

    @OptIn(ExperimentalEncodingApi::class)
    private fun playBytes(bytes: ByteArray, onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        val base64 = Base64.encode(bytes)
        val durationMs = jsPlayAudioBase64(base64) { ok, err ->
            amplitudeJob?.cancel()
            amplitudeJob = null
            speaking = false
            onAmplitude(0f)
            if (!ok && err.isNotBlank()) onError(err)
            onDone()
        }
        if (durationMs <= 0.0) {
            speaking = false
            onAmplitude(0f)
            onFallback()
            onDone()
            return
        }
        amplitudeJob = scope.launch {
            val total = durationMs.toLong().coerceAtLeast(200L)
            var elapsed = 0L
            while (speaking && elapsed < total) {
                val p = (elapsed.toDouble() / total.toDouble()).coerceIn(0.0, 1.0)
                val amp = when {
                    p < 0.2 -> (p * 5.0)
                    p > 0.8 -> ((1.0 - p) * 5.0)
                    else -> 1.0
                }.toFloat().coerceIn(0f, 1f)
                onAmplitude(amp)
                delay(50)
                elapsed += 50
            }
        }
    }

    override fun stop() {
        amplitudeJob?.cancel()
        amplitudeJob = null
        speaking = false
        jsStopAudio()
    }
}

@JsFun(
    """
    (base64, onDone) => {
        try {
            const binary = atob(base64);
            const bytes = new Uint8Array(binary.length);
            for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
            const blob = new Blob([bytes], { type: 'audio/mpeg' });
            const url = URL.createObjectURL(blob);
            const audio = new Audio(url);
            window.__haruAudio = audio;
            let finished = false;
            const finish = (ok, err) => {
                if (finished) return;
                finished = true;
                try { URL.revokeObjectURL(url); } catch(e) {}
                if (window.__haruAudio === audio) window.__haruAudio = null;
                onDone(ok, err || '');
            };
            audio.onended = () => finish(true, '');
            audio.onerror = () => finish(false, 'Error reproduciendo audio en navegador');
            const p = audio.play();
            if (p && p.catch) p.catch(() => finish(false, 'Reproduccion bloqueada por el navegador'));
            return 2000;
        } catch (e) {
            onDone(false, 'Audio web no disponible');
            return 0;
        }
    }
    """
)
private external fun jsPlayAudioBase64(base64: String, onDone: (Boolean, String) -> Unit): Double

@JsFun(
    """
    () => {
        try {
            if (window.__haruAudio) {
                window.__haruAudio.pause();
                window.__haruAudio.currentTime = 0;
                window.__haruAudio = null;
            }
        } catch (e) {}
    }
    """
)
private external fun jsStopAudio()
