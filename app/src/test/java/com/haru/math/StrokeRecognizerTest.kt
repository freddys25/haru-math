package com.haru.math

import com.haru.math.graphics.InkPoint
import com.haru.math.graphics.StrokeRecognizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StrokeRecognizerTest {

    private val recognizer = StrokeRecognizer()

    @Test
    fun `reconoce sus propias guias`() {
        ('0'..'9').forEach { digit ->
            val result = recognizer.recognize(listOf(recognizer.guideFor(digit)))
            assertEquals("Dígito $digit", "$digit", result.symbol)
            assertTrue(result.confidence > 0.5f)
        }
    }

    @Test
    fun `respeta los simbolos permitidos`() {
        val strokes = listOf(recognizer.guideFor('7'))
        val result = recognizer.recognize(strokes, allowed = setOf('0', '1'))
        assertTrue(result.symbol in setOf("0", "1"))
    }

    @Test
    fun `trazo vacio no reconocido`() {
        val result = recognizer.recognize(listOf(listOf(InkPoint(0.5f, 0.5f))))
        assertNull(result.symbol)
    }
}
