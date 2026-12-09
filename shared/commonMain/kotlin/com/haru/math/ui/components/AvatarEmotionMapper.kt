package com.haru.math.ui.components

import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.TutorAvatarEmotion
import com.haru.math.ui.avatar.AiAvatarTarget
import com.haru.math.ui.avatar.toAiAvatarTarget

/**
 * Manejador de emociones para el avatar 2.5D.
 * Mapea emociones del contrato socrático (`TutorAvatarEmotion`) a estados
 * que consumen `AvatarEngine` y el renderer 2.5D.
 */
object AvatarEmotionMapper {

    /** Convierte un avatar wire-emoción a la emoción interna que usa AvatarEngine. */
    fun fromWire(emotionWire: TutorAvatarEmotion): HaruEmotion = emotionWire.toHaruEmotion()

    /** Convierte emoción interna a target para el renderer 2.5D. */
    fun toTarget(emotion: HaruEmotion, pcmMouth: Float? = null, syntheticAmplitude: Float? = null): AiAvatarTarget {
        return emotion.toAiAvatarTarget(
            pcmMouth = pcmMouth,
            syntheticAmplitude = syntheticAmplitude
        )
    }
}