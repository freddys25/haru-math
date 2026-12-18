package com.haru.math.server

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.header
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
import kotlinx.serialization.json.jsonArray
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

    // ============================================
    // Pedagogical Scaffold Tests (Levels 0, 1, 2)
    // ============================================

    @Test
    fun `pedagogical scaffold level 0 is conductismo refuerzo when no failed attempts`() = testApplication {
        var systemPrompt = ""
        val engine = MockEngine { request ->
            val body = request.body.toByteArray().decodeToString()
            systemPrompt = systemPromptFrom(body)
            respond(
                content = geminiEnvelope("""{"emocion_avatar":"animando","texto_voz":"Vamos a contar juntos.","accion_ui":"ninguna","nivel_pista":1}"""),
                status = HttpStatusCode.OK,
                headers = jsonHeaders,
            )
        }
        val mockClient = createBffHttpClient(engine)
        application {
            configurePlugins()
            configureRouting(httpClient = mockClient, secrets = FakeSecrets())
        }
        val res = client.post("/tutor") {
            contentType(ContentType.Application.Json)
            setBody("""{"nivel": 1, "operacion": "COUNT", "intento": 1, "intentos_fallidos": 0}""")
        }

        assertEquals(HttpStatusCode.OK, res.status)
        assertTrue(systemPrompt.contains("NIVEL 0 - CONDUCTISMO (refuerzo positivo directo)"))
        assertTrue(systemPrompt.contains("Andamiaje pedagogico"))
        assertFalse(systemPrompt.contains("NIVEL 1"))
        assertFalse(systemPrompt.contains("NIVEL 2"))
    }

    @Test
    fun `pedagogical scaffold level 1 is conductismo pista when one failed attempt`() = testApplication {
        var systemPrompt = ""
        val engine = MockEngine { request ->
            val body = request.body.toByteArray().decodeToString()
            systemPrompt = systemPromptFrom(body)
            respond(
                content = geminiEnvelope("""{"emocion_avatar":"animando","texto_voz":"Mira los grupos.","accion_ui":"resaltar_objetos","nivel_pista":1}"""),
                status = HttpStatusCode.OK,
                headers = jsonHeaders,
            )
        }
        val mockClient = createBffHttpClient(engine)
        application {
            configurePlugins()
            configureRouting(httpClient = mockClient, secrets = FakeSecrets())
        }
        val res = client.post("/tutor") {
            contentType(ContentType.Application.Json)
            setBody("""{"nivel": 2, "operacion": "ADD", "intento": 1, "intentos_fallidos": 1}""")
        }

        assertEquals(HttpStatusCode.OK, res.status)
        assertTrue(systemPrompt.contains("NIVEL 1 - CONDUCTISMO (refuerzo con pista explícita)"))
        assertTrue(systemPrompt.contains("pista clara paso a paso"))
        assertFalse(systemPrompt.contains("NIVEL 0"))
        assertFalse(systemPrompt.contains("NIVEL 2"))
    }

    @Test
    fun `pedagogical scaffold level 2 is cognitivismo when two failed attempts`() = testApplication {
        var systemPrompt = ""
        val engine = MockEngine { request ->
            val body = request.body.toByteArray().decodeToString()
            systemPrompt = systemPromptFrom(body)
            respond(
                content = geminiEnvelope("""{"emocion_avatar":"explicando","texto_voz":"Primero vemos..., luego contamos...","accion_ui":"descomponer_numero","nivel_pista":2}"""),
                status = HttpStatusCode.OK,
                headers = jsonHeaders,
            )
        }
        val mockClient = createBffHttpClient(engine)
        application {
            configurePlugins()
            configureRouting(httpClient = mockClient, secrets = FakeSecrets())
        }
        val res = client.post("/tutor") {
            contentType(ContentType.Application.Json)
            setBody("""{"nivel": 3, "operacion": "SUB", "intento": 2, "intentos_fallidos": 2}""")
        }

        assertEquals(HttpStatusCode.OK, res.status)
        assertTrue(systemPrompt.contains("NIVEL 2 - COGNITIVISMO (descomposicion y explicacion)"))
        assertFalse(systemPrompt.contains("NIVEL 0"))
        assertFalse(systemPrompt.contains("NIVEL 1"))
        assertFalse(systemPrompt.contains("NIVEL 3"))
    }

    @Test
    fun `pedagogical scaffold level 3 is constructivismo when three or more failed attempts`() = testApplication {
        var systemPrompt = ""
        val engine = MockEngine { request ->
            val body = request.body.toByteArray().decodeToString()
            systemPrompt = systemPromptFrom(body)
            respond(
                content = geminiEnvelope("""{"emocion_avatar":"animando","texto_voz":"¿Qué pasa si...?","accion_ui":"descomponer_numero","nivel_pista":3}"""),
                status = HttpStatusCode.OK,
                headers = jsonHeaders,
            )
        }
        val mockClient = createBffHttpClient(engine)
        application {
            configurePlugins()
            configureRouting(httpClient = mockClient, secrets = FakeSecrets())
        }
        val res = client.post("/tutor") {
            contentType(ContentType.Application.Json)
            setBody("""{"nivel": 4, "operacion": "MUL", "intento": 3, "intentos_fallidos": 3}""")
        }

        assertEquals(HttpStatusCode.OK, res.status)
        assertTrue(systemPrompt.contains("NIVEL 3 - CONSTRUCTIVISMO (auto-descubrimiento guiado)"))
        assertFalse(systemPrompt.contains("NIVEL 0"))
        assertFalse(systemPrompt.contains("NIVEL 1"))
        assertFalse(systemPrompt.contains("NIVEL 2"))
    }

    private fun systemPromptFrom(geminiBody: String): String {
        return Json.parseToJsonElement(geminiBody).jsonObject
            .getValue("systemInstruction").jsonObject
            .getValue("parts").jsonArray
            .first().jsonObject
            .getValue("text").jsonPrimitive.content
    }

    // ============================================
    // Learning Notes Preservation Tests
    // ============================================

    @Test
    fun `learning notes from tutor response are preserved with semicolon delimiters`() = testApplication {
        val store = InMemoryUserProgressStore()
        val auth = store.register("notes_user", "1234")
        val existingNote = "Dificultad reciente: sumas en nivel 1; conviene dar pistas pequenas."
        assertTrue(store.updateLearningNotes(auth.token, existingNote))

        var systemPrompt = ""
        val engine = MockEngine { request ->
            val body = request.body.toByteArray().decodeToString()
            systemPrompt = systemPromptFrom(body)
            respond(
                content = geminiEnvelope("""{"emocion_avatar":"animando","texto_voz":"Buen intento, vamos paso a paso.","accion_ui":"resaltar_objetos","nivel_pista":1}"""),
                status = HttpStatusCode.OK,
                headers = jsonHeaders,
            )
        }
        val mockClient = createBffHttpClient(engine)
        application {
            configurePlugins()
            configureRouting(httpClient = mockClient, secrets = FakeSecrets(), userProgressStore = store)
        }
        val res = client.post("/tutor") {
            contentType(ContentType.Application.Json)
            header("X-Haru-Session", auth.token)
            setBody("""{"nivel": 2, "operacion": "ADD", "intento": 1, "intentos_fallidos": 1, "respuesta_aceptada": true,"enunciado":"2+3=?", "objetivo_pedagogico":"sumas","respuesta_del_nino":"5"}""")
        }

        assertEquals(HttpStatusCode.OK, res.status)
        val updatedNotes = store.getLearningNotes(auth.token).orEmpty()
        assertTrue(updatedNotes.contains("; "), "Learning notes should use semicolon delimiter")
        assertTrue(updatedNotes.contains("Dificultad reciente"), "Original note should be preserved")
        assertTrue(updatedNotes.contains("Logro reciente: sumas en nivel 2"), "New note should be added")
        assertFalse(updatedNotes.contains(","), "Commas should be normalized to semicolons")
    }

    @Test
    fun `learning notes are preserved when multiple interactions occur`() = testApplication {
        val store = InMemoryUserProgressStore()
        val auth = store.register("multi_notes", "5678")

        // Simulate multiple tutor interactions by pre-seeding notes
        val note1 = "Dificultad reciente: sumas en nivel 1; conviene dar pistas pequinas."
        val note2 = "Dificultad reciente: restas en nivel 3; conviene practicar mas."
        val note3 = "Logro reciente: conteo en nivel 1."
        store.updateLearningNotes(auth.token, note1)
        store.updateLearningNotes(auth.token, note2)
        store.updateLearningNotes(auth.token, note3)

        var capturedNotes: String? = null
        val engine = MockEngine { request ->
            val body = request.body.toByteArray().decodeToString()
            respond(
                content = geminiEnvelope("""{"emocion_avatar":"animando","texto_voz":"Vamos paso a paso.","accion_ui":"resaltar_objetos","nivel_pista":1}"""),
                status = HttpStatusCode.OK,
                headers = jsonHeaders,
            )
        }
        val mockClient = createBffHttpClient(engine)
        application {
            configurePlugins()
            configureRouting(httpClient = mockClient, secrets = FakeSecrets(), userProgressStore = store)
        }
        val res = client.post("/tutor") {
            contentType(ContentType.Application.Json)
            header("X-Haru-Session", auth.token)
            setBody("""{"nivel": 5, "operacion": "MUL", "intento": 2, "intentos_fallidos": 2,"enunciado":"3x4=?", "objetivo_pedagogico":"multiplicaciones","respuesta_del_nino":"12"}""")
        }

        assertEquals(HttpStatusCode.OK, res.status)
        val finalNotes = store.getLearningNotes(auth.token).orEmpty()
        // Verify semicolon delimiters are preserved
        assertTrue(finalNotes.contains("; "), "Notes should be semicolon-delimited")
        // Verify notes are trimmed to last 4 entries
        val parts = finalNotes.split("; ").filter { it.isNotBlank() }
        assertTrue(parts.size <= 4, "Should keep at most 4 notes, got ${parts.size}")
    }

    @Test
    fun `sanitizeLearningNotes normalizes commas to semicolons and removes line breaks`() = testApplication {
        val rawNoteWithCommas = "Dificultad: suma, resta. Nueva: multiplicacion."
        val result = sanitizeLearningNotes(rawNoteWithCommas)

        assertTrue(result.contains("; "), "Commas should be normalized to semicolon-space")
        assertFalse(result.contains("\n"), "Line breaks should be removed")
        assertFalse(result.contains(","), "Original commas should be removed")
        assertTrue(result.contains("Dificultad"), "Content should be preserved")
        assertTrue(result.contains("multiplicacion"), "Content should be preserved")
    }

    @Test
    fun `learnig notes are not leaked in tutor response body`() = testApplication {
        val res = postTutor(
            body = """{"nivel": 3, "operacion": "SUB", "intento": 1, "intentos_fallidos": 0}""",
            geminiText = """{"emocion_avatar":"animando","texto_voz":"Casi lo tienes.","accion_ui":"resaltar_objetos","nivel_pista":2}""",
        )

        val body = res.bodyAsText()
        assertFalse(body.contains("Dificultad reciente"), "Learning notes should not leak in response")
        assertFalse(body.contains("Logro reciente"), "Learning notes should not leak in response")
        assertFalse(body.contains("conjunto"), "Any learning notes content should not be in response")
    }
}
