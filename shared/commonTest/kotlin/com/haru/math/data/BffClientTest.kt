package com.haru.math.data

import com.haru.math.data.tutor.BffTutorClient
import com.haru.math.data.voice.BffTtsClient
import com.haru.math.domain.ports.IOResult
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.TutorAvatarEmotion
import com.haru.math.domain.tutor.TutorContext
import com.haru.math.domain.tutor.TutorReplyGuard
import com.haru.math.domain.tutor.TutorUiAction
import com.haru.math.domain.tutor.TutorVoiceRules
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Contratos del cliente BFF en comun (Android + Wasm) con MockEngine.
 *
 * Cubre los invariantes criticos: el cuerpo de /tutor no transporta la solucion
 * ni datos del menor, la respuesta remota se filtra con TutorReplyGuard y los
 * fallos HTTP o de red degradan sin excepciones no controladas.
 */
class BffClientTest {

    private val jsonHeaders =
        headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun context(expected: String = "56"): TutorContext = TutorContext(
        unidad = 5,
        titulo_unidad = "Fracciones",
        nivel = "5.6",
        titulo_nivel = "Sumar fracciones",
        operacion = "ADD",
        enunciado = "Cuanto es 23 + 33?",
        resultado_correcto_interno = expected,
        respuesta_del_nino = "50",
        diagnostico_error = "GENERAL_MISMATCH",
        pista_local = "Cuenta primero las decenas y luego las unidades.",
        pregunta_o_duda_del_nino = "No me sale",
        respuesta_aceptada = false,
        andamiaje = "GUIADO",
    )

    private fun clientFor(engine: MockEngine): HttpClient = createBffHttpClient(engine)

    @Test
    fun tutor_request_uses_exact_schema_and_omits_solution_and_child_data() = runTest {
        var capturedBody = ""
        val engine = MockEngine { request ->
            assertEquals("/tutor", request.url.encodedPath)
            capturedBody = request.body.toByteArray().decodeToString()
            respond(
                content = """{"emotion":"animo_curioso","text":"Vamos paso a paso."}""",
                status = HttpStatusCode.OK,
                headers = jsonHeaders,
            )
        }

        val reply = BffTutorClient("http://bff.test", clientFor(engine)).ask(context())

        val payload = Json.parseToJsonElement(capturedBody).jsonObject
        assertEquals(
            setOf(
                "nivel",
                "operacion",
                "intento",
                "diagnostico",
                "pregunta",
                "intentos_fallidos",
                "respuesta_aceptada",
                "enunciado",
                "objetivo_pedagogico",
                "respuesta_del_nino",
            ),
            payload.keys,
        )
        assertEquals(46, payload["nivel"]!!.jsonPrimitive.int)
        assertEquals("ADD", payload["operacion"]!!.jsonPrimitive.content)
        assertEquals(1, payload["intento"]!!.jsonPrimitive.int)
        assertEquals(0, payload["intentos_fallidos"]!!.jsonPrimitive.int)
        assertFalse(payload["respuesta_aceptada"]!!.jsonPrimitive.content.toBoolean())
        assertFalse(capturedBody.contains("resultado_correcto_interno"))
        assertFalse(capturedBody.contains("nombre"))
        assertFalse(capturedBody.contains("edad"))
        assertFalse(capturedBody.contains("56"))
        assertEquals(HaruEmotion.ANIMO_CURIOSO, reply.emotion)
        assertEquals("Vamos paso a paso.", reply.text)
    }

