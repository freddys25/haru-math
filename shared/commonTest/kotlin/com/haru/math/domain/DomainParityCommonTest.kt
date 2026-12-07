package com.haru.math.domain

import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.curriculum.LevelAccessState
import com.haru.math.domain.curriculum.NodeType
import com.haru.math.domain.curriculum.Operation
import com.haru.math.domain.lab.LabEvent
import com.haru.math.domain.lab.LabNarrator
import com.haru.math.domain.math.ErrorDiagnosis
import com.haru.math.domain.math.MathEvaluationEngine
import com.haru.math.domain.progress.InMemoryProgressRepository
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.HaruPromptBuilder
import com.haru.math.domain.tutor.TutorContext
import com.haru.math.domain.tutor.TutorReply
import com.haru.math.domain.tutor.TutorReplyGuard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Certificacion multiplataforma del nucleo de dominio compartido (Android + Wasm).
 */
class DomainParityCommonTest {

    private val repository = CurriculumRepository()
    private val engine = MathEvaluationEngine()
    private val promptBuilder = HaruPromptBuilder()
    private val labNarrator = LabNarrator()

    @Test
    fun curriculum_has_50_unique_levels_and_5_units() {
        val levels = repository.getAllLevels()
        assertEquals(50, levels.size)
        assertEquals(5, repository.units().size)
        assertEquals(50, repository.allNodes().size)
        assertEquals(50, levels.map { "${it.title}|${it.pedagogicalGoal}" }.toSet().size)
        (1..5).forEach { unit ->
            assertEquals(8, levels.count { it.unitId == unit && it.nodeType == NodeType.LESSON })
            assertEquals(1, levels.count { it.unitId == unit && it.nodeType == NodeType.LAB })
            assertEquals(1, levels.count { it.unitId == unit && it.nodeType == NodeType.CHEST_BOSS })
        }
    }

    @Test
    fun all_1000_exercises_evaluate_deterministically_and_avoid_spoilers() {
        var total = 0
        repository.getAllLevels().forEach { spec ->
            (0 until 20).forEach { attempt ->
                val a = engine.generate(spec, attempt)
                val b = engine.generate(spec, attempt)
                assertEquals(a.id, b.id)
                assertEquals(a.expectedResult, b.expectedResult)
                assertTrue(engine.evaluate(a, a.expectedResult).correct)

                val ctx = TutorContext(
                    unidad = spec.unitId,
                    titulo_unidad = spec.title,
                    nivel = "${spec.unitId}.${spec.localLevel}",
                    titulo_nivel = spec.title,
                    operacion = a.operation.name,
                    enunciado = a.prompt,
                    resultado_correcto_interno = a.expectedResult,
                    respuesta_del_nino = "999",
                    diagnostico_error = ErrorDiagnosis.GENERAL_MISMATCH.wireName,
                    pista_local = a.hintPool.firstOrNull().orEmpty(),
                    pregunta_o_duda_del_nino = "",
                    respuesta_aceptada = false,
                    andamiaje = spec.scaffoldLevel.name,
                )
                val instruction = promptBuilder.buildSystemInstruction(ctx)
                assertFalse(instruction.contains("resultado_correcto_interno"))

                val guarded = TutorReplyGuard.guard(
                    TutorReply(HaruEmotion.EXPLICANDO, "La respuesta es ${a.expectedResult}."),
                    ctx,
                )
                assertFalse(TutorReplyGuard.containsSolution(guarded.text, a.expectedResult))
                total++
            }
        }
        assertEquals(1000, total)
    }

    @Test
    fun qa_mode_unlocks_without_mutating_progress() {
        val progress = InMemoryProgressRepository()
        val unlock = MutableStateFlow(false)
        val repo = CurriculumRepository(progress, unlock)
        val firstId = repo.nodeFor(repo.levelSpec(1)!!.levelId)!!.id
        progress.markComplete(firstId)

        unlock.value = true
        assertEquals(LevelAccessState.AVAILABLE_QA, repo.getLevelState(50))
        unlock.value = false
        assertEquals(LevelAccessState.COMPLETED, repo.getLevelState(1))
        assertEquals(LevelAccessState.AVAILABLE, repo.getLevelState(2))
        assertEquals(LevelAccessState.LOCKED, repo.getLevelState(3))
    }

    @Test
    fun lab_narrator_works_across_units_without_network() {
        assertTrue(labNarrator.narrate(1, LabEvent.ObjectsGrouped(12, 1, 2)).contains("decena"))
        assertTrue(labNarrator.narrate(3, LabEvent.NumberLineMoved(1, -2, 2)).contains("negativos"))
        assertTrue(labNarrator.narrate(5, LabEvent.FractionCut(4, 1, "fraction")).isNotBlank())
    }

    @Test
    fun word_boundary_guard_blocks_number_words_in_wasm_and_jvm() {
        assertTrue(TutorReplyGuard.containsSolution("La respuesta es cincuenta y seis.", "56"))
        assertFalse(TutorReplyGuard.containsSolution("Tienes 156 estrellas.", "56"))
        assertFalse(TutorReplyGuard.containsSolution("Cuenta cincuenta y siete.", "56"))
    }
}
