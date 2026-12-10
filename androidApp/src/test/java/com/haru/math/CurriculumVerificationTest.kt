package com.haru.math

import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.curriculum.NodeType
import com.haru.math.domain.curriculum.Operation
import com.haru.math.domain.curriculum.PhysicalToolHint
import com.haru.math.domain.curriculum.ScaffoldLevel
import com.haru.math.domain.curriculum.VisualAidType
import com.haru.math.domain.math.Exercise
import com.haru.math.domain.math.MathEvaluationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verificación exhaustiva del currículo: 50 niveles únicos y 1.000 ejercicios.
 */
class CurriculumVerificationTest {

    private val repository = CurriculumRepository()
    private val engine = MathEvaluationEngine()

    @Test
    fun `existen exactamente 50 niveles correlativos y sin duplicados`() {
        val levels = repository.getAllLevels()
        assertEquals(50, levels.size)
        assertEquals((1..50).toList(), levels.map { it.levelNumber })
        assertEquals(50, levels.map { it.levelNumber }.toSet().size)
        assertEquals(50, levels.map { "${it.title}|${it.pedagogicalGoal}" }.toSet().size)
    }

    @Test
    fun `cada nivel tiene el contrato completo y la unidad correcta`() {
        repository.getAllLevels().forEach { spec ->
            assertEquals("Unidad del nivel ${spec.levelNumber}", (spec.levelNumber - 1) / 10 + 1, spec.unitId)
            assertTrue("Título vacío en N${spec.levelNumber}", spec.title.isNotBlank())
            assertTrue("Meta pedagógica vacía en N${spec.levelNumber}", spec.pedagogicalGoal.isNotBlank())
            assertTrue("Scaffold inválido en N${spec.levelNumber}", spec.scaffoldLevel in ScaffoldLevel.entries)
            assertTrue("Ayuda visual inválida en N${spec.levelNumber}", spec.visualAidType in VisualAidType.entries)
            assertTrue("Herramienta inválida en N${spec.levelNumber}", spec.physicalToolHint in PhysicalToolHint.entries)
            val expectedCount = when (spec.nodeType) {
                NodeType.LESSON -> 5
                NodeType.LAB -> 1
                NodeType.CHEST_BOSS -> 8
            }
            assertEquals("Ejercicios en N${spec.levelNumber}", expectedCount, spec.exercisesRequired)
        }
    }

    @Test
    fun `los 50 niveles respetan tipo andamiaje y ayuda visual exactos`() {
        repository.getAllLevels().zip(exactRules).forEach { (spec, rule) ->
            assertEquals("Tipo en N${spec.levelNumber}", rule.nodeType, spec.nodeType)
            assertEquals("Andamiaje en N${spec.levelNumber}", rule.scaffold, spec.scaffoldLevel)
            assertEquals("Ayuda visual en N${spec.levelNumber}", rule.aid, spec.visualAidType)
        }
    }

    @Test
    fun `cada unidad tiene 8 lecciones laboratorio y cofre en los niveles exactos`() {
        val levels = repository.getAllLevels()
        (1..5).forEach { unit ->
            assertEquals("Unidad $unit", 10, levels.count { it.unitId == unit })
            assertEquals("Lecciones unidad $unit", 8, levels.count { it.unitId == unit && it.nodeType == NodeType.LESSON })
            assertTrue(levels.any { it.levelNumber == unit * 10 - 1 && it.nodeType == NodeType.LAB && it.unitId == unit })
            assertTrue(levels.any { it.levelNumber == unit * 10 && it.nodeType == NodeType.CHEST_BOSS && it.unitId == unit })
        }
        assertEquals(listOf(9, 19, 29, 39, 49), levels.filter { it.nodeType == NodeType.LAB }.map { it.levelNumber })
        assertEquals(listOf(10, 20, 30, 40, 50), levels.filter { it.nodeType == NodeType.CHEST_BOSS }.map { it.levelNumber })
        assertEquals(5, repository.units().size)
        assertEquals(50, repository.allNodes().size)
    }