    @Test
    fun tutor_socratic_reply_maps_schema_and_derives_hint_level() = runTest {
        val socratic = """
            {"emocion_avatar":"animando","texto_voz":"Cuenta los grupos otra vez.",
             "accion_ui":"resaltar_objetos","nivel_pista":1}
        """.trimIndent()
        val engine = MockEngine {
            respond(content = socratic, status = HttpStatusCode.OK, headers = jsonHeaders)
        }
        val ctx = context().copy(intentos_fallidos = 1)

        val reply = BffTutorClient("http://bff.test", clientFor(engine)).ask(ctx)

        assertEquals(HaruEmotion.EMPATIA_SUAVE, reply.emotion)
        assertEquals("Cuenta los grupos otra vez.", reply.text)
        assertEquals(TutorAvatarEmotion.ANIMANDO, reply.socratic?.emocionAvatar)
        assertEquals(TutorUiAction.RESALTAR_OBJETOS, reply.socratic?.accionUi)
        assertEquals(2, reply.socratic?.nivelPista)
    }

    @Test
    fun tutor_socratic_reply_with_solution_is_replaced() = runTest {
        val socratic = """
            {"emocion_avatar":"celebrando","texto_voz":"La respuesta es 56.",
             "accion_ui":"habilitar_siguiente","nivel_pista":0}
        """.trimIndent()
        val engine = MockEngine {
            respond(content = socratic, status = HttpStatusCode.OK, headers = jsonHeaders)
        }
        val ctx = context(expected = "56")

        val reply = BffTutorClient("http://bff.test", clientFor(engine)).ask(ctx)

        assertFalse(TutorReplyGuard.containsSolution(reply.text, "56"))
        assertEquals(HaruEmotion.EMPATIA_SUAVE, reply.emotion)
        assertEquals(ctx.pista_local, reply.text)
        assertFalse(reply.socratic?.emocionAvatar == TutorAvatarEmotion.CELEBRANDO)
    }

    @Test
    fun tutor_reply_with_leaked_solution_is_replaced_by_safe_hint() = runTest {
        val leaked = """{"emotion":"explicando","text":"La respuesta es 56, suma despacio."}"""
        val engine = MockEngine {
            respond(content = leaked, status = HttpStatusCode.OK, headers = jsonHeaders)
        }
        val ctx = context(expected = "56")

        val reply = BffTutorClient("http://bff.test", clientFor(engine)).ask(ctx)

        assertEquals(HaruEmotion.EMPATIA_SUAVE, reply.emotion)
        assertEquals(ctx.pista_local, reply.text)
        assertFalse(TutorReplyGuard.containsSolution(reply.text, ctx.resultado_correcto_interno))
    }

    @Test
    fun tutor_legacy_reply_is_sanitized_before_voice() = runTest {
        val legacy =
            """{"emotion":"animo_curioso","text":"**Muy bien** \u2B50 cuenta otra vez, tu puedes. Tercera frase de relleno."}"""
        val engine = MockEngine {
            respond(content = legacy, status = HttpStatusCode.OK, headers = jsonHeaders)
        }

        val reply = BffTutorClient("http://bff.test", clientFor(engine)).ask(context())

        assertFalse(reply.text.contains("*"))
        assertFalse(TutorVoiceRules.containsEmoji(reply.text))
        assertTrue(TutorVoiceRules.wordCount(reply.text) <= TutorVoiceRules.MAX_WORDS)
        assertTrue(TutorVoiceRules.sentenceCount(reply.text) <= TutorVoiceRules.MAX_SENTENCES)
    }

    @Test
    fun tutor_http_503_degrades_without_exception() = runTest {
        val engine = MockEngine {
            respond(
                content = """{"error":"servicio no disponible"}""",
                status = HttpStatusCode.ServiceUnavailable,
                headers = jsonHeaders,
            )
        }
        val client = BffTutorClient("http://bff.test", clientFor(engine))
        val ctx = context()

        val result = client.askResult(ctx)
        val reply = client.ask(ctx)

        assertTrue(result is IOResult.Error)
        assertEquals(HaruEmotion.EMPATIA_SUAVE, reply.emotion)
        assertEquals(ctx.pista_local, reply.text)
        assertFalse(TutorReplyGuard.containsSolution(reply.text, ctx.resultado_correcto_interno))
    }

