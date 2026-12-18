package com.haru.math

import com.haru.math.data.voice.PlaybackEnvelope
import com.haru.math.data.voice.RmsEnvelope
import com.haru.math.data.voice.SpeechErrors
import com.haru.math.data.voice.SpeechErrorMessages
import com.haru.math.data.voice.SpeechTurnPhase
import com.haru.math.data.voice.SpeechTurnStateMachine
import com.haru.math.data.voice.VoiceCoordination
import com.haru.math.data.voice.VoiceRoute
import com.haru.math.data.voice.VoiceRoutingPolicy
import com.haru.math.domain.tutor.HaruEmotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

/** Contratos puros de la entrega 1A-2, ejecutables sin dispositivo ni red. */
class Entrega1AVoiceAvatarTest {

    @Test
    fun `turnos consecutivos se reinician tras no match y timeout`() {
        val machine = SpeechTurnStateMachine()

        assertEquals(1, machine.beginTurn())
        assertEquals(SpeechTurnPhase.LISTENING, machine.currentPhase)
        machine.fail(SpeechErrors.NO_MATCH)
        assertEquals(SpeechTurnPhase.DONE, machine.currentPhase)
        assertEquals(SpeechErrors.NO_MATCH, machine.lastFailureCode)

        assertEquals(2, machine.beginTurn())
        assertNull(machine.lastFailureCode)
        assertEquals(SpeechTurnPhase.LISTENING, machine.currentPhase)
        machine.markEndOfSpeech()
        assertEquals(SpeechTurnPhase.ENDING, machine.currentPhase)

        machine.fail(SpeechErrors.SPEECH_TIMEOUT)
        assertEquals(SpeechErrors.SPEECH_TIMEOUT, machine.lastFailureCode)
        assertEquals(3, machine.beginTurn())
        assertNull(machine.lastFailureCode)
        assertEquals(SpeechTurnPhase.LISTENING, machine.currentPhase)
    }

    @Test
    fun `reinicio desde end of speech cuenta un turno recuperado`() {
        val machine = SpeechTurnStateMachine()

        machine.beginTurn()
        machine.markEndOfSpeech()
        machine.beginTurn()

        assertEquals(2, machine.turnCount)
        assertEquals(1, machine.recoveredTurns)
        assertEquals(SpeechTurnPhase.LISTENING, machine.currentPhase)
    }

    @Test
    fun `errores de voz producen avisos breves sin detalles tecnicos`() {
        assertEquals(
            SpeechErrorMessages.NO_MATCH_TEXT,
            SpeechErrorMessages.forCode(SpeechErrors.NO_MATCH),
        )
        assertEquals(
            SpeechErrorMessages.TIMEOUT_TEXT,
            SpeechErrorMessages.forCode(SpeechErrors.SPEECH_TIMEOUT),
        )
        assertEquals(
            SpeechErrorMessages.TIMEOUT_TEXT,
            SpeechErrorMessages.forCode(SpeechErrors.NETWORK_TIMEOUT),
        )
        assertEquals(
            SpeechErrorMessages.PERMISSION_TEXT,
            SpeechErrorMessages.forCode(SpeechErrors.INSUFFICIENT_PERMISSIONS),
        )
        assertEquals(
            SpeechErrorMessages.BUSY_TEXT,
            SpeechErrorMessages.forCode(SpeechErrors.RECOGNIZER_BUSY),
        )
    }

    @Test
    fun `hablar cancela microfono y escuchar detiene tts`() {
        val coordination = VoiceCoordination()
        var cancelCount = 0
        var stopCount = 0
        coordination.onCancelListening = { cancelCount++ }
        coordination.onStopTts = { stopCount++ }

        coordination.onListeningStarted()
        assertTrue(coordination.isListening)

        coordination.onSpeechStarted()
        assertFalse("Hablar debe cerrar el microfono", coordination.isListening)
        assertTrue(coordination.isSpeaking)
        assertEquals(1, cancelCount)

        coordination.onListeningStarted()
        assertFalse("Escuchar debe detener el TTS", coordination.isSpeaking)
        assertTrue(coordination.isListening)
        assertEquals(1, stopCount)

        coordination.cancelListening()
        assertFalse(coordination.isListening)
        assertEquals(2, cancelCount)
    }

    @Test
    fun `envolvente rms normaliza audio real y cierra la boca al terminar`() {
        val sampleRate = 16_000
        val windowMs = RmsEnvelope.DEFAULT_WINDOW_MS
        val samples = ShortArray(720 * 2) { index ->
            if (index < 720) (sin(index * 0.05) * 24_000).toInt().toShort() else 0
        }

        val envelope = RmsEnvelope.fromPcm16(samples, sampleRate, windowMs)

        assertEquals(2, envelope.size)
        assertTrue("La ventana con audio debe abrir la boca", envelope[0] > 0.5f)
        assertEquals("La ventana de silencio debe quedar cerrada", 0f, envelope[1], 0f)
        assertEquals(1f, envelope.maxOrNull() ?: 0f, 0.0001f)
        assertTrue(RmsEnvelope.amplitudeAt(envelope, 10L, windowMs) > 0f)
        assertEquals(0f, RmsEnvelope.amplitudeAt(envelope, -1L, windowMs), 0f)
        assertEquals(0f, RmsEnvelope.amplitudeAt(envelope, 90L, windowMs), 0f)

        val playback = PlaybackEnvelope()
        playback.update(10L, envelope)
        assertTrue(playback.value > 0f)
        playback.close()
        assertEquals(0f, playback.value, 0f)
    }

    @Test
    fun `voz neuronal usa bff y fallback nativo queda aislado`() {
        assertEquals(VoiceRoute.BFF_TTS, VoiceRoutingPolicy.route())
        assertEquals(VoiceRoute.NATIVE_FALLBACK, VoiceRoutingPolicy.fallback())

        val (text, emotion) = VoiceRoutingPolicy.playTest()
        assertTrue(text.contains("Haru"))
        assertEquals(HaruEmotion.EUFORIA, emotion)

        val reply = VoiceRoutingPolicy.resolveReply("[EMOCION:explicando] Cuenta los bloques")
        assertEquals(HaruEmotion.EXPLICANDO, reply.emotion)
        assertEquals("Cuenta los bloques", reply.text)
    }
}
