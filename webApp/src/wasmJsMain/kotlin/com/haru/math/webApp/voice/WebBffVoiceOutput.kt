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
    private val modeProvider: () -> com.haru.math.presentation.VoiceMode = { com.haru.math.presentation.VoiceMode.ELEVEN_LABS },
) : VoiceOutput {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _speechRms = MutableStateFlow(0f)
    val speechRms: StateFlow<Float> = _speechRms.asStateFlow()

    private var speaking: Boolean = false
    private var playId: Long = 0L

    override fun speak(
        text: String,
        emotion: HaruEmotion,
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit,
    ) {
        val id = ++playId
        // Detiene reproduccion anterior y desbloquea AudioContext durante el gesto del usuario,
        // antes del await de red de POST /tts.
        jsUnlockAndStopMp3()
        jsStopSystemSpeech()
        val clean = text.trim()
        if (clean.isBlank()) {
            speaking = false
            _speechRms.value = 0f
            onAmplitude(0f)
            onDone()
            return
        }
        speaking = true
        if (modeProvider() == com.haru.math.presentation.VoiceMode.SYSTEM) {
            val ok = jsSpeakSystem(clean)
            if (ok) {
                scope.launch {
                    var t = 0
                    while (speaking && id == playId && jsSystemSpeaking()) {
                        val pulse = 0.12f + ((t % 4) * 0.03f)
                        _speechRms.value = pulse
                        onAmplitude(pulse)
                        t++
                        kotlinx.coroutines.delay(90)
                    }
                    finish(id, onAmplitude, onDone)
                }
                return
            }
            // Si el navegador no soporta voz del sistema, cae a la ruta neuronal BFF.
        }
        scope.launch {
            when (val result = bffTtsClient.synthesize(clean, emotion)) {
                is IOResult.Success -> {
                    if (id != playId) return@launch
                    playBytes(id, result.data, onAmplitude, onDone)
                }
                is IOResult.Error -> {
                    if (id != playId) return@launch
                    onError("BFF TTS no disponible: ${result.message}")
                    onFallback()
                    finish(id, onAmplitude, onDone)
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
    private fun playBytes(id: Long, bytes: ByteArray, onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        val base64 = Base64.encode(bytes)
        val started = jsPlayMp3WithAnalyser(
            base64,
            onRms = { rms ->
                if (id != playId) return@jsPlayMp3WithAnalyser
                val normalized = rms.coerceIn(0f, 1f)
                _speechRms.value = normalized
                onAmplitude(normalized)
            },
            onDone = { ok, err ->
                if (id != playId) return@jsPlayMp3WithAnalyser
                if (!ok) onFallback()
                if (!ok && err.isNotBlank()) onError(err)
                finish(id, onAmplitude, onDone)
            },
        )
        if (!started) {
            onFallback()
            finish(id, onAmplitude, onDone)
        }
    }

    private fun finish(id: Long, onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        if (id != playId) return
        speaking = false
        _speechRms.value = 0f
        onAmplitude(0f)
        onDone()
    }

    override fun stop() {
        playId += 1
        speaking = false
        _speechRms.value = 0f
        jsStopMp3WithAnalyser()
        jsStopSystemSpeech()
    }
}

@JsFun(
    """
    () => {
        const cleanup = () => {
            const cur = window.__haruWebAudio;
            window.__haruWebAudio = null;
            if (!cur) return;
            if (cur.timeoutId) { try { clearTimeout(cur.timeoutId); } catch(e) {} }
            if (cur.rafId) { try { cancelAnimationFrame(cur.rafId); } catch(e) {} }
            if (cur.source) {
                try { cur.source.onended = null; } catch(e) {}
                try { cur.source.stop(); } catch(e) {}
                try { cur.source.disconnect(); } catch(e) {}
            }
            if (cur.analyser) { try { cur.analyser.disconnect(); } catch(e) {} }
            if (cur.audio) {
                try { cur.audio.onended = null; cur.audio.onerror = null; cur.audio.pause(); cur.audio.currentTime = 0; } catch(e) {}
            }
            if (cur.url) { try { URL.revokeObjectURL(cur.url); } catch(e) {} }
        };
        cleanup();
        try {
            const AudioCtx = window.AudioContext || window.webkitAudioContext;
            if (!AudioCtx) return;
            let ctx = window.__haruAudioContext;
            if (!ctx || ctx.state === 'closed') {
                ctx = new AudioCtx();
                window.__haruAudioContext = ctx;
            }
            if (ctx.state === 'suspended') {
                const p = ctx.resume();
                if (p && p.catch) p.catch(() => {});
            }
        } catch (e) {}
    }
    """
)
private external fun jsUnlockAndStopMp3()

@JsFun(
    """
    (base64, onRms, onDone) => {
        const cleanup = () => {
            const cur = window.__haruWebAudio;
            window.__haruWebAudio = null;
            if (!cur) return;
            if (cur.timeoutId) { try { clearTimeout(cur.timeoutId); } catch(e) {} }
            if (cur.rafId) { try { cancelAnimationFrame(cur.rafId); } catch(e) {} }
            if (cur.source) {
                try { cur.source.onended = null; } catch(e) {}
                try { cur.source.stop(); } catch(e) {}
                try { cur.source.disconnect(); } catch(e) {}
            }
            if (cur.analyser) { try { cur.analyser.disconnect(); } catch(e) {} }
            if (cur.audio) {
                try { cur.audio.onended = null; cur.audio.onerror = null; cur.audio.pause(); cur.audio.currentTime = 0; } catch(e) {}
            }
            if (cur.url) { try { URL.revokeObjectURL(cur.url); } catch(e) {} }
        };
        cleanup();

        let finished = false;
        const finish = (ok, err) => {
            if (finished) return;
            finished = true;
            try { onRms(0); } catch(e) {}
            try { onDone(ok, err || ''); } catch(e) {}
        };

        let blob;
        let url;
        const playFallback = (reason) => {
            try {
                const audio = new Audio(url);
                let smoothed = 0;
                let dir = 1;
                const entry = { audio, url, rafId: 0, timeoutId: 0, fallback: true };
                window.__haruWebAudio = entry;
                const tick = () => {
                    if (finished || window.__haruWebAudio !== entry) return;
                    // Pulso suave acotado: mantiene movimiento visible en fallback sin analizador real.
                    smoothed = Math.min(0.35, Math.max(0.08, smoothed + dir * 0.03));
                    if (smoothed >= 0.35) dir = -1;
                    if (smoothed <= 0.08) dir = 1;
                    onRms(smoothed);
                    entry.rafId = requestAnimationFrame(tick);
                };
                const doneFallback = (ok, err) => {
                    if (finished) return;
                    cleanup();
                    finish(ok, err);
                };
                audio.onended = () => doneFallback(true, '');
                audio.onerror = () => doneFallback(false, reason || 'Error reproduciendo audio en navegador');
                // Watchdog de seguridad para fallback (30s).
                entry.timeoutId = setTimeout(() => doneFallback(true, ''), 30000);
                const p = audio.play();
                tick();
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

            const resumePromise = (ctx.state === 'suspended')
                ? Promise.race([ctx.resume(), new Promise((r) => setTimeout(r, 400))])
                : Promise.resolve();
            resumePromise
                .catch(() => {})
                .then(() => ctx.decodeAudioData(bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.byteLength)))
                .then((buffer) => {
                    if (finished) return;
                    const resumeBeforeStart = (ctx.state === 'suspended')
                        ? Promise.race([ctx.resume(), new Promise((r) => setTimeout(r, 400))]).catch(() => {})
                        : Promise.resolve();
                    return resumeBeforeStart.then(() => {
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
                        const durationMs = (buffer && buffer.duration ? buffer.duration : 0) * 1000;
                        const watchdogMs = Math.min(120000, Math.max(1500, Math.round(durationMs + 800)));
                        const entry = { source, analyser, url, rafId: 0, timeoutId: 0 };
                        window.__haruWebAudio = entry;
                        entry.timeoutId = setTimeout(() => {
                            if (finished) return;
                            cleanup();
                            finish(true, '');
                        }, watchdogMs);
                        const tick = () => {
                            if (finished || window.__haruWebAudio !== entry) return;
                            try {
                                analyser.getFloatTimeDomainData(timeData);
                                let sum = 0;
                                for (let i = 0; i < timeData.length; i++) sum += timeData[i] * timeData[i];
                                const rms = Math.sqrt(sum / timeData.length);
                                const gated = rms < 0.02 ? 0 : Math.min(1, (rms - 0.02) * 3.2);
                                smoothed = smoothed * 0.65 + gated * 0.35;
                                onRms(smoothed);
                            } catch (e) {}
                            entry.rafId = requestAnimationFrame(tick);
                        };
                        source.onended = () => {
                            if (finished) return;
                            cleanup();
                            finish(true, '');
                        };
                        try {
                            source.start(0);
                        } catch (e) {
                            cleanup();
                            playFallback('No se pudo iniciar audio Web Audio; usando audio estandar');
                            return;
                        }
                        tick();
                    });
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
        const cur = window.__haruWebAudio;
        window.__haruWebAudio = null;
        if (cur) {
            if (cur.timeoutId) { try { clearTimeout(cur.timeoutId); } catch(e) {} }
            if (cur.rafId) { try { cancelAnimationFrame(cur.rafId); } catch(e) {} }
            if (cur.source) {
                try { cur.source.onended = null; } catch(e) {}
                try { cur.source.stop(); } catch(e) {}
                try { cur.source.disconnect(); } catch(e) {}
            }
            if (cur.analyser) { try { cur.analyser.disconnect(); } catch(e) {} }
            if (cur.audio) {
                try { cur.audio.onended = null; cur.audio.onerror = null; cur.audio.pause(); cur.audio.currentTime = 0; } catch(e) {}
            }
            if (cur.url) { try { URL.revokeObjectURL(cur.url); } catch(e) {} }
        }
        try {
            const ctx = window.__haruAudioContext;
            if (ctx && ctx.state === 'suspended') {
                const p = ctx.resume();
                if (p && p.catch) p.catch(() => {});
            }
        } catch (e) {}
    }
    """
)
private external fun jsStopMp3WithAnalyser()

@JsFun(
    """
    (text) => {
        try {
            if (!window.speechSynthesis) return false;
            window.speechSynthesis.cancel();
            const u = new SpeechSynthesisUtterance(String(text || ''));
            u.lang = 'es-ES';
            u.rate = 1.0;
            u.pitch = 1.05;
            window.__haruSystemSpeechActive = true;
            u.onend = () => { window.__haruSystemSpeechActive = false; };
            u.onerror = () => { window.__haruSystemSpeechActive = false; };
            window.speechSynthesis.speak(u);
            return true;
        } catch (e) {
            window.__haruSystemSpeechActive = false;
            return false;
        }
    }
    """
)
private external fun jsSpeakSystem(text: String): Boolean

@JsFun(
    """
    () => {
        try {
            if (window.speechSynthesis) window.speechSynthesis.cancel();
        } catch (e) {}
        window.__haruSystemSpeechActive = false;
    }
    """
)
private external fun jsStopSystemSpeech()

@JsFun(
    """
    () => {
        try {
            if (window.__haruSystemSpeechActive) return true;
            return !!(window.speechSynthesis && window.speechSynthesis.speaking);
        } catch (e) {
            return false;
        }
    }
    """
)
private external fun jsSystemSpeaking(): Boolean