    @Test
    fun tutor_http_502_degrades_without_exception() = runTest {
        val engine = MockEngine {
            respond(
                content = """{"error":"tutor remoto no disponible"}""",
                status = HttpStatusCode.BadGateway,
                headers = jsonHeaders,
            )
        }
        val client = BffTutorClient("http://bff.test", clientFor(engine))
        val ctx = context()

        val result = client.askResult(ctx)
        val reply = client.ask(ctx)

        assertTrue(result is IOResult.Error)
        assertTrue((result as IOResult.Error).message.contains("502"))
        assertEquals(HaruEmotion.EMPATIA_SUAVE, reply.emotion)
        assertEquals(ctx.pista_local, reply.text)
    }

    @Test
    fun tutor_network_failure_degrades_without_exception() = runTest {
        val engine = MockEngine { throw IllegalStateException("sin red simulada") }
        val client = BffTutorClient("http://bff.test", clientFor(engine))
        val ctx = context()

        assertTrue(client.askResult(ctx) is IOResult.Error)
        assertTrue(client.ask(ctx).text.isNotBlank())
    }

    @Test
    fun tts_returns_audio_bytes_on_success() = runTest {
        val audio = byteArrayOf(1, 2, 3, 4, 5)
        var capturedBody = ""
        val engine = MockEngine { request ->
            assertEquals("/tts", request.url.encodedPath)
            assertEquals("sesion-qa", request.headers["X-Haru-Session"])
            capturedBody = request.body.toByteArray().decodeToString()
            respond(
                content = audio,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Audio.MPEG.toString()),
            )
        }

        val result = BffTtsClient(
            "http://bff.test",
            clientFor(engine),
            sessionTokenProvider = { "sesion-qa" },
        ).synthesize("Hola, soy Haru", HaruEmotion.EUFORIA)

        assertTrue(result is IOResult.Success)
        assertTrue(audio.contentEquals((result as IOResult.Success).data))
        val payload = Json.parseToJsonElement(capturedBody).jsonObject
        assertEquals(setOf("texto", "emocion"), payload.keys)
        assertEquals("Hola, soy Haru", payload["texto"]!!.jsonPrimitive.content)
        assertEquals(HaruEmotion.EUFORIA.tag, payload["emocion"]!!.jsonPrimitive.content)
    }

    @Test
    fun tts_omits_session_header_without_active_session() = runTest {
        val engine = MockEngine { request ->
            assertNull(request.headers["X-Haru-Session"])
            respond(
                content = byteArrayOf(1, 2, 3),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Audio.MPEG.toString()),
            )
        }

        val result = BffTtsClient("http://bff.test", clientFor(engine)).synthesize("Hola")

        assertTrue(result is IOResult.Success)
    }

    @Test
    fun tts_http_failure_returns_controlled_error() = runTest {
        val engine = MockEngine {
            respond(
                content = """{"error":"tts remoto no disponible"}""",
                status = HttpStatusCode.BadGateway,
                headers = jsonHeaders,
            )
        }

        val result = BffTtsClient("http://bff.test", clientFor(engine)).synthesize("Hola")

        assertTrue(result is IOResult.Error)
        assertTrue((result as IOResult.Error).message.contains("502"))
    }

    @Test
    fun health_reports_success_on_200() = runTest {
        val engine = MockEngine { request ->
            assertEquals("/health", request.url.encodedPath)
            respond(content = """{"status":"ok"}""", status = HttpStatusCode.OK, headers = jsonHeaders)
        }

        assertTrue(BffTtsClient("http://bff.test", clientFor(engine)).health() is IOResult.Success)
    }

    @Test
    fun health_reports_error_on_failure() = runTest {
        val engine = MockEngine {
            respond(
                content = """{"error":"servicio no disponible"}""",
                status = HttpStatusCode.ServiceUnavailable,
                headers = jsonHeaders,
            )
        }

        val result = BffTtsClient("http://bff.test", clientFor(engine)).health()

        assertTrue(result is IOResult.Error)
        assertTrue((result as IOResult.Error).message.contains("503"))
    }
}
