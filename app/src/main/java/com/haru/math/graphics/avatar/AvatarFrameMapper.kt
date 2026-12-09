package com.haru.math.graphics.avatar

import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.ui.avatar.AvatarEmotion
import com.haru.math.ui.avatar.EnergeticGesture

/**
 * Objetivo puramente declarativo para [com.haru.math.ui.avatar.AIAvatarController].
 * El renderer 2.5D se encarga de la física y el blink; aquí solo decidimos qué
 * emoción, gesto, mirada y amplitud de voz debe perseguir el rig.
 */
data class AiAvatarTarget(
    val emotion: AvatarEmotion,
    val gesture: EnergeticGesture?,
    val gazeX: Float,
    val gazeY: Float,
    /** RMS en 0..1 antes del gate/gain interno de AIAvatarController. */
    val speakingAmplitude: Float,
)

/** Adaptación cómoda para quien ya tiene un [AvatarFrame] del motor anterior. */
fun AvatarFrame.toAiAvatarTarget(
    pcmMouth: Float? = null,
    syntheticAmplitude: Float? = null,
): AiAvatarTarget = emotion.toAiAvatarTarget(
    gazeX = eyeX,
    gazeY = eyeY,
    pcmMouth = pcmMouth,
    syntheticAmplitude = syntheticAmplitude,
)

/**
 * Traduce la emoción del dominio y la mirada del niño a la API del kit 2.5D.
 *
 * @param pcmMouth RMS real del TTS cuando existe; tiene prioridad sobre [syntheticAmplitude].
 * @param syntheticAmplitude envelope sintético de `AvatarController`; se pasa tal cual
 *                           porque [com.haru.math.ui.avatar.AIAvatarController] aplica
 *                           su propio noise gate y ganancia.
 */
fun HaruEmotion.toAiAvatarTarget(
    gazeX: Float,
    gazeY: Float,
    pcmMouth: Float? = null,
    syntheticAmplitude: Float? = null,
): AiAvatarTarget {
    val amplitude = (pcmMouth ?: syntheticAmplitude ?: 0f).coerceIn(0f, 1f)

    val (emotion, gesture) = when (this) {
        HaruEmotion.EUFORIA -> AvatarEmotion.CELEBRANDO to EnergeticGesture.SENIALAR
        HaruEmotion.CELEBRACION_NIVEL -> AvatarEmotion.CELEBRANDO to EnergeticGesture.SENIALAR
        HaruEmotion.ANIMO_CURIOSO -> AvatarEmotion.PENSANDO to null
        HaruEmotion.EMPATIA_SUAVE -> AvatarEmotion.ANIMANDO to null
        HaruEmotion.EXPLICANDO -> AvatarEmotion.EXPLICANDO to null
    }

    return AiAvatarTarget(
        emotion = emotion,
        gesture = gesture,
        gazeX = gazeX.coerceIn(-1f, 1f),
        gazeY = gazeY.coerceIn(-1f, 1f),
        speakingAmplitude = amplitude,
    )
}
