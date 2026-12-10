package com.haru.math.graphics.avatar

import com.haru.math.domain.tutor.HaruEmotion
import kotlin.math.cos
import kotlin.math.sin

data class AvatarInput(
    val emotion: HaruEmotion = HaruEmotion.EXPLICANDO,
    /** -1..1, posición del dedo del niño relativa a la pizarra. */
    val eyeTargetX: Float = 0f,
    val eyeTargetY: Float = 0f,
    /** 0..1, amplitud de voz para lip-sync. */
    val mouthAmplitude: Float = 0f,
    val touchingBoard: Boolean = false,
)

data class AvatarFrame(
    val breath: Float,
    val blink: Float,
    val sway: Float,
    val eyeX: Float,
    val eyeY: Float,
    val mouthOpen: Float,
    val headTilt: Float,
    val browLeft: Float,
    val browRight: Float,
    val emotion: HaruEmotion,
)

/**
 * Mezclador procedural a 60 FPS. No sabe nada de Compose: produce frames inmutables
 * que el widget dibuja. Así se puede testear en JVM sin emulador.
 */
class AvatarEngine {

    private var breathPhase = 0f
    private var blinkClockMs = 0f
    private var swayPhase = 0f
    private var eyeX = 0f
    private var eyeY = 0f
    private var mouthSmoothed = 0f

    fun tick(deltaMs: Long, input: AvatarInput): AvatarFrame {
        val dt = deltaMs.coerceIn(0, 64).toFloat()

        breathPhase = (breathPhase + dt / 2_200f) % (2f * Math.PI.toFloat())
        swayPhase = (swayPhase + dt / 4_100f) % (2f * Math.PI.toFloat())
        blinkClockMs = (blinkClockMs + dt) % 3_400f

        val breath = sin(breathPhase)
        val sway = sin(swayPhase) * 0.6f
        val blink = if (blinkClockMs < 120f) sin((blinkClockMs / 120f) * Math.PI.toFloat()) else 0f

        val follow = (dt / 110f).coerceIn(0f, 1f)
        val targetX = input.eyeTargetX.coerceIn(-1f, 1f)
        val targetY = input.eyeTargetY.coerceIn(-1f, 1f)
        eyeX += (targetX - eyeX) * follow
        eyeY += (targetY - eyeY) * follow

        val targetMouth = input.mouthAmplitude.coerceIn(0f, 1f)
        mouthSmoothed += (targetMouth - mouthSmoothed) * (dt / 70f).coerceIn(0f, 1f)

        val (browLeft, browRight, headTilt) = when (input.emotion) {
            HaruEmotion.EUFORIA -> Triple(0.16f, 0.16f, sway * 1.2f)
            HaruEmotion.ANIMO_CURIOSO -> Triple(0.20f, 0.06f, 0.10f + sway * 0.5f)
            HaruEmotion.EMPATIA_SUAVE -> Triple(-0.10f, -0.10f, -0.07f + sway * 0.3f)
            HaruEmotion.EXPLICANDO -> Triple(0.04f, 0.04f, sway * 0.7f)
            HaruEmotion.CELEBRACION_NIVEL -> Triple(0.26f, 0.26f, sway * 1.6f)
        }

        val emotionMouth = when (input.emotion) {
            HaruEmotion.EUFORIA -> 0.26f
            HaruEmotion.EMPATIA_SUAVE -> 0.06f
            HaruEmotion.ANIMO_CURIOSO -> 0.12f
            HaruEmotion.EXPLICANDO -> 0.10f
            HaruEmotion.CELEBRACION_NIVEL -> 0.32f
        }
        val idleMouth = emotionMouth + 0.04f * (1f + cos(breathPhase * 2f)) / 2f

        return AvatarFrame(
            breath = breath,
            blink = blink,
            sway = sway,
            eyeX = if (input.touchingBoard) eyeX else eyeX * 0.55f,
            eyeY = if (input.touchingBoard) eyeY else eyeY * 0.55f,
            mouthOpen = (mouthSmoothed + if (mouthSmoothed > 0.05f) 0f else idleMouth).coerceIn(0f, 1f),
            headTilt = headTilt,
            browLeft = browLeft,
            browRight = browRight,
            emotion = input.emotion,
        )
    }
}
