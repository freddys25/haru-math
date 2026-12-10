package com.haru.math

import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.curriculum.LevelId
import com.haru.math.domain.curriculum.Operation
import com.haru.math.domain.math.ErrorDiagnosis
import com.haru.math.domain.math.Exercise
import com.haru.math.domain.math.MathEvaluationEngine
import com.haru.math.domain.math.VisualSpec
import com.haru.math.domain.math.VisualKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MathEvaluationEngineTest {

    private val curriculum = CurriculumRepository()
    private val engine = MathEvaluationEngine()

    @Test
    fun `cada nivel genera un resultado exacto`() {
        val levels = curriculum.getAllLevels()
        assertEquals(50, levels.size)
        levels.forEach { spec ->
            val exercise = engine.generate(spec, attempt = 3)
            assertTrue("Nivel ${spec.levelNumber} sin resultado", exercise.expectedResult.isNotBlank())
            assertTrue("Nivel ${spec.levelNumber} sin pasos", exercise.stepByStepBreakdown.isNotEmpty())
            assertTrue("Nivel ${spec.levelNumber} no evalúa", engine.evaluate(exercise, exercise.expectedResult).isCorrect)
        }
    }

    @Test
    fun `generacion determinista para el mismo intento`() {
        val spec = curriculum.levelSpec(LevelId(4, 4))!!
        assertEquals(engine.generate(spec, 2).expectedResult, engine.generate(spec, 2).expectedResult)
    }

    @Test
    fun `diagnostica operacion confundida en multiplicacion`() {
        assertDiagnosis(mul(5, 3), "8", ErrorDiagnosis.CONFUSED_OPERATION)
    }

    @Test
    fun `diagnostica grupo de mas en multiplicacion`() {
        assertDiagnosis(mul(5, 3), "10", ErrorDiagnosis.OFF_BY_ONE_GROUP)
    }

    @Test
    fun `diagnostica orden en resta`() {
        assertDiagnosis(sub(4, 6), "2", ErrorDiagnosis.ORDER_OR_SIGN_ERROR)
    }

    @Test
    fun `diagnostica acarreo`() {
        val spec = curriculum.levelSpec(LevelId(2, 8))!!
        val exercise = engine.generate(spec, 0).copy(expectedResult = "72", operands = listOf(47, 25))
        assertDiagnosis(exercise, "71", ErrorDiagnosis.CARRY_OVER_ERROR)
    }

    @Test
    fun `diagnostica fraccion invertida`() {
        val exercise = Exercise(
            id = "f", levelId = LevelId(5, 7), operation = Operation.FRACTION,
            prompt = "", visual = VisualSpec(VisualKind.PIE, parts = 4, selectedParts = 3),
            expectedResult = "3/4", stepByStepBreakdown = emptyList(),
            scaffold = curriculum.lesson(LevelId(5, 7))!!.scaffold,
            operands = listOf(3, 4),
        )
        assertDiagnosis(exercise, "4/3", ErrorDiagnosis.FRACTION_INVERTED)
    }

    @Test
    fun `respuesta correcta no genera diagnostico`() {
        val exercise = mul(5, 3)
        val result = engine.evaluate(exercise, "15")
        assertTrue(result.correct)
        assertEquals(ErrorDiagnosis.NONE, result.diagnosis)
    }

    private fun assertDiagnosis(exercise: Exercise, answer: String, expected: ErrorDiagnosis) {
        val result = engine.evaluate(exercise, answer)
        assertEquals("Diagnóstico para $answer", expected, result.diagnosis)
        assertTrue("Debe incluir pista", result.hint.isNotBlank())
    }

    private fun mul(a: Int, b: Int): Exercise = Exercise(
        id = "m", levelId = LevelId(4, 1), operation = Operation.MUL,
        prompt = "$a × $b", visual = VisualSpec(VisualKind.GROUP_ROWS),
        expectedResult = "${a * b}", stepByStepBreakdown = emptyList(),
        scaffold = curriculum.lesson(LevelId(4, 1))!!.scaffold,
        operands = listOf(a, b),
    )

    private fun sub(a: Int, b: Int): Exercise = Exercise(
        id = "s", levelId = LevelId(3, 2), operation = Operation.SUB,
        prompt = "$a − $b", visual = VisualSpec(VisualKind.NUMBER_LINE, label = "$a-$b"),
        expectedResult = "${a - b}", stepByStepBreakdown = emptyList(),
        scaffold = curriculum.lesson(LevelId(3, 2))!!.scaffold,
        operands = listOf(a, b),
    )
}
