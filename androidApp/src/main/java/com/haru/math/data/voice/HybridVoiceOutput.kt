package com.haru.math.data.voice

import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.VoiceOutput

/** Elija ElevenLabs cuando esté configurado; en cualquier otro caso, TTS nativo. */
class HybridVoiceOutput(
    private val elevenLabs: ElevenLabsVoiceOutput,
    private val native: NativeTtsEngine,
) : VoiceOutput {

    override fun speak(
        text: String,
        emotion: HaruEmotion,
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit,
    ) {
        if (elevenLabs.isConfigured()) {
            elevenLabs.speak(text, emotion, onAmplitude, onDone)
        } else {
            native.speak(text, emotion, onAmplitude, onDone)
        }
    }

    override fun playTest(onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        if (elevenLabs.isConfigured()) {
            elevenLabs.playTest(onAmplitude, onDone)
        } else {
            native.playTest(onAmplitude, onDone)
        }
    }

    override fun speakReply(raw: String, onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        if (elevenLabs.isConfigured()) {
            elevenLabs.speakReply(raw, onAmplitude, onDone)
        } else {
            native.speakReply(raw, onAmplitude, onDone)
        }
    }

    override fun stop() {
        elevenLabs.stop()
        native.stop()
    }
}
