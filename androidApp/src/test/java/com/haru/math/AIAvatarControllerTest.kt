package com.haru.math

import com.haru.math.ui.avatar.AIAvatarController
import com.haru.math.ui.avatar.AvatarEmotion
import com.haru.math.ui.avatar.AvatarVoicePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

class AIAvatarControllerTest {

    private lateinit var controller: AIAvatarController

    @Before
    fun setup() {
        controller = AIAvatarController()
    }

    /** Simula N frames a 60 FPS (dt = 0.016s). */
    private fun stepFrames(frames: Int, dt: Float = 0.016f) {
        repeat(frames) { controller.update(dt) }
    }

    @Test
    fun `respiracion idle mueve el torso y brazos continuamente sin input externo`() {
        val initialBreath = controller.breathOffsetY
        val initialLeftArm = controller.leftShoulderAngle
        stepFrames(45)
        assertNotEquals("El offset de respiración debe oscilar", initialBreath, controller.breathOffsetY)
        assertNotEquals("Los brazos deben acompañar la respiración", initialLeftArm, controller.leftShoulderAngle)
    }

    @Test
    fun `cambio de emocion articula cabeza, cejas y brazos hacia la pose objetivo`() {
        controller.setEmotion(AvatarEmotion.PENSANDO)
        stepFrames(60)
        assertTrue("La cabeza debe inclinarse en PENSANDO", controller.headAngleZ < -4f)
        assertTrue("El brazo derecho debe levantarse", controller.rightShoulderAngle > 15f)
        assertTrue("El codo derecho debe flexionarse", controller.rightElbowAngle > 30f)
    }

    @Test
    fun `fisica de resorte genera inercia retardada en cabello y falda`() {
        controller.lookAt(normalizedX = 1.0f, normalizedY = 0.0f)
        controller.setEmotion(AvatarEmotion.CELEBRANDO)
        stepFrames(3)
        val hairEarly = controller.hairSwayAngle
        stepFrames(40)
        val hairSettled = controller.hairSwayAngle
        assertTrue("El cabello debe reaccionar con física de resorte", abs(hairSettled) > abs(hairEarly))
    }

    @Test
    fun `parpadeo automatico cierra y vuelve a abrir los ojos`() {
        var minEyeOpen = 1.0f
        var reopened = false
        repeat(380) {
            controller.update(0.016f)
            if (controller.eyeOpenY < minEyeOpen) minEyeOpen = controller.eyeOpenY
            if (minEyeOpen < 0.25f && controller.eyeOpenY > 0.9f) reopened = true
        }
        assertTrue("El ojo debe haberse cerrado casi por completo durante el parpadeo", minEyeOpen < 0.25f)
        assertTrue("El ojo debe volver a abrirse después del parpadeo", reopened)
    }

    @Test
    fun `lip sync abre la boca con audio PCM fuerte y la cierra en silencio`() {
        val sampleCount = 512
        val loudPcm = ByteArray(sampleCount * 2)
        for (i in 0 until sampleCount) {
            val sample = (sin(i * 0.2) * 24000).toInt().toShort()
            loudPcm[i * 2] = (sample.toInt() and 0xFF).toByte()
            loudPcm[i * 2 + 1] = ((sample.toInt() shr 8) and 0xFF).toByte()
        }
        repeat(15) {
            controller.processPcm16Buffer(loudPcm, loudPcm.size)
            controller.update(0.016f)
        }
        assertTrue("La boca debe abrirse al procesar audio con volumen", controller.mouthOpenY > 0.6f)

        val silentPcm = ByteArray(sampleCount * 2)
        repeat(25) {
            controller.processPcm16Buffer(silentPcm, silentPcm.size)
            controller.update(0.016f)
        }
        assertTrue("La boca debe cerrarse al detectar silencio", controller.mouthOpenY < 0.05f)
    }

    @Test
    fun `lookAt orienta pupilas y giro de cabeza respetando limites`() {
        controller.lookAt(normalizedX = -2.5f, normalizedY = 1.8f)
        stepFrames(60)
        assertEquals(-1.0f, controller.pupilOffset.x, 0.05f)
        assertEquals(1.0f, controller.pupilOffset.y, 0.05f)
        assertTrue("La cabeza debe girar hacia la izquierda", controller.headAngleX < -7f)
    }

    @Test
    fun `hablar o escuchar congela los gestos autonomos del avatar`() {
        controller.setVoicePhase(AvatarVoicePhase.SPEAKING)
        repeat(400) { controller.update(0.05f) }
        assertEquals(0, controller.autonomousActionCount)

        controller.setVoicePhase(AvatarVoicePhase.LISTENING)
        repeat(400) { controller.update(0.05f) }
        assertEquals(0, controller.autonomousActionCount)

        controller.setVoicePhase(AvatarVoicePhase.IDLE)
        repeat(300) { controller.update(0.05f) }
        assertTrue(
            "Solo en reposo se permiten micro-gestos",
            controller.autonomousActionCount > 0,
        )
    }

    @Test
    fun `emocion pedagogica se retiene al menos cinco segundos`() {
        controller.setEmotion(AvatarEmotion.EXPLICANDO)
        controller.markTutorEmotion()
        assertFalse(controller.canRunAutonomousAction())

        repeat(90) { controller.update(0.05f) }
        assertFalse("La retencion pedagoga aun esta activa", controller.canRunAutonomousAction())

        repeat(30) { controller.update(0.05f) }
        assertTrue("Terminada la retencion vuelven los micro-gestos", controller.canRunAutonomousAction())
        assertEquals(AvatarEmotion.EXPLICANDO, controller.emotion)
    }
}
