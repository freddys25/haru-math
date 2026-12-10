package com.haru.math

import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.math.Exercise
import com.haru.math.domain.math.MathEvaluationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T-MATH-03: ninguna pista local, ni la del generador ni la de evaluación tras un
 * fallo, puede adelantar la respuesta esperada cuando el enunciado todavía no la
 * muestra. Complementa la auditoría de voz de [CurriculumPedagogyTest].
 */
class HintSpoilerTest {

    private val repository = CurriculumRepository()
    private val engine = MathEvaluationEngine()

    private fun containsToken(text: String, token: String): Boolean {
        if (token.isBlank()) return false
        return Regex("""(?<!\d)${Regex.escape(token)}(?!\d)""").containsMatchIn(text)
    }

    /**
     * Respuestas incorrectas variadas para forzar las ramas de diagnóstico del
     * motor (operación confundida, desfase de grupo, orden, signo y general).
     */
    private fun wrongCandidates(exercise: Exercise): List<String> {
        val expected = exercise.expectedResult
        val a = exercise.operands.getOrNull(0)
        val b = exercise.operands.getOrNull(1)
        val candidates = linkedSetOf("texto")
        expected.toIntOrNull()?.let { value ->
            candidates += (value - 2).toString()
            candidates += (value - 1).toString()
            candidates += (value + 1).toString()
            candidates += (value + 2).toString()
        }
        if (a != null) candidates += a.toString()
        if (b != null) candidates += b.toString()
        if (a != null && b != null) {
            candidates += (a + b).toString()
            candidates += (a - b).toString()
            candidates += (b - a).toString()
            candidates += (a * b).toString()
        }
        val normalizedExpected = expected.replace(" ", "")
        return candidates.filter { it.replace(" ", "") != normalizedExpected }
    }

    @Test
    fun `ninguna pista del generador adelanta la respuesta esperada`() {
        var checked = 0
        repository.getAllLevels().forEach { spec ->
            (0 until 20).forEach { attempt ->
                val exercise = engine.generate(spec, attempt)
                val expected = exercise.expectedResult
                if (!containsToken(exercise.prompt, expected)) {
                    exercise.hintPool.forEach { hint ->
                        assertFalse(
                            "N${spec.levelNumber}/$attempt filtra '$expected' en la pista '$hint'",
                            containsToken(hint, expected),
                        )
                    }
                }
                checked++
            }
        }
        assertEquals(1000, checked)
    }

    @Test
    fun `ninguna pista de evaluacion tras un fallo adelanta la respuesta esperada`() {
        var checkedHints = 0
        repository.getAllLevels().forEach { spec ->
            (0 until 20).forEach { attempt ->
                val exercise = engine.generate(spec, attempt)
                val expected = exercise.expectedResult
                val promptShowsAnswer = containsToken(exercise.prompt, expected)
                wrongCandidates(exercise).forEach { candidate ->
                    val result = engine.evaluate(exercise, candidate)
                    if (!result.isCorrect && !promptShowsAnswer) {
                        assertFalse(
                            "N${spec.levelNumber}/$attempt con respuesta '$candidate' filtra " +
                                "'$expected' en la pista '${result.hint}'",
                            containsToken(result.hint, expected),
                        )
                        checkedHints++
                    }
                }
            }
        }
        assertTrue("no se revisó ninguna pista de evaluación", checkedHints > 0)
    }

    @Test
    fun `la pista de N41 no contiene el cociente`() {
        val spec = repository.levelSpec(41) ?: error("Falta N41")
        (0 until 20).forEach { attempt ->
            val exercise = engine.generate(spec, attempt)
            val expected = exercise.expectedResult
            exercise.hintPool.forEach { hint ->
                assertFalse(
                    "N41/$attempt pista '$hint' contiene el cociente $expected",
                    containsToken(hint, expected),
                )
            }
            assertTrue(
                "N41/$attempt perdió la guía de reparto",
                exercise.hintPool.any { it.contains("Reparte de uno en uno") },
            )
        }
    }
}
