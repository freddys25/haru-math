package com.haru.math.webApp.voice

import com.haru.math.data.voice.BffTtsClient
import com.haru.math.domain.ports.IOResult
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.VoiceOutput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Salida de voz web basada en BFF TTS y Web Audio API.
 *
 * Decodifica el MP3 del BFF con AudioContext.decodeAudioData y mide la amplitud
 * real con un AnalyserNode (fftSize 256, getFloatTimeDomainData) en cada frame.
 * Expone speechRms normalizado 0..1 para el lip-sync del avatar 2.5D.
 *
 * Si Web Audio no esta disponible o falla (politicas de autoplay, navegador
 * sin soporte), degrada a reproduccion <audio> estandar sin romper POST /tts
 * y manteniendo speechRms en 0f.
 */
class WebBffVoiceOutput(
    private val bffTtsClient: BffTtsClient = BffTtsClient(),
    private val onError: (String) -> Unit = {},
    private val onFallback: () -> Unit = {},
) : VoiceOutput {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _speechRms = MutableStateFlow(0f)
    val speechRms: StateFlow<Float> = _speechRms.asStateFlow()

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
                    speaking = false
                    _speechRms.value = 0f
                    onAmplitude(0f)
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
        val started = jsPlayMp3WithAnalyser(
            base64,
            onRms = { rms ->
                val normalized = rms.coerceIn(0f, 1f)
                _speechRms.value = normalized
                onAmplitude(normalized)
            },
            onDone = { ok, err ->
                speaking = false
                _speechRms.value = 0f
                onAmplitude(0f)
                if (!ok) onFallback()
                if (!ok && err.isNotBlank()) onError(err)
                onDone()
            },
        )
        if (!started) {
            speaking = false
            _speechRms.value = 0f
            onAmplitude(0f)
            onFallback()
            onDone()
        }
    }

    override fun stop() {
        speaking = false
        _speechRms.value = 0f
        jsStopMp3WithAnalyser()
    }
}

@JsFun(
    """
    (base64, onRms, onDone) => {
        const cleanup = () => {
            const cur = window.__haruWebAudio;
            window.__haruWebAudio = null;
            if (!cur) return;
            if (cur.rafId) { try { cancelAnimationFrame(cur.rafId); } catch(e) {} }
            if (cur.source) { try { cur.source.stop(); } catch(e) {} }
            if (cur.audio) {
                try { cur.audio.pause(); cur.audio.currentTime = 0; } catch(e) {}
            }
            if (cur.url) { try { URL.revokeObjectURL(cur.url); } catch(e) {} }
        };
        cleanup();

        let finished = false;
        const finish = (ok, err) => {
            if (finished) return;
            finished = true;
            onRms(0);
            onDone(ok, err || '');
        };

        let blob;
        let url;
        const playFallback = (reason) => {
            try {
                const audio = new Audio(url);
                window.__haruWebAudio = { audio, url, rafId: 0 };
                let fallbackDone = false;
                const doneFallback = (ok, err) => {
                    if (fallbackDone) return;
                    fallbackDone = true;
                    if (window.__haruWebAudio && window.__haruWebAudio.audio === audio) {
                        window.__haruWebAudio = null;
                        try { URL.revokeObjectURL(url); } catch(e) {}
                    }
                    finish(ok, err);
                };
                audio.onended = () => doneFallback(true, '');
                audio.onerror = () => doneFallback(false, reason || 'Error reproduciendo audio en navegador');
                const p = audio.play();
                if (p && p.catch) p.catch(() => doneFallback(false, 'Reproduccion bloqueada por el navegador'));
            } catch (e) {
                try { if (url) URL.revokeObjectURL(url); } catch(e2) {}
                finish(false, reason || 'Audio web no disponible');
            }
        };

        try {
            const binary = atob(base64);
            const bytes = new Uint8Array(binary.length);
            for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
            blob = new Blob([bytes], { type: 'audio/mpeg' });
            url = URL.createObjectURL(blob);

            const AudioCtx = window.AudioContext || window.webkitAudioContext;
            if (!AudioCtx) {
                playFallback('Web Audio API no disponible; usando audio estandar');
                return true;
            }
            let ctx = window.__haruAudioContext;
            if (!ctx || ctx.state === 'closed') {
                ctx = new AudioCtx();
                window.__haruAudioContext = ctx;
            }
            // Reanudar antes de decodificar: requerido por politicas de autoplay.
            const ready = (ctx.state === 'suspended') ? ctx.resume() : Promise.resolve();
            ready.then(() => ctx.decodeAudioData(bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.byteLength)))
                .then((buffer) => {
                    if (finished) return;
                    const source = ctx.createBufferSource();
                    source.buffer = buffer;
                    const analyser = ctx.createAnalyser();
                    analyser.fftSize = 256;
                    analyser.smoothingTimeConstant = 0.5;
                    source.connect(analyser);
                    analyser.connect(ctx.destination);
                    const timeData = new Float32Array(analyser.fftSize);
                    let smoothed = 0;
                    const entry = { source, analyser, url, rafId: 0 };
                    window.__haruWebAudio = entry;
                    const tick = () => {
                        if (finished || window.__haruWebAudio !== entry) return;
                        analyser.getFloatTimeDomainData(timeData);
                        let sum = 0;
                        for (let i = 0; i < timeData.length; i++) sum += timeData[i] * timeData[i];
                        const rms = Math.sqrt(sum / timeData.length);
                        const gated = rms < 0.02 ? 0 : Math.min(1, (rms - 0.02) * 3.2);
                        smoothed = smoothed * 0.65 + gated * 0.35;
                        onRms(smoothed);
                        entry.rafId = requestAnimationFrame(tick);
                    };
                    source.onended = () => {
                        cleanup();
                        finish(true, '');
                    };
                    source.start(0);
                    tick();
                })
                .catch(() => {
                    if (finished) return;
                    cleanup();
                    playFallback('Web Audio fallo; usando audio estandar');
                });
            return true;
        } catch (e) {
            cleanup();
            if (url) {
                playFallback('Web Audio fallo; usando audio estandar');
                return true;
            }
            finish(false, 'Audio web no disponible');
            return false;
        }
    }
    """
)
private external fun jsPlayMp3WithAnalyser(
    base64: String,
    onRms: (Float) -> Unit,
    onDone: (Boolean, String) -> Unit,
): Boolean

@JsFun(
    """
    () => {
        try {
            const ctx = window.__haruAudioContext;
            if (ctx && ctx.state === 'suspended') {
                const p = ctx.resume();
                if (p && p.catch) p.catch(() => {});
            }
        } catch (e) {}
        const cur = window.__haruWebAudio;
        window.__haruWebAudio = null;
        if (!cur) return;
        if (cur.rafId) { try { cancelAnimationFrame(cur.rafId); } catch(e) {} }
        if (cur.source) { try { cur.source.stop(); } catch(e) {} }
        if (cur.audio) { try { cur.audio.pause(); cur.audio.currentTime = 0; } catch(e) {} }
        if (cur.url) { try { URL.revokeObjectURL(cur.url); } catch(e) {} }
    }
    """
)
private external fun jsStopMp3WithAnalyser()
