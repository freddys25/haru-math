package com.haru.math.server

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.headersOf
import io.ktor.server.testing.testApplication
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Certificacion del esquema JSON socratico del BFF `/tutor`: campos exactos,
 * enums validos, brevedad de voz y cero filtraciones de claves o soluciones.
 */
class TutorJsonSchemaTest {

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

    private suspend fun io.ktor.server.testing.ApplicationTestBuilder.postTutor(
        body: String,
        geminiText: String,
        onGeminiRequest: (String) -> Unit = {},
    ): io.ktor.client.statement.HttpResponse {
        var requestBody = ""
        val engine = MockEngine { request ->
            requestBody = request.body.toByteArray().decodeToString()
            onGeminiRequest(requestBody)
            respond(
                content = geminiEnvelope(geminiText),
                status = HttpStatusCode.OK,
                headers = jsonHeaders,
            )
        }
        val mockClient = createBffHttpClient(engine)
        application {
            configurePlugins()
            configureRouting(httpClient = mockClient, secrets = FakeSecrets())
        }
        return client.post("/tutor") {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
    }

    @Test
    fun `tutor returns exactly the four socratic fields`() = testApplication {
        val res = postTutor(
            body = """{"nivel": 4, "operacion": "MUL", "intento": 1, "intentos_fallidos": 0}""",
            geminiText = """{"emocion_avatar":"pensando","texto_voz":"Cuenta los grupos uno por uno.","accion_ui":"resaltar_objetos","nivel_pista":1}""",
        )

        assertEquals(HttpStatusCode.OK, res.status)
        val body = res.bodyAsText()
        val element = Json.parseToJsonElement(body).jsonObject
        assertEquals(
            setOf("emocion_avatar", "texto_voz", "accion_ui", "nivel_pista"),
            element.keys,
        )
        assertTrue(element.getValue("emocion_avatar").jsonPrimitive.content in SocraticText.AVATAR_EMOTIONS)
        assertTrue(element.getValue("accion_ui").jsonPrimitive.content in SocraticText.UI_ACTIONS)
        assertEquals(1, element.getValue("nivel_pista").jsonPrimitive.content.toInt())
        val voz = element.getValue("texto_voz").jsonPrimitive.content
        assertTrue(SocraticText.isCompliant(voz))
        assertFalse(body.contains("test-gemini-key"))
        assertFalse(body.contains("resultado_correcto_interno"))
    }

    @Test
    fun `tutor sanitizes markdown emoji and long text`() = testApplication {
        val longText = "**Muy bien!** \u2B50 " + (1..40).joinToString(" ") { "palabra$it" }
        val res = postTutor(
            body = """{"nivel": 2, "operacion": "ADD", "intento": 2, "intentos_fallidos": 1}""",
            geminiText = """{"emocion_avatar":"animando","texto_voz":${Json.encodeToString(longText)},"accion_ui":"resaltar_objetos","nivel_pista":2}""",
        )

        assertEquals(HttpStatusCode.OK, res.status)
        val voz = Json.parseToJsonElement(res.bodyAsText())
            .jsonObject.getValue("texto_voz").jsonPrimitive.content
        assertFalse(voz.contains("*"))
        assertFalse(SocraticText.containsEmoji(voz))
        assertTrue(SocraticText.wordCount(voz) <= SocraticText.MAX_VOICE_WORDS)
        assertTrue(SocraticText.sentenceCount(voz) <= SocraticText.MAX_VOICE_SENTENCES)
    }

    @Test
    fun `tutor overrides hint level and pending celebration`() = testApplication {
        val res = postTutor(
            body = """{"nivel": 3, "operacion": "SUB", "intento": 3, "intentos_fallidos": 2}""",
            geminiText = """{"emocion_avatar":"celebrando","texto_voz":"Casi lo tienes.","accion_ui":"habilitar_siguiente","nivel_pista":0}""",
        )

        val element = Json.parseToJsonElement(res.bodyAsText()).jsonObject
        assertEquals("animando", element.getValue("emocion_avatar").jsonPrimitive.content)
        assertEquals("descomponer_numero", element.getValue("accion_ui").jsonPrimitive.content)
        assertEquals(3, element.getValue("nivel_pista").jsonPrimitive.content.toInt())
    }

    @Test
    fun `tutor celebrates only when the answer was accepted`() = testApplication {
        val res = postTutor(
            body = """{"nivel": 1, "operacion": "COUNT", "intento": 1, "respuesta_aceptada": true}""",
            geminiText = """{"emocion_avatar":"pensando","texto_voz":"Vamos paso a paso.","accion_ui":"ninguna","nivel_pista":1}""",
        )

        val element = Json.parseToJsonElement(res.bodyAsText()).jsonObject
        assertEquals("celebrando", element.getValue("emocion_avatar").jsonPrimitive.content)
        assertEquals("habilitar_siguiente", element.getValue("accion_ui").jsonPrimitive.content)
        assertEquals(0, element.getValue("nivel_pista").jsonPrimitive.content.toInt())
        // El texto seguro del modelo se conserva al celebrar; no se pierde la personalidad.
        assertEquals("Vamos paso a paso.", element.getValue("texto_voz").jsonPrimitive.content)
    }

    @Test
    fun `tutor falls back to a valid schema when the model returns plain text`() = testApplication {
        val res = postTutor(
            body = """{"nivel": 5, "operacion": "DIV", "intento": 1}""",
            geminiText = "Cuenta despacio y lo logras.",
        )

        assertEquals(HttpStatusCode.OK, res.status)
        val element = Json.parseToJsonElement(res.bodyAsText()).jsonObject
        assertEquals(
            setOf("emocion_avatar", "texto_voz", "accion_ui", "nivel_pista"),
            element.keys,
        )
        assertTrue(SocraticText.isCompliant(element.getValue("texto_voz").jsonPrimitive.content))
    }

    @Test
    fun `tutor requests json mode from gemini without leaking the key`() = testApplication {
        var geminiBody = ""
        val res = postTutor(
            body = """{"nivel": 1, "operacion": "COUNT", "intento": 1, "pregunta": "cuantas hay"}""",
            geminiText = """{"emocion_avatar":"pensando","texto_voz":"Cuenta conmigo.","accion_ui":"ninguna","nivel_pista":1}""",
            onGeminiRequest = { geminiBody = it },
        )

        assertEquals(HttpStatusCode.OK, res.status)
        assertTrue(geminiBody.contains("\"responseMimeType\":\"application/json\""))
        assertFalse(geminiBody.contains("test-gemini-key"))
        assertFalse(res.bodyAsText().contains("test-gemini-key"))
    }
}
