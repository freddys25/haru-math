package com.haru.math.presentation

import com.haru.math.domain.curriculum.CurriculumNode
import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.progress.InMemoryProgressRepository
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals

class MapViewModelTest {

    private val progress = InMemoryProgressRepository()
    private val curriculum = CurriculumRepository(progress)
    private val scope = TestScope()
    private val viewModel = MapViewModel(curriculum, progress, scope = scope)

    @Test
    fun lessonIdFor_handlesAllNodeTypes() {
        val allNodes = curriculum.allNodes()
        
        // N1 (1.1)
        val n1 = allNodes[0]
        assertEquals("1.1", viewModel.lessonIdFor(n1))
        
        // N9 (1.9 Lab)
        val n9 = allNodes[8]
        assertEquals(CurriculumNode.Lab::class, n9::class)
        assertEquals("1.9", viewModel.lessonIdFor(n9))
        
        // N10 (1.10 Chest)
        val n10 = allNodes[9]
        assertEquals(CurriculumNode.Chest::class, n10::class)
        assertEquals("1.10", viewModel.lessonIdFor(n10))
        
        // N11 (2.1)
        val n11 = allNodes[10]
        assertEquals("2.1", viewModel.lessonIdFor(n11))
    }
}
