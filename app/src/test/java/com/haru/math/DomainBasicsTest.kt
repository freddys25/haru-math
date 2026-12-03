package com.haru.math

import com.haru.math.domain.security.PinHasher
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.graphics.avatar.AvatarEngine
import com.haru.math.graphics.avatar.AvatarInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainBasicsTest {

    @Test
    fun `el pin se verifica con sal`() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("1234", salt)
        assertTrue(PinHasher.verify("1234", salt, hash))
        assertFalse(PinHasher.verify("4321", salt, hash))
        assertFalse(hash.contains("1234"))
    }

    @Test
    fun `el avatar mantiene todos sus parametros en rango`() {
        val engine = AvatarEngine()
        repeat(120) { index ->
            val frame = engine.tick(16L, AvatarInput(
                emotion = HaruEmotion.EUFORIA,
                eyeTargetX = 1f, eyeTargetY = -1f, mouthAmplitude = 0.8f,
                touchingBoard = true,
            ))
            assertTrue(frame.breath in -1f..1f)
            assertTrue(frame.blink in 0f..1f)
            assertTrue(frame.mouthOpen in 0f..1f)
            assertTrue(frame.eyeX in -1f..1f)
            if (index == 119) assertTrue(frame.eyeX > 0.8f)
        }
    }

    @Test
    fun `la emocion de celebracion de nivel existe y anima`() {
        assertEquals("celebracion_nivel", HaruEmotion.CELEBRACION_NIVEL.tag)
        val frame = AvatarEngine().tick(16L, AvatarInput(emotion = HaruEmotion.CELEBRACION_NIVEL))
        assertTrue(frame.browLeft > 0.2f)
        assertTrue(frame.mouthOpen > 0.2f)
    }

    @Test
    fun `el parpadeo aparece en el ciclo`() {
        val engine = AvatarEngine()
        var sawBlink = false
        repeat(220) {
            val frame = engine.tick(16L, AvatarInput())
            if (frame.blink > 0.5f) sawBlink = true
        }
        assertTrue(sawBlink)
    }
}