    @Test
    fun `mil ejercicios son validos y su respuesta siempre se acepta`() {
        var generated = 0
        repository.getAllLevels().forEach { spec ->
            (0 until 20).forEach { attempt ->
                val exercise = safeGenerate(spec.levelNumber, attempt)
                assertExerciseSanity(spec.levelNumber, exercise)

                val result = try {
                    engine.evaluate(exercise, exercise.expectedResult)
                } catch (t: Throwable) {
                    throw AssertionError(
                        "N${spec.levelNumber} intento $attempt: evaluate lanzó ${t.javaClass.simpleName}",
                        t,
                    )
                }
                assertNotNull(result)
                assertTrue(
                    "N${spec.levelNumber} intento $attempt: evaluate no aceptó ${exercise.expectedResult}",
                    result.isCorrect,
                )
                generated++
            }
        }
        assertEquals(1000, generated)
    }

    @Test
    fun `los niveles 1 a 22 nunca dan negativos y el 27 siempre los da`() {
        repository.getAllLevels().filter { it.levelNumber in 1..22 }.forEach { spec ->
            (0 until 20).forEach { attempt ->
                val expected = safeGenerate(spec.levelNumber, attempt).expectedResult.toIntOrNull()
                    ?: error("N${spec.levelNumber}: resultado no numérico")
                assertTrue("N${spec.levelNumber} generó $expected", expected >= 0)
            }
        }
        (0 until 20).forEach { attempt ->
            val expected = safeGenerate(27, attempt).expectedResult.toIntOrNull()
                ?: error("N27: resultado no numérico")
            assertTrue("N27 generó $expected", expected < 0)
        }
    }

    @Test
    fun `los niveles 41 a 46 solo generan divisiones exactas`() {
        (41..46).forEach { level ->
            (0 until 20).forEach { attempt ->
                val exercise = safeGenerate(level, attempt)
                assertEquals("N$level no es división", Operation.DIV, exercise.operation)
                val dividend = exercise.operands.getOrNull(0) ?: error("N$level sin dividendo")
                val divisor = exercise.operands.getOrNull(1) ?: error("N$level sin divisor")
                assertTrue("N$level división por cero", divisor != 0)
                assertEquals("N$level división no exacta", 0, dividend % divisor)
                val quotient = exercise.expectedResult.toIntOrNull() ?: error("N$level cociente no entero")
                assertEquals("N$level cociente incorrecto", dividend / divisor, quotient)
                assertFalse("N$level devolvió decimal", exercise.expectedResult.contains("."))
            }
        }
    }

    private data class ExactRule(
        val nodeType: NodeType,
        val scaffold: ScaffoldLevel,
        val aid: VisualAidType,
    )

