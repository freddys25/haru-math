package com.haru.math

import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.graphics.avatar.AvatarFrame
import com.haru.math.graphics.avatar.toAiAvatarTarget
import com.haru.math.ui.avatar.AvatarEmotion
import com.haru.math.ui.avatar.EnergeticGesture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AvatarFrameMapperTest {

    private fun frame(
        emotion: HaruEmotion = HaruEmotion.EXPLICANDO,
        eyeX: Float = 0f,
        eyeY: Float = 0f,
        mouthOpen: Float = 0f,
    ) = AvatarFrame(
        breath = 0f,
        blink = 0f,
        sway = 0f,
        eyeX = eyeX,
        eyeY = eyeY,
        mouthOpen = mouthOpen,
        headTilt = 0f,
        browLeft = 0f,
        browRight = 0f,
        emotion = emotion,
    )

    @Test
    fun domainEmotionsMapToRigEmotions() {
        assertEquals(AvatarEmotion.CELEBRANDO, HaruEmotion.EUFORIA.toAiAvatarTarget(0f, 0f).emotion)
        assertEquals(AvatarEmotion.CELEBRANDO, HaruEmotion.CELEBRACION_NIVEL.toAiAvatarTarget(0f, 0f).emotion)
        assertEquals(AvatarEmotion.PENSANDO, HaruEmotion.ANIMO_CURIOSO.toAiAvatarTarget(0f, 0f).emotion)
        assertEquals(AvatarEmotion.ANIMANDO, HaruEmotion.EMPATIA_SUAVE.toAiAvatarTarget(0f, 0f).emotion)
        assertEquals(AvatarEmotion.EXPLICANDO, HaruEmotion.EXPLICANDO.toAiAvatarTarget(0f, 0f).emotion)
    }

    @Test
    fun onlyCelebratoryEmotionsTriggerAnEnergeticGesture() {
        assertEquals(
            EnergeticGesture.SENIALAR,
            frame(emotion = HaruEmotion.EUFORIA).toAiAvatarTarget().gesture,
        )
        assertEquals(
            EnergeticGesture.SENIALAR,
            frame(emotion = HaruEmotion.CELEBRACION_NIVEL).toAiAvatarTarget().gesture,
        )
        assertNull(frame(emotion = HaruEmotion.EXPLICANDO).toAiAvatarTarget().gesture)
        assertNull(frame(emotion = HaruEmotion.ANIMO_CURIOSO).toAiAvatarTarget().gesture)
        assertNull(frame(emotion = HaruEmotion.EMPATIA_SUAVE).toAiAvatarTarget().gesture)
    }

    @Test
    fun gazeIsForwardedAndClamped() {
        val target = frame(eyeX = 1.4f, eyeY = -2f).toAiAvatarTarget()
        assertEquals(1f, target.gazeX, 0.0001f)
        assertEquals(-1f, target.gazeY, 0.0001f)
    }

    @Test
    fun pcmMouthOverridesSyntheticAmplitudeAndIsClamped() {
        val source = frame(mouthOpen = 0.2f)
        assertEquals(0f, source.toAiAvatarTarget().speakingAmplitude, 0.0001f)
        assertEquals(0.4f, source.toAiAvatarTarget(syntheticAmplitude = 0.4f).speakingAmplitude, 0.0001f)
        assertEquals(
            0.8f,
            source.toAiAvatarTarget(pcmMouth = 0.8f, syntheticAmplitude = 0.4f).speakingAmplitude,
            0.0001f,
        )
        assertEquals(1f, source.toAiAvatarTarget(pcmMouth = 1.4f).speakingAmplitude, 0.0001f)
    }

    @Test
    fun syntheticEnvelopeIsUsedWhenNoPcmProviderExists() {
        val target = frame(mouthOpen = 0.2f).toAiAvatarTarget(syntheticAmplitude = 0.65f)
        assertEquals(0.65f, target.speakingAmplitude, 0.0001f)
    }
}
