package com.haru.math

import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.curriculum.LevelAccessState
import com.haru.math.domain.progress.InMemoryProgressRepository
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifica que el desbloqueo QA sea total, temporal y no destructivo. */
class QaModeTest {

    private val progress = InMemoryProgressRepository()
    private val unlock = MutableStateFlow(false)
    private val repository = CurriculumRepository(progress, unlock)

    @Test
    fun `sin QA el acceso sigue la progresion real`() {
        assertEquals(LevelAccessState.AVAILABLE, repository.getLevelState(1))
        assertEquals(LevelAccessState.LOCKED, repository.getLevelState(2))
        assertEquals(LevelAccessState.LOCKED, repository.getLevelState(9))
        // El cofre ya se abre sin depender de una lección: su predecesor es el laboratorio.
        assertEquals(LevelAccessState.AVAILABLE, repository.getLevelState(10))
    }

    @Test
    fun `con QA los 50 niveles quedan interactivos`() {
        unlock.value = true
        (1..50).forEach { level ->
            assertEquals("N$level", LevelAccessState.AVAILABLE_QA, repository.getLevelState(level))
        }
        assertEquals(LevelAccessState.AVAILABLE_QA, repository.getLevelState(9))
        assertEquals(LevelAccessState.AVAILABLE_QA, repository.getLevelState(49))
        assertEquals(LevelAccessState.AVAILABLE_QA, repository.getLevelState(50))
    }

    @Test
    fun `apagar QA restaura exactamente el progreso previo`() {
        val firstNodeId = repository.nodeFor(repository.levelSpec(1)!!.levelId)!!.id
        progress.markComplete(firstNodeId)
        val before = progress.completed()
        assertEquals(LevelAccessState.COMPLETED, repository.getLevelState(1))
        assertEquals(LevelAccessState.AVAILABLE, repository.getLevelState(2))

        unlock.value = true
        assertEquals(LevelAccessState.AVAILABLE_QA, repository.getLevelState(1))
        assertEquals(LevelAccessState.AVAILABLE_QA, repository.getLevelState(2))
        assertEquals(before, progress.completed())

        unlock.value = false
        assertEquals(LevelAccessState.COMPLETED, repository.getLevelState(1))
        assertEquals(LevelAccessState.AVAILABLE, repository.getLevelState(2))
        assertEquals(LevelAccessState.LOCKED, repository.getLevelState(3))
        assertEquals(before, progress.completed())
        assertTrue(progress.isComplete(firstNodeId))
    }
}
