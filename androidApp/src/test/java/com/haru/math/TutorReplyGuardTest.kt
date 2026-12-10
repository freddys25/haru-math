package com.haru.math

import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.TutorContext
import com.haru.math.domain.tutor.TutorReply
import com.haru.math.domain.tutor.TutorReplyGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorReplyGuardTest {

    private fun context(
        expected: String = "56",
        accepted: Boolean = false,
        hint: String = "Cuenta los grupos de uno en uno.",
    ) = TutorContext(
        unidad = 4,
        titulo_unidad = "La multiplicación",
        nivel = "4.4",
        titulo_nivel = "Los números difíciles",
        operacion = "MUL",
        enunciado = "7 × 8 = ?",
        resultado_correcto_interno = expected,
        respuesta_del_nino = "54",
        diagnostico_error = "OFF_BY_ONE_GROUP",
        pista_local = hint,
        pregunta_o_duda_del_nino = "",
        respuesta_aceptada = accepted,
        andamiaje = "FREE_DRAW",
    )

    @Test
    fun `una respuesta con la solucion y ejercicio pendiente se reemplaza por la pista local`() {
        val reply = TutorReply(HaruEmotion.EXPLICANDO, "La respuesta es 56, prueba otra vez.")
        val guarded = TutorReplyGuard.guard(reply, context())
        assertEquals(HaruEmotion.EMPATIA_SUAVE, guarded.emotion)
        assertEquals("Cuenta los grupos de uno en uno.", guarded.text)
        assertFalse(guarded.text.contains("56"))
    }

    @Test
    fun `un acierto conserva la respuesta del modelo`() {
        val reply = TutorReply(HaruEmotion.EUFORIA, "Ese es el número 56, ¡muy bien!")
        val guarded = TutorReplyGuard.guard(reply, context(accepted = true))
        assertSame(reply, guarded)
        assertEquals("Ese es el número 56, ¡muy bien!", guarded.text)

        val inWords = TutorReply(HaruEmotion.EUFORIA, "Ese es el número cincuenta y seis, ¡muy bien!")
        assertSame(inWords, TutorReplyGuard.guard(inWords, context(accepted = true)))
    }

    @Test
    fun `una respuesta sin la solucion se conserva`() {
        val reply = TutorReply(HaruEmotion.ANIMO_CURIOSO, "Cuenta los grupos despacio y prueba otra vez.")
        val guarded = TutorReplyGuard.guard(reply, context())
        assertSame(reply, guarded)
    }

    @Test
    fun `el filtro solo reemplaza numeros completos`() {
        val harmless = TutorReply(HaruEmotion.EXPLICANDO, "Si tienes 156 caramelos, cuenta por grupos.")
        assertSame(harmless, TutorReplyGuard.guard(harmless, context()))

        val spoiled = TutorReply(HaruEmotion.EXPLICANDO, "Son 56 caramelos.")
        assertFalse(TutorReplyGuard.guard(spoiled, context()).text.contains("56"))
    }

    @Test
    fun `sin pista local usa un texto seguro que no revela la solucion`() {
        val reply = TutorReply(HaruEmotion.EXPLICANDO, "La respuesta es 56.")
        val guarded = TutorReplyGuard.guard(reply, context(hint = ""))
        assertTrue(guarded.text.isNotBlank())
        assertFalse(guarded.text.contains("56"))
        assertEquals(HaruEmotion.EMPATIA_SUAVE, guarded.emotion)
    }

    @Test
    fun `un contexto sin solucion no altera la respuesta`() {
        val reply = TutorReply(HaruEmotion.ANIMO_CURIOSO, "Mira la pizarra y cuenta.")
        val guarded = TutorReplyGuard.guard(reply, context(expected = ""))
        assertSame(reply, guarded)
    }

    @Test
    fun `una pista local con spoiler numerico se sustituye por la pista segura`() {
        val spoiled = context(hint = "La respuesta es 56, inténtalo otra vez.")
        val reply = TutorReply(HaruEmotion.EXPLICANDO, "Casi, la respuesta es 56.")
        val guarded = TutorReplyGuard.guard(reply, spoiled)
        assertEquals(HaruEmotion.EMPATIA_SUAVE, guarded.emotion)
        assertEquals(TutorReplyGuard.safeHint(spoiled), guarded.text)
        assertFalse(guarded.text.contains("56"))
        assertTrue(guarded.text.startsWith("Mira la pizarra"))
    }

    @Test
    fun `una pista local con spoiler en palabras se sustituye por la pista segura`() {
        val spoiled = context(hint = "Cuenta hasta cincuenta y seis para acertar.")
        val reply = TutorReply(HaruEmotion.EXPLICANDO, "Casi, la respuesta es cincuenta y seis.")
        val guarded = TutorReplyGuard.guard(reply, spoiled)
        assertEquals(HaruEmotion.EMPATIA_SUAVE, guarded.emotion)
        assertFalse(guarded.text.contains("cincuenta y seis", ignoreCase = true))
        assertFalse(guarded.text.contains("56"))
    }

    @Test
    fun `la pista local limpia se conserva`() {
        val clean = context(hint = "Cuenta los grupos de uno en uno.")
        assertEquals("Cuenta los grupos de uno en uno.", TutorReplyGuard.safeHint(clean))
    }

    @Test
    fun `la deteccion en palabras respeta los limites del numero`() {
        assertTrue(TutorReplyGuard.containsSolution("La respuesta es cincuenta y seis.", "56"))
        assertTrue(TutorReplyGuard.containsSolution("Es dieciséis.", "16"))
        assertFalse(TutorReplyGuard.containsSolution("Tienes 156 estrellas.", "56"))
        assertFalse(TutorReplyGuard.containsSolution("Cuenta hasta cincuenta y siete.", "56"))
    }
}
