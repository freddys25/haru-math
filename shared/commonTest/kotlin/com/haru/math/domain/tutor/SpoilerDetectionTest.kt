package com.haru.math.domain.tutor

import com.haru.math.data.createBffHttpClient
import com.haru.math.data.tutor.BffTutorClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Certificacion del filtro anti-spoilers de Ola 2.
 *
 * Cubre las cuatro capas de deteccion (numero exacto, palabras numericas,
 * frases reveladoras y similaridad de Levenshtein), la integracion con
 * [BffTutorClient] antes de la voz y el respeto al acierto ya aceptado.
 */
class SpoilerDetectionTest {

    private val jsonHeaders =
        headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun context(
        accepted: Boolean = false,
        failed: Int = 0,
        expected: String = "56",
        hint: String = "Cuenta los grupos de uno en uno.",
    ): TutorContext = TutorContext(
        unidad = 4,
        titulo_unidad = "La multiplicacion",
        nivel = "4.4",
        titulo_nivel = "Los numeros dificiles",
        operacion = "MUL",
        enunciado = "7 por 8 es igual a cuanto",
        resultado_correcto_interno = expected,
        respuesta_del_nino = "54",
        diagnostico_error = "OFF_BY_ONE_GROUP",
        pista_local = hint,
        pregunta_o_duda_del_nino = "",
        respuesta_aceptada = accepted,
        andamiaje = "FREE_DRAW",
        intentos_fallidos = failed,
    )

    private fun socratic(
        text: String,
        emotion: TutorAvatarEmotion = TutorAvatarEmotion.ANIMANDO,
        action: TutorUiAction = TutorUiAction.RESALTAR_OBJETOS,
        level: Int = 1,
    ): TutorResponseSocratic = TutorResponseSocratic(
        emocionAvatar = emotion,
        textoVoz = text,
        accionUi = action,
        nivelPista = level,
    )

    private fun client(engine: MockEngine): BffTutorClient =
        BffTutorClient("http://bff.test", createBffHttpClient(engine))

    @Test
    fun exact_number_in_voice_is_replaced_with_local_hint() {
        val ctx = context(expected = "56")
        val guarded = TutorReplyGuard.sanitize(socratic("La respuesta es 56."), ctx)

        assertEquals(ctx.pista_local, guarded.textoVoz)
        assertEquals(TutorAvatarEmotion.ANIMANDO, guarded.emocionAvatar)
    }

    @Test
    fun number_in_words_is_replaced_with_local_hint() {
        val ctx = context(expected = "56")
        val guarded = TutorReplyGuard.sanitize(socratic("Son cincuenta y seis estrellas."), ctx)

        assertEquals(ctx.pista_local, guarded.textoVoz)
    }

    @Test
    fun reveal_keyword_is_replaced_with_local_hint() {
        val ctx = context(expected = "56")
        val guarded = TutorReplyGuard.sanitize(socratic("La respuesta es la que ya sabes."), ctx)

        assertEquals(ctx.pista_local, guarded.textoVoz)
    }

    @Test
    fun clean_voice_is_kept() {
        val ctx = context(expected = "56")
        val text = "Cuenta los grupos de uno en uno."
        val guarded = TutorReplyGuard.sanitize(socratic(text), ctx)

        assertEquals(text, guarded.textoVoz)
    }

    @Test
    fun malformed_json_falls_back_to_safe_reply() = runTest {
        val engine = MockEngine {
            respond(
                content = "{esto no es json",
                status = HttpStatusCode.OK,
                headers = jsonHeaders,
            )
        }
        val ctx = context(expected = "56")

        val reply = client(engine).ask(ctx)

        assertEquals(ctx.pista_local, reply.text)
        assertFalse(reply.text.contains("{"))
        assertFalse(TutorReplyGuard.revealsSolution(reply.text, "56"))
    }

    @Test
    fun number_inside_larger_number_is_not_a_spoiler() {
        val ctx = context(expected = "56")
        val text = "Hay 156 estrellas en el cielo."
        val guarded = TutorReplyGuard.sanitize(socratic(text), ctx)

        assertEquals(text, guarded.textoVoz)
    }

    @Test
    fun fraction_written_in_words_is_replaced() {
        val ctx = context(expected = "3/4", hint = "Pinta la parte que falta.")
        val guarded = TutorReplyGuard.sanitize(socratic("Son tres cuartos del pastel."), ctx)

        assertEquals(ctx.pista_local, guarded.textoVoz)
    }

