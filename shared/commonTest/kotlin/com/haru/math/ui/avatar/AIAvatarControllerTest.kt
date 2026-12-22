package com.haru.math.ui.avatar

import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Pruebas compartidas del controlador 2.5D: mapeo RMS -> boca y suavizado Spring1D. */
class AIAvatarControllerTest {

    private fun stepFrames(controller: AIAvatarController, frames: Int, dt: Float = 0.016f) {
        repeat(frames) { controller.update(dt) }
    }

    private fun loudSinePcm(sampleCount: Int = 512): ByteArray {
        val bytes = ByteArray(sampleCount * 2)
        for (i in 0 until sampleCount) {
            val sample = (sin(i * 0.2) * 24000).toInt().toShort()
            bytes[i * 2] = (sample.toInt() and 0xFF).toByte()
            bytes[i * 2 + 1] = ((sample.toInt() shr 8) and 0xFF).toByte()
        }
        return bytes
    }

    @Test
    fun rmsBelowThresholdKeepsMouthClosed() {
        val controller = AIAvatarController()
        controller.setSpeakingAmplitude(0.05f)
        stepFrames(controller, 20)
        assertEquals(0f, controller.mouthOpenY, 0.001f)
    }

    @Test
    fun rmsAtThresholdOpensMouth() {
        val controller = AIAvatarController()
        // 0.08f * 3.5f = 0.28f
        controller.setSpeakingAmplitude(0.08f)
        stepFrames(controller, 30)
        assertTrue(controller.mouthOpenY > 0.2f)
        assertTrue(controller.mouthOpenY <= 1f)
    }

    @Test
    fun rmsMidRangeOpensMouthProportionally() {
        val controller = AIAvatarController()
        // 0.20f * 3.5f = 0.70f
        controller.setSpeakingAmplitude(0.20f)
        stepFrames(controller, 30)
        assertTrue(controller.mouthOpenY > 0.6f)
        assertTrue(controller.mouthOpenY < 0.75f)
    }

    @Test
    fun rmsHighClampsMouthToUpperBound() {
        val controller = AIAvatarController()
        controller.setSpeakingAmplitude(1.5f)
        stepFrames(controller, 40)
        assertEquals(1f, controller.mouthOpenY, 0.01f)
    }

    @Test
    fun silenceDecaysMouthBackToZero() {
        val controller = AIAvatarController()
        controller.setSpeakingAmplitude(0.4f)
        stepFrames(controller, 30)
        assertTrue(controller.mouthOpenY > 0.5f)

        controller.setSpeakingAmplitude(0f)
        stepFrames(controller, 40)
        assertEquals(0f, controller.mouthOpenY, 0.02f)
    }

    @Test
    fun speechEndWithExactZeroRmsClosesMouthCompletely() {
        val controller = AIAvatarController()
        controller.setVoicePhase(AvatarVoicePhase.SPEAKING)
        controller.setSpeakingAmplitude(0.18f)
        stepFrames(controller, 30)
        assertTrue(controller.mouthOpenY > 0.5f)

        // Al terminar el audio, la salida de voz emite exactamente 0f y la fase vuelve a IDLE.
        controller.setSpeakingAmplitude(0f)
        controller.setVoicePhase(AvatarVoicePhase.IDLE)
        stepFrames(controller, 60)
        assertEquals(0f, controller.mouthOpenY, 0.001f)
        assertEquals(AvatarVoicePhase.IDLE, controller.currentVoicePhase)
    }

    @Test
    fun spring1dSmoothsAndConvergesToTarget() {
        val spring = Spring1D()
        spring.snap(0.5f)
        val first = spring.update(1f, 0.016f)
        assertTrue(first > 0.5f)
        assertTrue(first < 1f)
        var current = first
        repeat(200) { current = spring.update(1f, 0.016f) }
        assertEquals(1f, current, 0.01f)
    }

    @Test
    fun spring1dHighDampingReducesInitialOvershoot() {
        val soft = Spring1D(stiffness = 140f, damping = 10f)
        val damped = Spring1D(stiffness = 140f, damping = 40f)
        soft.snap(0f)
        damped.snap(0f)
        repeat(10) {
            soft.update(1f, 0.016f)
            damped.update(1f, 0.016f)
        }
        assertTrue(damped.current < soft.current)
    }

    @Test
    fun emotionTransitionArticulatesHeadAndArms() {
        val controller = AIAvatarController()
        controller.setEmotion(AvatarEmotion.PENSANDO)
        stepFrames(controller, 60)
        assertTrue(controller.headAngleZ < -4f)
        assertTrue(controller.rightShoulderAngle > 15f)

        controller.setEmotion(AvatarEmotion.CELEBRANDO)
        stepFrames(controller, 60)
        assertTrue(controller.headAngleZ > 2f)
    }

    @Test
    fun tutorEmotionHoldBlocksAutonomousActionsUntilElapsed() {
        val controller = AIAvatarController()
        controller.setEmotion(AvatarEmotion.EXPLICANDO)
        controller.markTutorEmotion()
        assertFalse(controller.canRunAutonomousAction())

        stepFrames(controller, 90, dt = 0.05f)
        assertFalse(controller.canRunAutonomousAction())

        stepFrames(controller, 30, dt = 0.05f)
        assertTrue(controller.canRunAutonomousAction())
        assertEquals(AvatarEmotion.EXPLICANDO, controller.emotion)
    }

    @Test
    fun pcm16BufferDrivesMouthOpenAndClose() {
        val controller = AIAvatarController()
        val loud = loudSinePcm()
        repeat(15) {
            controller.processPcm16Buffer(loud, loud.size)
            controller.update(0.016f)
        }
        assertTrue(controller.mouthOpenY > 0.6f)

        val silence = ByteArray(loud.size)
        repeat(25) {
            controller.processPcm16Buffer(silence, silence.size)
            controller.update(0.016f)
        }
        assertTrue(controller.mouthOpenY < 0.05f)
    }
}
