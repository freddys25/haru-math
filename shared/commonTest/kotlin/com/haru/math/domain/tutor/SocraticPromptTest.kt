package com.haru.math.domain.tutor

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Certificacion del contrato socratico: esquema JSON, reglas de voz, andamiaje
 * por intentos fallidos y cero spoilers.
 */
class SocraticPromptTest {

    private val builder = HaruPromptBuilder()
    private val json = Json { ignoreUnknownKeys = true }

    private fun context(
        accepted: Boolean = false,
        failed: Int = 0,
        expected: String = "56",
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
        pista_local = "Cuenta los grupos de uno en uno.",
        pregunta_o_duda_del_nino = "",
        respuesta_aceptada = accepted,
        andamiaje = "FREE_DRAW",
        intentos_fallidos = failed,
    )

    @Test
    fun system_instruction_requests_the_strict_socratic_schema() {
        val instruction = builder.buildSystemInstruction(context())

        assertTrue(instruction.contains("\"emocion_avatar\""))
        assertTrue(instruction.contains("\"texto_voz\""))
        assertTrue(instruction.contains("\"accion_ui\""))
        assertTrue(instruction.contains("\"nivel_pista\""))
        assertTrue(instruction.contains("celebrando"))
        assertTrue(instruction.contains("habilitar_siguiente"))
        assertTrue(instruction.contains("descomponer_numero"))
        listOf(
            "REGLA 1",
            "REGLA 2",
            "REGLA 3",
            "REGLA 4",
            "REGLA 5",
            "REGLA 6",
            "REGLA CERO SPOILERS",
        ).forEach { rule -> assertTrue(instruction.contains(rule), "falta $rule") }
        assertTrue(instruction.contains("30 palabras"))
    }

    @Test
    fun system_instruction_keeps_spoiler_rule_and_omits_the_solution() {
        val instruction = builder.buildSystemInstruction(context(expected = "56"))

        assertFalse(instruction.contains("resultado_correcto_interno"))
        assertFalse(instruction.contains("56"))
        assertTrue(instruction.contains("NUNCA digas"))
        assertTrue(instruction.contains("dedos"))
        assertTrue(instruction.contains("cuaderno"))
        assertTrue(instruction.contains("\"intentos_fallidos\":0"))
    }

    @Test
    fun serialized_response_has_exactly_the_four_required_fields() {
        val payload = TutorResponseSocratic(
            emocionAvatar = TutorAvatarEmotion.CELEBRANDO,
            textoVoz = "Excelente, lo lograste.",
            accionUi = TutorUiAction.HABILITAR_SIGUIENTE,
            nivelPista = 0,
        )

        val element = json.parseToJsonElement(json.encodeToString(payload)).jsonObject

        assertEquals(
            setOf("emocion_avatar", "texto_voz", "accion_ui", "nivel_pista"),
            element.keys,
        )
        assertEquals("celebrando", element.getValue("emocion_avatar").toString().trim('"'))
        assertEquals("habilitar_siguiente", element.getValue("accion_ui").toString().trim('"'))
        assertFalse(element.containsKey("resultado_correcto_interno"))
    }

    @Test
    fun voice_text_drops_markdown_and_emoji_and_keeps_two_sentences() {
        val raw = "**Muy bien!** \u2B50 Vamos *juntos* con calma. \uD83C\uDF89 Tercera frase extra."

        val clean = TutorVoiceRules.sanitize(raw)

        assertFalse(clean.contains("*"))
        assertFalse(TutorVoiceRules.containsEmoji(clean))
        assertEquals(2, TutorVoiceRules.sentenceCount(clean))
        assertTrue(TutorVoiceRules.wordCount(clean) <= TutorVoiceRules.MAX_WORDS)
        assertTrue(TutorVoiceRules.isCompliant(clean))
    }

    @Test
    fun voice_text_is_truncated_to_thirty_words() {
        val raw = (1..40).joinToString(" ") { "palabra$it" }

        val clean = TutorVoiceRules.sanitize(raw)

        assertTrue(TutorVoiceRules.wordCount(clean) <= TutorVoiceRules.MAX_WORDS)
        assertTrue(clean.endsWith("."))
    }

