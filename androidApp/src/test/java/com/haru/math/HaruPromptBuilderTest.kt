package com.haru.math

import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.HaruPromptBuilder
import com.haru.math.domain.tutor.TutorContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun `el system instruction remoto no incluye la solucion`() {
        val instruction = builder.buildSystemInstruction(context)
        assertFalse(instruction.contains("resultado_correcto_interno"))
        assertFalse(instruction.contains("56"))
        assertTrue(instruction.contains("REGLA CERO SPOILERS"))
        assertTrue(instruction.contains("NUNCA digas"))
        assertTrue(instruction.contains("\"emocion_avatar\""))
        assertTrue(instruction.contains("\"nivel_pista\""))
        assertTrue(instruction.contains("dedos"))
        assertTrue(instruction.contains("cuaderno"))
    }

    @Test
    fun `parsea el contrato socratico y lo traduce a la emocion interna`() {
        val raw = """{"emocion_avatar":"animando","texto_voz":"Cuenta despacio otra vez.","accion_ui":"resaltar_objetos","nivel_pista":1}"""
        val reply = builder.parseReply(raw)
        assertEquals(HaruEmotion.EMPATIA_SUAVE, reply.emotion)
        assertEquals("Cuenta despacio otra vez.", reply.text)
        assertEquals(1, reply.socratic?.nivelPista)
    }

    @Test
    fun `el system instruction conserva el contexto pedagogical sin la solucion`() {
        val instruction = builder.buildSystemInstruction(context)
        assertTrue(instruction.contains("La multiplicación"))
        assertTrue(instruction.contains("Los números difíciles"))
        assertTrue(instruction.contains("Cuenta los grupos de uno en uno."))
        assertTrue(instruction.contains("\"respuesta_del_nino\":\"54\""))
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

    @Test
    fun `el system instruction sanea una pista local con spoiler numerico`() {
        val contaminated = context.copy(
            resultado_correcto_interno = "56",
            pista_local = "El producto es 56, cuenta los grupos.",
        )
        val instruction = builder.buildSystemInstruction(contaminated)
        assertFalse(instruction.contains("56"))
        assertFalse(instruction.contains("El producto es 56"))
        assertTrue(instruction.contains("Mira la pizarra y cuenta despacio conmigo"))
        assertEquals("El producto es 56, cuenta los grupos.", contaminated.pista_local)
    }

    @Test
    fun `el system instruction sanea una pista local con spoiler en palabras`() {
        val contaminated = context.copy(
            resultado_correcto_interno = "56",
            pista_local = "Piensa en cincuenta y seis grupos.",
        )
        val instruction = builder.buildSystemInstruction(contaminated)
        assertFalse(instruction.contains("cincuenta y seis", ignoreCase = true))
        assertTrue(instruction.contains("Vamos paso a paso."))
    }
}
