package com.haru.math

import com.haru.math.domain.lab.LabEvent
import com.haru.math.domain.lab.LabNarrator
import com.haru.math.domain.math.NumberWords
import com.haru.math.domain.tutor.HaruPromptBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LabPedagogyTest {

    private val prompts = HaruPromptBuilder()
    private val narrator = LabNarrator()
    private val prohibidas = listOf("procedural", "ScaffoldLevel", "FULL_TRACE", "FAINT_HINT", "FREE_DRAW")

    @Test
    fun `los cinco laboratorios tienen bienvenida e instruction tactile sin texto tecnico`() {
        (1..5).forEach { unit ->
            val intro = prompts.labIntro(unit)
            val stage = prompts.labStagePrompt(unit)
            assertTrue("Laboratorio $unit", intro.length > 60)
            assertTrue("Laboratorio $unit", stage.length > 30)
            prohibidas.forEach { palabra ->
                assertFalse("Laboratorio $unit contiene $palabra", intro.contains(palabra, ignoreCase = true))
                assertFalse("Laboratorio $unit contiene $palabra", stage.contains(palabra, ignoreCase = true))
            }
        }
    }

    @Test
    fun `la bienvenida del laboratorio de fracciones es la de la especificacion`() {
        assertEquals(
            "¡Bienvenido al Laboratorio de Fracciones! Elige en cuántas partes iguales cortar " +
                "el pastel y toca las porciones para pintarlas y escuchar cómo se llama cada fracción.",
            prompts.labIntro(5),
        )
    }

    @Test
    fun `los numeros se leen en palabras`() {
        assertEquals("cero", NumberWords.word(0))
        assertEquals("veintiuno", NumberWords.word(21))
        assertEquals("treinta y cuatro", NumberWords.word(34))
        assertEquals("noventa y nueve", NumberWords.word(99))
    }

    @Test
    fun `las fracciones se nombran con palabras`() {
        assertEquals("Un medio", NumberWords.fraction(1, 2))
        assertEquals("Tres quintos", NumberWords.fraction(3, 5))
        assertEquals("Dos cuartos", NumberWords.fraction(2, 4))
    }

    @Test
    fun `el laboratorio de cantidades narra decenas y unidades en palabras`() {
        val texto = narrator.narrate(1, LabEvent.ObjectsGrouped(34, 3, 4))
        assertEquals(
            "¡Has formado treinta y cuatro: tres decenas y cuatro unidades sueltas!",
            texto,
        )
    }

    @Test
    fun `cruzar el cero se narra con signo menos`() {
        val texto = narrator.narrate(3, LabEvent.NumberLineMoved(2, -3, 3))
        assertTrue(texto, texto.contains("Cruzaste el cero"))
        assertTrue(texto, texto.contains("menos tres"))
    }

    @Test
    fun `girar la cuadrricula comprueba la conmutatividad sin cambiar el total`() {
        val texto = narrator.narrate(4, LabEvent.GroupBuilt(3, 4, 12, rotated = true))
        assertTrue(texto, texto.contains("cuatro por tres"))
        assertTrue(texto, texto.contains("doce"))
        assertTrue(texto, texto.contains("no cambia"))
    }

    @Test
    fun `tocar el pastel nombra la fraccion`() {
        val texto = narrator.narrate(5, LabEvent.FractionCut(5, 3, "fraction"))
        assertTrue(texto, texto.startsWith("Tres quintos"))
        assertTrue(texto, texto.contains("arriba 3, abajo 5"))
        assertTrue(texto, texto.contains("dividido entre"))
    }
}
