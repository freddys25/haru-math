package com.haru.math

import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.curriculum.LevelId
import com.haru.math.domain.curriculum.NodeType
import com.haru.math.domain.curriculum.ScaffoldLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurriculumRepositoryTest {

    private val repository = CurriculumRepository()

    @Test
    fun `el arbol tiene cinco unidades y todos sus nodos`() {
        assertEquals(5, repository.units().size)
        assertEquals(40, repository.units().sumOf { it.lessons.size })
        assertEquals(50, repository.allNodes().size)
        assertEquals(5, repository.allNodes().count { it.kind == NodeType.LAB })
        assertEquals(5, repository.allNodes().count { it.kind == NodeType.CHEST_BOSS })
    }

    @Test
    fun `el andamiaje avanza de trace a libre`() {
        assertEquals(ScaffoldLevel.FULL_TRACE, repository.lesson(LevelId(1, 1))!!.scaffold)
        assertEquals(ScaffoldLevel.FAINT_HINT, repository.lesson(LevelId(1, 6))!!.scaffold)
        assertEquals(ScaffoldLevel.FREE_DRAW, repository.lesson(LevelId(5, 3))!!.scaffold)
        assertEquals(ScaffoldLevel.FREE_DRAW, repository.lesson(LevelId(4, 7))!!.scaffold)
    }

    @Test
    fun `los colores de las cinco unidades son los del diseno`() {
        val banners = repository.units().map { it.theme.bannerArgb }
        assertEquals(listOf(0xFF58CC02, 0xFF1CB0F6, 0xFFFF9600, 0xFFCE82FF, 0xFF2B70C9), banners)
    }

    @Test
    fun `cada laboratorio pertenece a su unidad`() {
        repository.units().forEach { unit ->
            val lab = repository.lab(unit.theme.index)!!
            assertEquals(unit.theme.index, lab.unit)
            assertTrue(lab.title.isNotBlank())
        }
    }

    @Test
    fun `cada unidad tiene ocho lecciones laboratorio en 9 y cofre en 10`() {
        repository.units().forEach { unit ->
            assertEquals(8, unit.lessons.size)
            assertEquals(9, unit.lab.levelNumber)
            assertEquals(10, unit.chest.levelNumber)
            assertTrue(unit.lessons.all { it.exerciseCount in 5..8 })
        }
        assertEquals(1, repository.globalNumber("lesson-1.1"))
        assertEquals(50, repository.globalNumber("chest-5"))
    }

    @Test
    fun `la progresion es lineal`() {
        val nodes = repository.allNodes()
        assertEquals(nodes[1].id, repository.nextNode(nodes[0].id)?.id)
        assertEquals(nodes[0].id, repository.previousNode(nodes[1].id)?.id)
    }
}
