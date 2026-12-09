package com.haru.math.ui.avatar

import com.haru.math.domain.tutor.HaruEmotion

// Definiciones compartidas para la UI del avatar
enum class AvatarEmotion {
    CELEBRANDO, ANIMANDO, PENSANDO, EXPLICANDO
}

enum class EnergeticGesture {
    SALUDO, SENIALAR, CONFUSION
}

/** Representación compartida del target del avatar. */
data class AiAvatarTarget(
    val emotion: AvatarEmotion,
    val gesture: EnergeticGesture?,
    val gazeX: Float,
    val gazeY: Float,
    val speakingAmplitude: Float,
)

/** Adaptación de la emoción interna a target de UI. */
fun HaruEmotion.toAiAvatarTarget(
    gazeX: Float = 0f,
    gazeY: Float = 0f,
    pcmMouth: Float? = null,
    syntheticAmplitude: Float? = null,
): AiAvatarTarget = AiAvatarTarget(
    emotion = when(this) {
        HaruEmotion.EUFORIA -> AvatarEmotion.CELEBRANDO
        HaruEmotion.ANIMO_CURIOSO -> AvatarEmotion.PENSANDO
        HaruEmotion.EMPATIA_SUAVE -> AvatarEmotion.ANIMANDO
        else -> AvatarEmotion.EXPLICANDO
    },
    gesture = null, // Se asignará según contexto pedagógico
    gazeX = gazeX,
    gazeY = gazeY,
    speakingAmplitude = syntheticAmplitude ?: pcmMouth ?: 0f
)