    private val exactRules: List<ExactRule> = listOf(
        ExactRule(NodeType.LESSON, ScaffoldLevel.FULL_TRACE, VisualAidType.COUNTING_OBJECTS),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FULL_TRACE, VisualAidType.COUNTING_OBJECTS),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FULL_TRACE, VisualAidType.COUNTING_OBJECTS),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FULL_TRACE, VisualAidType.COUNTING_OBJECTS),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FULL_TRACE, VisualAidType.COUNTING_OBJECTS),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FAINT_HINT, VisualAidType.COUNTING_OBJECTS),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FAINT_HINT, VisualAidType.PLACE_VALUE_BLOCKS),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FAINT_HINT, VisualAidType.PLACE_VALUE_BLOCKS),
        ExactRule(NodeType.LAB, ScaffoldLevel.FREE_DRAW, VisualAidType.PLACE_VALUE_BLOCKS),
        ExactRule(NodeType.CHEST_BOSS, ScaffoldLevel.FREE_DRAW, VisualAidType.COUNTING_OBJECTS),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FULL_TRACE, VisualAidType.COUNTING_OBJECTS),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FULL_TRACE, VisualAidType.COUNTING_OBJECTS),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FULL_TRACE, VisualAidType.COUNTING_OBJECTS),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FAINT_HINT, VisualAidType.COUNTING_OBJECTS),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FAINT_HINT, VisualAidType.BALANCE_SCALE),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FAINT_HINT, VisualAidType.BALANCE_SCALE),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FREE_DRAW, VisualAidType.PLACE_VALUE_BLOCKS),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FREE_DRAW, VisualAidType.PLACE_VALUE_BLOCKS),
        ExactRule(NodeType.LAB, ScaffoldLevel.FREE_DRAW, VisualAidType.BALANCE_SCALE),
        ExactRule(NodeType.CHEST_BOSS, ScaffoldLevel.FREE_DRAW, VisualAidType.NONE),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FULL_TRACE, VisualAidType.COUNTING_OBJECTS),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FULL_TRACE, VisualAidType.COUNTING_OBJECTS),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FAINT_HINT, VisualAidType.NUMBER_LINE),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FAINT_HINT, VisualAidType.PLACE_VALUE_BLOCKS),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FAINT_HINT, VisualAidType.PLACE_VALUE_BLOCKS),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FREE_DRAW, VisualAidType.NUMBER_LINE),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FREE_DRAW, VisualAidType.NUMBER_LINE),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FREE_DRAW, VisualAidType.NUMBER_LINE),
        ExactRule(NodeType.LAB, ScaffoldLevel.FREE_DRAW, VisualAidType.NUMBER_LINE),
        ExactRule(NodeType.CHEST_BOSS, ScaffoldLevel.FREE_DRAW, VisualAidType.NONE),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FAINT_HINT, VisualAidType.ARRAY_GRID),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FAINT_HINT, VisualAidType.ARRAY_GRID),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FREE_DRAW, VisualAidType.ARRAY_GRID),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FREE_DRAW, VisualAidType.ARRAY_GRID),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FREE_DRAW, VisualAidType.NONE),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FREE_DRAW, VisualAidType.ARRAY_GRID),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FREE_DRAW, VisualAidType.NONE),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FREE_DRAW, VisualAidType.NONE),
        ExactRule(NodeType.LAB, ScaffoldLevel.FREE_DRAW, VisualAidType.ARRAY_GRID),
        ExactRule(NodeType.CHEST_BOSS, ScaffoldLevel.FREE_DRAW, VisualAidType.NONE),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FAINT_HINT, VisualAidType.COUNTING_OBJECTS),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FAINT_HINT, VisualAidType.ARRAY_GRID),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FREE_DRAW, VisualAidType.NONE),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FREE_DRAW, VisualAidType.NONE),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FREE_DRAW, VisualAidType.NONE),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FREE_DRAW, VisualAidType.NONE),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FREE_DRAW, VisualAidType.FRACTION_PIE),
        ExactRule(NodeType.LESSON, ScaffoldLevel.FREE_DRAW, VisualAidType.FRACTION_PIE),
        ExactRule(NodeType.LAB, ScaffoldLevel.FREE_DRAW, VisualAidType.FRACTION_PIE),
        ExactRule(NodeType.CHEST_BOSS, ScaffoldLevel.FREE_DRAW, VisualAidType.NONE),
    )

    private fun safeGenerate(levelNumber: Int, attempt: Int): Exercise {
        val spec = repository.levelSpec(levelNumber) ?: error("Falta el nivel $levelNumber")
        return try {
            engine.generate(spec, attempt)
        } catch (t: Throwable) {
            throw AssertionError(
                "N$levelNumber intento $attempt: generate lanzó ${t.javaClass.simpleName}: ${t.message}",
                t,
            )
        }
    }

    private fun assertExerciseSanity(levelNumber: Int, exercise: Exercise) {
        assertTrue("N$levelNumber sin enunciado", exercise.prompt.isNotBlank())
        assertTrue("N$levelNumber sin resultado", exercise.expectedResult.isNotBlank())
        assertFalse("N$levelNumber produjo NaN", exercise.expectedResult.contains("NaN", ignoreCase = true))
        assertTrue("N$levelNumber sin desglose", exercise.stepByStepBreakdown.isNotEmpty())
        exercise.operands.forEach { operand ->
            assertFalse("N$levelNumber operando NaN", operand.toDouble().isNaN())
        }
        if (exercise.operation == Operation.DIV) {
            val divisor = exercise.operands.getOrNull(1)
            assertNotNull("N$levelNumber sin divisor", divisor)
            assertTrue("N$levelNumber división por cero", divisor != 0)
        }
    }
}