    @Test
    fun similar_textual_answer_is_detected_by_similarity() {
        val ctx = context(expected = "cincuenta y seis", hint = "Cuenta otra vez.")
        val guarded = TutorReplyGuard.sanitize(socratic("Cincuenta y seis amigos esperan."), ctx)

        assertEquals(ctx.pista_local, guarded.textoVoz)
    }

    @Test
    fun short_unrelated_text_is_not_flagged() {
        val ctx = context(expected = "cincuenta y seis")
        val text = "Cuenta seis dedos."
        val guarded = TutorReplyGuard.sanitize(socratic(text), ctx)

        assertEquals(text, guarded.textoVoz)
        assertFalse(TutorReplyGuard.revealsSolution(text, "cincuenta y seis"))
    }

    @Test
    fun accepted_answer_keeps_model_text() {
        val ctx = context(accepted = true, expected = "56")
        val text = "La respuesta es 56."
        val guarded = TutorReplyGuard.guardSocratic(socratic(text), ctx)

        assertEquals(text, guarded.textoVoz)
        assertEquals(TutorAvatarEmotion.CELEBRANDO, guarded.emocionAvatar)
        assertEquals(TutorUiAction.HABILITAR_SIGUIENTE, guarded.accionUi)
        assertEquals(0, guarded.nivelPista)
    }

    @Test
    fun replaced_reply_uses_empathy_emotion() {
        val guarded = TutorReplyGuard.sanitize(socratic("La respuesta es 56."), context())

        assertEquals("animando", guarded.emocionAvatar.wire)
        assertEquals(HaruEmotion.EMPATIA_SUAVE, guarded.emocionAvatar.toHaruEmotion())
    }

    @Test
    fun blank_voice_receives_the_local_hint() {
        val ctx = context(expected = "56")
        val guarded = TutorReplyGuard.sanitize(socratic("   "), ctx)

        assertEquals(ctx.pista_local, guarded.textoVoz)
        assertTrue(TutorVoiceRules.isCompliant(guarded.textoVoz))
    }

    @Test
    fun bff_client_filters_socratic_reply_before_voice() = runTest {
        val socratic = """
            {"emocion_avatar":"celebrando","texto_voz":"La respuesta es 56.",
             "accion_ui":"habilitar_siguiente","nivel_pista":0}
        """.trimIndent()
        val engine = MockEngine {
            respond(content = socratic, status = HttpStatusCode.OK, headers = jsonHeaders)
        }
        val ctx = context(expected = "56")

        val reply = client(engine).ask(ctx)

        assertEquals(ctx.pista_local, reply.text)
        assertFalse(TutorReplyGuard.revealsSolution(reply.text, "56"))
        assertEquals(HaruEmotion.EMPATIA_SUAVE, reply.emotion)
    }

    @Test
    fun bff_client_keeps_clean_socratic_reply() = runTest {
        val socratic = """
            {"emocion_avatar":"animando","texto_voz":"Cuenta los grupos otra vez.",
             "accion_ui":"resaltar_objetos","nivel_pista":1}
        """.trimIndent()
        val engine = MockEngine {
            respond(content = socratic, status = HttpStatusCode.OK, headers = jsonHeaders)
        }

        val reply = client(engine).ask(context(expected = "56"))

        assertEquals("Cuenta los grupos otra vez.", reply.text)
        assertEquals(TutorUiAction.RESALTAR_OBJETOS, reply.socratic?.accionUi)
        assertEquals(1, reply.socratic?.nivelPista)
    }

    @Test
    fun levenshtein_similarity_and_distance_are_consistent() {
        assertEquals(0, TutorReplyGuard.levenshtein("casa", "casa"))
        assertEquals(1, TutorReplyGuard.levenshtein("casa", "caza"))
        assertEquals(0.75, TutorReplyGuard.similarity("casa", "caza"))
        assertEquals(1.0, TutorReplyGuard.similarity("Niño", "nino"))
        assertEquals(0.0, TutorReplyGuard.similarity("", "x"))
        assertTrue(TutorReplyGuard.similarity("cincuenta y seis", "Cincuenta y seis") >= TutorReplyGuard.MIN_SIMILARITY)
    }
}
