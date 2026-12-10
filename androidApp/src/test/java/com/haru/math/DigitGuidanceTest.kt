package com.haru.math

import com.haru.math.domain.curriculum.LevelId
import com.haru.math.domain.curriculum.Operation
import com.haru.math.domain.curriculum.ScaffoldLevel
import com.haru.math.domain.math.Exercise
import com.haru.math.domain.math.VisualKind
import com.haru.math.domain.math.VisualSpec
import com.haru.math.domain.tutor.HaruPromptBuilder
import com.haru.math.graphics.DigitRecognizer
import com.haru.math.graphics.InkPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class DigitGuidanceTest {

    private val builder = HaruPromptBuilder()

    @Test
    fun `normaliza letras parecidas a digitos`() {
        val equivalencias = mapOf(
            "O" to "0", "o" to "0", "I" to "1", "l" to "1",
            "Z" to "2", "z" to "2", "E" to "3", "€" to "3",
            "A" to "4", "H" to "4", "+" to "4", "S" to "5", "s" to "5",
            "$" to "5", "b" to "6", "G" to "6", "T" to "7", "/" to "7",
            "?" to "7", "B" to "8", "&" to "8", "g" to "9", "q" to "9", "P" to "9",
        )
        equivalencias.forEach { (candidate, digit) ->
            assertEquals(candidate, digit, DigitRecognizer.normalize(candidate, digit))
        }
    }

    @Test
    fun `no reescribe letras fuera de un contexto de un solo digito`() {
        assertNull(DigitRecognizer.normalize("S", "12"))
        assertNull(DigitRecognizer.normalize("O", null))
        assertEquals("0", DigitRecognizer.normalize("O", "0"))
    }

    @Test
    fun `normaliza tambien el campo de texto sin romper fracciones`() {
        assertEquals("5", DigitRecognizer.normalizeTyped("S", "5"))
        assertEquals("1/2", DigitRecognizer.normalizeTyped("1/2", "1/2"))
    }

    @Test
    fun `un ovalo cerrado se acepta como cero y una recta no`() {
        val oval = (0..24).map { step ->
            val angle = 2.0 * PI * step / 24.0
            InkPoint(50f + 20f * cos(angle).toFloat(), 100f + 40f * sin(angle).toFloat())
        }
        assertTrue(DigitRecognizer.isClosedOval(listOf(oval)))

        val recta = (0..12).map { step -> InkPoint(step * 10f, 100f) }
        assertFalse(DigitRecognizer.isClosedOval(listOf(recta)))
    }

    @Test
    fun `el cero explica significado y forma con palabras de profesora`() {
        assertEquals(
            "¡Mira! La cesta está completamente vacía, no hay ninguna manzana. " +
                "En matemáticas, cuando no tenemos nada de nada, usamos el número cero, " +
                "que tiene forma de óvalo como un huevito. Dibújalo encima de la línea punteada.",
            builder.zeroExplanation(),
        )
    }

    @Test
    fun `los digitos del dos al nueve tienen guia hablada`() {
        assertEquals(
            "Mira, hay dos manzanas. Tócalas para contarlas y luego dibuja el número dos: " +
                "empieza arriba con una curvita, baja inclinado y haz su base recta.",
            builder.digitGuidance('2'),
        )
        ('2'..'9').forEach { digit ->
            val guia = builder.digitGuidance(digit)
            assertTrue("Dígito $digit", guia.length > 40)
            assertFalse("Dígito $digit", guia.contains("procedural"))
        }
    }

    @Test
    fun `la secuencia se narra con los numeros vecinos`() {
        assertEquals(
            "Mira la fila de números: cuatro, cinco... " +
                "¿qué número sigue después del cinco? Dibújalo en la pizarra.",
            builder.sequenceGuidance("Completa la secuencia: 2, 3, 4, 5, __"),
        )
    }

    @Test
    fun `el enunciado hablado de N6 usa la guia de secuencia`() {
        val exercise = Exercise(
            id = "n1.6-test",
            levelId = LevelId(1, 6),
            operation = Operation.COUNT,
            prompt = "Completa la secuencia: 0, 1, 2, 3, __",
            visual = VisualSpec(VisualKind.COUNT_OBJECTS, count = 4, label = "0, 1, 2, 3"),
            expectedResult = "4",
            stepByStepBreakdown = emptyList(),
            scaffold = ScaffoldLevel.FAINT_HINT,
        )
        assertTrue(builder.spokenExercise(exercise).startsWith("Mira la fila de números:"))
    }

    @Test
    fun `el enunciado hablado de respaldo no revela el resultado pendiente`() {
        val exercise = Exercise(
            id = "n1.1-test",
            levelId = LevelId(1, 1),
            operation = Operation.COUNT,
            prompt = "Mira las manzanas y escribe cuántas hay.",
            visual = VisualSpec(VisualKind.COUNT_OBJECTS, count = 3, label = "manzanas"),
            expectedResult = "3",
            stepByStepBreakdown = emptyList(),
            scaffold = ScaffoldLevel.FULL_TRACE,
        )
        val spoken = builder.spokenExercise(exercise)
        assertFalse(spoken.contains("tres", ignoreCase = true))
        assertFalse(spoken.contains("3"))
    }

    @Test
    fun `el conteo en voz alta llega hasta nueve`() {
        assertEquals("¡Uno, dos, tres, cuatro, cinco, seis!", builder.countAloud(6))
        assertEquals("¡Uno, dos, tres, cuatro, cinco, seis, siete, ocho, nueve!", builder.countAloud(9))
    }
}