    @Test
    fun parser_accepts_json_wrapped_in_markdown_fence() {
        val raw = "```json\n" +
            """{"emocion_avatar":"pensando","texto_voz":"Cuenta las manzanas una por una.","accion_ui":"resaltar_objetos","nivel_pista":2}""" +
            "\n```"

        val parsed = builder.parseSocratic(raw)

        assertNotNull(parsed)
        assertEquals(TutorAvatarEmotion.PENSANDO, parsed.emocionAvatar)
        assertEquals(TutorUiAction.RESALTAR_OBJETOS, parsed.accionUi)
        assertEquals(2, parsed.nivelPista)
        assertEquals("Cuenta las manzanas una por una.", parsed.textoVoz)
    }

    @Test
    fun parser_returns_null_for_plain_text() {
        assertNull(builder.parseSocratic("Cuenta despacio, tu puedes."))
    }

    @Test
    fun correct_answer_forces_celebration_and_next_action() {
        val raw = """{"emocion_avatar":"animando","texto_voz":"Vamos paso a paso.","accion_ui":"resaltar_objetos","nivel_pista":2}"""

        val guarded = builder.parseSocraticFor(raw, context(accepted = true))

        assertEquals(TutorAvatarEmotion.CELEBRANDO, guarded.emocionAvatar)
        assertEquals(TutorUiAction.HABILITAR_SIGUIENTE, guarded.accionUi)
        assertEquals(0, guarded.nivelPista)
        assertEquals("Vamos paso a paso.", guarded.textoVoz)
    }

    @Test
    fun hint_level_derives_from_failed_attempts() {
        val raw = """{"emocion_avatar":"pensando","texto_voz":"Mira los grupos otra vez.","accion_ui":"resaltar_objetos","nivel_pista":1}"""

        val first = builder.parseSocraticFor(raw, context(failed = 0))
        val third = builder.parseSocraticFor(raw, context(failed = 2))
        val overflow = builder.parseSocraticFor(raw, context(failed = 9))

        assertEquals(1, first.nivelPista)
        assertEquals(3, third.nivelPista)
        assertEquals(3, overflow.nivelPista)
        first.let { assertFalse(it.emocionAvatar == TutorAvatarEmotion.CELEBRANDO) }
    }

    @Test
    fun pending_answer_rejects_celebration_and_solution() {
        val raw = """{"emocion_avatar":"celebrando","texto_voz":"La respuesta es 56, muy bien.","accion_ui":"habilitar_siguiente","nivel_pista":0}"""
        val ctx = context(accepted = false, expected = "56")

        val guarded = builder.parseSocraticFor(raw, ctx)

        assertEquals(TutorAvatarEmotion.ANIMANDO, guarded.emocionAvatar)
        assertEquals(TutorUiAction.RESALTAR_OBJETOS, guarded.accionUi)
        assertFalse(TutorReplyGuard.containsSolution(guarded.textoVoz, "56"))
        assertTrue(guarded.textoVoz.contains("Cuenta los grupos"))
    }

    @Test
    fun fallback_is_valid_schema_when_provider_returns_garbage() {
        val fallback = builder.parseSocraticFor("no es json", context(failed = 1))

        assertFalse(fallback.textoVoz.isBlank())
        assertTrue(TutorVoiceRules.isCompliant(fallback.textoVoz))
        assertEquals(2, fallback.nivelPista)
        assertEquals(TutorUiAction.RESALTAR_OBJETOS, fallback.accionUi)
    }

    @Test
    fun parse_reply_maps_socratic_payload_to_internal_reply() {
        val raw = """{"emocion_avatar":"celebrando","texto_voz":"Excelente trabajo.","accion_ui":"habilitar_siguiente","nivel_pista":0}"""

        val reply = builder.parseReply(raw)

        assertEquals(HaruEmotion.EUFORIA, reply.emotion)
        assertEquals("Excelente trabajo.", reply.text)
        assertNotNull(reply.socratic)
        assertEquals(TutorUiAction.HABILITAR_SIGUIENTE, reply.socratic?.accionUi)
    }

    @Test
    fun legacy_tag_reply_still_parses() {
        val reply = builder.parseReply("[EMOCION:empatia_suave] Casi, lo probamos otra vez.")

        assertEquals(HaruEmotion.EMPATIA_SUAVE, reply.emotion)
        assertEquals("Casi, lo probamos otra vez.", reply.text)
        assertNull(reply.socratic)
    }

    @Test
    fun unusable_json_never_reaches_voice_or_ui() {
        val reply = builder.parseReply(
            """{"emocion_avatar":"pensando","accion_ui":"ninguna","nivel_pista":1}""",
        )

        assertEquals(HaruEmotion.EXPLICANDO, reply.emotion)
        assertTrue(reply.text.isEmpty())
        assertNull(reply.socratic)
    }
}
