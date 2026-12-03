package com.haru.math

import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.math.CanvasInputMode
import com.haru.math.domain.math.MathEvaluationEngine
import com.haru.math.domain.math.PedagogicalExercisePayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Extensión pedagógica de la verificación curricular: los 1.000 ejercicios no solo
 * son válidos matemáticamente, sino que llegan con guion hablado, tarjeta sincronizada
 * y pista estratégica sin spoilers.
 */
class CurriculumPedagogyTest {

    private val repository = CurriculumRepository()
    private val engine = MathEvaluationEngine()
    private val tecnics = listOf("scaffold", "procedural", "full_trace", "faint_hint", "free_draw", "json")

    private fun pedagogy(level: Int, attempt: Int): PedagogicalExercisePayload {
        val spec = repository.levelSpec(level) ?: error("Falta N$level")
        return engine.generate(spec, attempt).pedagogy
    }

    @Test
    fun `los mil ejercicios llevan guion pedagogical completo`() {
        var checked = 0
        repository.getAllLevels().forEach { spec ->
            (0 until 20).forEach { attempt ->
                val exercise = engine.generate(spec, attempt)
                val payload = exercise.pedagogy
                val where = "N${spec.levelNumber}/$attempt"
                assertEquals(where, exercise.id, payload.id)
                assertEquals(where, spec.levelNumber, payload.levelNumber)
                assertEquals(where, spec.unitId, payload.unitId)
                assertTrue("$where sin bienvenida", payload.introSpeech.isNotBlank())
                assertTrue("$where sin tarjeta", payload.haruBubbleText.isNotBlank())
                assertEquals(where, payload.introSpeech, payload.haruBubbleText)
                assertTrue("$where sin accion tactile", payload.stageActionPrompt.isNotBlank())
                assertTrue("$where sin consejo", payload.strategicTipSpeech.isNotBlank())
                assertTrue("$where sin celebration", payload.celebrationSpeech.isNotBlank())
                assertEquals(where, exercise.expectedResult, payload.expectedAnswer)
                tecnics.forEach { term ->
                    assertFalse("$where filtra $term en la voz", payload.introSpeech.contains(term, ignoreCase = true))
                    assertFalse("$where filtra $term en la tarjeta", payload.haruBubbleText.contains(term, ignoreCase = true))
                    assertFalse("$where filtra $term en la accion", payload.stageActionPrompt.contains(term, ignoreCase = true))
                    assertFalse("$where filtra $term en el consejo", payload.strategicTipSpeech.contains(term, ignoreCase = true))
                }
                checked++
            }
        }
        assertEquals(1000, checked)
    }

    @Test
    fun `el modo de entrada coincide con la respuesta esperada`() {
        repository.getAllLevels().forEach { spec ->
            (0 until 20).forEach { attempt ->
                val exercise = engine.generate(spec, attempt)
                val expected = exercise.expectedResult
                val expectedMode = when {
                    expected.contains('/') -> CanvasInputMode.FRACTION_SPLIT
                    spec.levelNumber in 26..30 || spec.levelNumber == 50 || expected.startsWith('-') ->
                        CanvasInputMode.SIGNED_NEGATIVE
                    expected.length > 1 -> CanvasInputMode.MULTI_DIGIT
                    else -> CanvasInputMode.SINGLE_DIGIT
                }
                assertEquals("N${spec.levelNumber}/$attempt", expectedMode, exercise.pedagogy.inputMode)
            }
        }
    }

    @Test
    fun `las instrucciones de los ejercicios no spoilean el resultado`() {
        // N20/30/40/50 son cofres: mencionan la unidad con cifras ("Unidad 2").
        // N45 muestra a propósito la notación «a / b» con cifras: el divisor es
        // parte del enunciado, no un spoiler del cociente.
        val niveles = ((11..18) + (21..28) + (31..38) + (41..44) + listOf(46, 48)).toList()
        niveles.forEach { level ->
            (0 until 20).forEach { attempt ->
                val payload = pedagogy(level, attempt)
                val expected = payload.expectedAnswer
                val spoiler = Regex("""(?<!\d)${Regex.escape(expected)}(?!\d)""")
                assertFalse(
                    "N$level/$attempt spoiler=$expected en ${payload.introSpeech}",
                    spoiler.containsMatchIn(payload.introSpeech),
                )
                assertFalse(
                    "N$level/$attempt consejo con spoiler=$expected",
                    spoiler.containsMatchIn(payload.strategicTipSpeech),
                )
            }
        }
    }

    @Test
    fun `los guiones exactos de la especificacion estan presentes`() {
        assertTrue(pedagogy(1, 0).introSpeech.contains("cesta está completamente vacía"))
        assertTrue(pedagogy(14, 3).introSpeech.startsWith("¡Los Amigos del Diez!"))
        assertTrue(pedagogy(15, 0).introSpeech.contains("el orden no cambia el resultado"))
        assertTrue(pedagogy(47, 0).introSpeech.contains("pastel está dividido en"))
        assertTrue(pedagogy(47, 0).introSpeech.contains("Escribe el"))
        assertTrue(pedagogy(45, 0).introSpeech.contains("signo") || pedagogy(45, 1).introSpeech.contains("/"))
        assertTrue(pedagogy(9, 0).introSpeech.startsWith("¡Bienvenido a nuestro primer laboratorio!"))
        assertTrue(pedagogy(49, 0).introSpeech.startsWith("¡Bienvenido al Laboratorio de Fracciones!"))
    }

    @Test
    fun `tocar los objetos cuenta en voz alta del uno al nueve`() {
        val templates = pedagogy(2, 0).tapNarrationTemplates
        assertEquals(9, templates.size)
        assertEquals("¡Uno!", templates[0])
        assertEquals("¡Uno, dos, tres, cuatro, cinco!", templates[4])
        assertEquals("¡Uno, dos, tres, cuatro, cinco, seis, siete, ocho, nueve!", templates[8])
    }

    @Test
    fun `la fraccion se lee en palabras y separa numerador y denominador`() {
        val payload = pedagogy(47, 0)
        val parts = payload.expectedAnswer.split("/")
        assertEquals(2, parts.size)
        assertEquals(parts[0].toInt(), payload.fractionNumerator)
        assertEquals(parts[1].toInt(), payload.fractionDenominator)
        assertNotNull(payload.stageActionPrompt)
        assertTrue(payload.stageActionPrompt.contains("pastel", ignoreCase = true))
    }
}
