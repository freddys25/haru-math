package com.haru.math.data.voice

import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.HaruPromptBuilder
import com.haru.math.domain.tutor.TutorReply

/** Motor que debe reproducir Haru en cada solicitud. */
enum class VoiceRoute { BFF_TTS, ELEVEN_LABS, NATIVE_FALLBACK }

/**
 * Política de enrutamiento pura. Todo lo que habla Haru pasa por `BFF_TTS`;
 * el cliente nunca llama directamente a ElevenLabs porque el gateway custodia la clave.
 * El TTS nativo es exclusivamente el fallback automático ante error de red,
 * timeout o servidor del BFF.
 */
object VoiceRoutingPolicy {

    const val PLAY_TEST_TEXT = "¡Hola! Soy Haru. Tu voz suena muy bien."

    /** La ruta neural siempre es el BFF, nunca el cliente directo del proveedor. */
    fun route(): VoiceRoute = VoiceRoute.BFF_TTS

    fun fallback(): VoiceRoute = VoiceRoute.NATIVE_FALLBACK

    fun playTest(): Pair<String, HaruEmotion> = PLAY_TEST_TEXT to HaruEmotion.EUFORIA

    /** Parsea la respuesta cruda del tutor para reproducirla por BFF_TTS. */
    fun resolveReply(raw: String, parser: HaruPromptBuilder = HaruPromptBuilder()): TutorReply =
        parser.parseReply(raw)
}
