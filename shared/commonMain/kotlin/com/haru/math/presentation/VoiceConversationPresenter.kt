package com.haru.math.presentation

import com.haru.math.domain.tutor.AvatarController
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.SpeechInput
import com.haru.math.domain.tutor.TutorClient
import com.haru.math.domain.tutor.TutorContext
import com.haru.math.domain.tutor.TutorReply
import com.haru.math.domain.tutor.VoiceOutput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Orquesta la pregunta abierta: micrófono → transcripción → Gemini → voz → avatar.
 * Presentador portable desacoplado de Android ViewModel/viewModelScope.
 *
 * El micrófono permanece cerrado mientras Haru habla para evitar eco. Si Vosk o
 * Gemini no están disponibles, Haru responde localmente sin spoilers.
 */
class VoiceConversationPresenter(
    private val speechInput: SpeechInput,
    private val voiceOutput: VoiceOutput,
    private val avatar: AvatarController,
    private val tutor: TutorClient,
    private val speakingProvider: () -> Boolean = { false },
) {

    suspend fun askOpenQuestion(context: TutorContext): TutorReply {
        avatar.setEmotion(HaruEmotion.ANIMO_CURIOSO)

        // Echo guard: nunca abrimos el micrófono mientras TTS/ElevenLabs reproduce.
        while (speakingProvider()) delay(120)

        speechInput.startListening()
        avatar.setListening(true)
        val heard = speechInput.awaitTranscript()
        avatar.setListening(false)

        val question = heard.transcript.orEmpty().trim()
        if (question.isEmpty()) {
            return TutorReply(
                HaruEmotion.EMPATIA_SUAVE,
                if (heard.note.isNotBlank()) heard.note
                else "No te he entendido bien. Puedes intentarlo otra vez o escribir tu duda.",
            )
        }

        val updated = context.copy(pregunta_o_duda_del_nino = question)
        val reply = withContext(Dispatchers.Default) {
            runCatching { tutor.ask(updated) }.getOrElse { localFallback(updated) }
        }

        avatar.setEmotion(reply.emotion)
        voiceOutput.speak(
            text = reply.text,
            emotion = reply.emotion,
            onAmplitude = { amplitude -> avatar.setMouthAmplitude(amplitude) },
        )
        return reply
    }

    fun close() {
        speechInput.close()
        voiceOutput.stop()
    }

    private fun localFallback(context: TutorContext): TutorReply {
        val hint = context.pista_local.ifBlank { "Mira los bloques de la pizarra y cuenta despacio." }
        return TutorReply(HaruEmotion.ANIMO_CURIOSO, hint)
    }
}
