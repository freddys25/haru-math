package com.haru.math

import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.HaruPromptBuilder
import com.haru.math.domain.tutor.TutorContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HaruPromptBuilderTest {

    private val builder = HaruPromptBuilder()

    private val context = TutorContext(
        unidad = 4,
        titulo_unidad = "La multiplicación",
        nivel = "4.4",
        titulo_nivel = "Los números difíciles",
        operacion = "MUL",
        enunciado = "7 × 8 = ?",
        resultado_correcto_interno = "56",
        respuesta_del_nino = "54",
        diagnostico_error = "OFF_BY_ONE_GROUP",
        pista_local = "Cuenta los grupos de uno en uno.",
        pregunta_o_duda_del_nino = "¿Por qué?",
        respuesta_aceptada = false,
        andamiaje = "FREE_DRAW",
    )

    @Test
    fun `el system instruction lleva el estado en json y la regla cero spoilers`() {
        val instruction = builder.buildSystemInstruction(context)
        assertTrue(instruction.contains("\"resultado_correcto_interno\""))
        assertTrue(instruction.contains("56"))
        assertTrue(instruction.contains("REGLA CERO SPOILERS"))
        assertTrue(instruction.contains("NUNCA digas el valor"))
        assertTrue(instruction.contains("[EMOCION:"))
        assertTrue(instruction.contains("dedos"))
        assertTrue(instruction.contains("cuaderno"))
    }

    @Test
    fun `parsea la etiqueta emocional y limpia el texto`() {
        val reply = builder.parseReply("[EMOCION:empatia_suave] Casi, ¿lo probamos otra vez?")
        assertEquals(HaruEmotion.EMPATIA_SUAVE, reply.emotion)
        assertEquals("Casi, ¿lo probamos otra vez?", reply.text)
    }

    @Test
    fun `sin etiqueta usa explicando`() {
        val reply = builder.parseReply("Mira la recta numérica.")
        assertEquals(HaruEmotion.EXPLICANDO, reply.emotion)
        assertEquals("Mira la recta numérica.", reply.text)
    }
}
