package com.haru.math.server

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.headersOf
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TutorPersonalityMemoryTest {

    private class FakeSecrets : BffSecrets {
        override fun geminiApiKey(): String = "test-gemini-key"
        override fun geminiModel(): String = "gemini-flash-lite-latest"
        override fun elevenLabsApiKey(): String? = null
        override fun elevenLabsVoiceId(): String? = null
        override fun elevenLabsModelId(): String = "eleven_flash_v2_5"
    }

    private val jsonHeaders =
        headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun geminiEnvelope(text: String): String =
        """{"candidates":[{"content":{"parts":[{"text":${Json.encodeToString(text)}}]}}]}"""

    private fun systemPromptFrom(geminiBody: String): String =
        Json.parseToJsonElement(geminiBody).jsonObject
            .getValue("systemInstruction").jsonObject
            .getValue("parts").jsonArray
            .first().jsonObject
            .getValue("text").jsonPrimitive.content

    private suspend fun ApplicationTestBuilder.postTutorWithPrompt(
        body: String,
        store: UserProgressStore,
        token: String? = null,
        onPrompt: (String) -> Unit,
    ): HttpResponse {
        val engine = MockEngine { request ->
            val geminiBody = request.body.toByteArray().decodeToString()
            onPrompt(systemPromptFrom(geminiBody))
            respond(
                content = geminiEnvelope(
                    """{"emocion_avatar":"animando","texto_voz":"Buen intento, vamos paso a paso.","accion_ui":"resaltar_objetos","nivel_pista":1}""",
                ),
                status = HttpStatusCode.OK,
                headers = jsonHeaders,
            )
        }
        application {
            configurePlugins()
            configureRouting(
                httpClient = createBffHttpClient(engine),
                secrets = FakeSecrets(),
                userProgressStore = store,
            )
        }
        return client.post("/tutor") {
            contentType(ContentType.Application.Json)
            if (token != null) header("X-Haru-Session", token)
            setBody(body)
        }
    }

    @Test
    fun `prompt enforces patient friendly short tts answers`() = testApplication {
        var prompt = ""
        val response = postTutorWithPrompt(
            body = """{"nivel":2,"operacion":"ADD","intento":1,"intentos_fallidos":1,"pregunta":"no entiendo"}""",
            store = InMemoryUserProgressStore(),
        ) { prompt = it }

        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(prompt.contains("calida"))
        assertTrue(prompt.contains("paciente"))
        assertTrue(prompt.contains("alentadora"))
        assertTrue(prompt.contains("prohibido reganar"))
        assertTrue(prompt.contains("Buen intento, vamos paso a paso"))
        assertTrue(prompt.contains("pistas pequenas"))
        assertTrue(prompt.contains("voz alta por TTS"))
        assertTrue(prompt.contains("maximo de 3 frases"))
        assertFalse(prompt.contains("haru_v1."))
    }

    @Test
    fun `tutor with session loads memory and updates a short note`() = testApplication {
        val store = InMemoryUserProgressStore()
        val auth = store.register("memory_user", "1234")
        val semilla = "Dificultad reciente: conteo en nivel 1; conviene dar pistas pequenas."
        assertTrue(store.updateLearningNotes(auth.token, semilla))

        var prompt = ""
        val response = postTutorWithPrompt(
            body = """{"nivel":4,"operacion":"COUNT","intento":1,"intentos_fallidos":0,"respuesta_aceptada":true}""",
            store = store,
            token = auth.token,
        ) { prompt = it }

        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(prompt.contains("Memoria pedagogica breve y no identificable"))
        assertTrue(prompt.contains("Dificultad reciente: conteo en nivel 1"))
        val notaActualizada = store.getLearningNotes(auth.token).orEmpty()
        assertTrue(notaActualizada.contains("Logro reciente: conteo en nivel 4"))
        assertTrue(notaActualizada.length <= 400)
        assertFalse(notaActualizada.contains("memory_user"))
    }

    @Test
    fun `tutor without session works and does not invent memory`() = testApplication {
        var prompt = ""
        val response = postTutorWithPrompt(
            body = """{"nivel":1,"operacion":"SUB","intento":1,"intentos_fallidos":1}""",
            store = InMemoryUserProgressStore(),
        ) { prompt = it }

        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(prompt.contains("Memoria pedagogica: sin datos"))
        assertFalse(prompt.contains("Memoria pedagogica breve"))
        val body = response.bodyAsText()
        assertTrue(body.contains("texto_voz"))
        assertFalse(body.contains("test-gemini-key"))
    }
}
