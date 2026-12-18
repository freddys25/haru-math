package com.haru.math.server

import io.ktor.client.engine.mock.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TutorTtsRoutingTest {

    private class FakeSecrets(
        private val gemini: String? = "test-gemini-key",
        private val eleven: String? = "test-eleven-key",
    ) : BffSecrets {
        override fun geminiApiKey(): String? = gemini
        override fun geminiModel(): String = "gemini-flash-lite-latest"
        override fun elevenLabsApiKey(): String? = eleven
        override fun elevenLabsVoiceId(): String? = "JBFqnCBsd6RMkjVDRZzb"
        override fun elevenLabsModelId(): String = "eleven_flash_v2_5"
    }

    @Test
    fun `multiple health requests succeed`() = testApplication {
        application {
            configurePlugins()
            configureRouting()
        }
        assertEquals(HttpStatusCode.OK, client.get("/health").status)
        assertEquals(HttpStatusCode.OK, client.get("/health").status)
    }

    @Test
    fun `tutor rejects invalid schema and returns 503 when key is missing`() = testApplication {
        application {
            configurePlugins()
            configureRouting(secrets = FakeSecrets(gemini = null))
        }
        val invalid = client.post("/tutor") {
            contentType(ContentType.Application.Json)
            setBody("""{"nivel": 99, "operacion": "ADD", "intento": 1}""")
        }
        assertEquals(HttpStatusCode.BadRequest, invalid.status)

        val noKey = client.post("/tutor") {
            contentType(ContentType.Application.Json)
            setBody("""{"nivel": 1, "operacion": "COUNT", "intento": 1, "pregunta": "hola"}""")
        }
        assertEquals(HttpStatusCode.ServiceUnavailable, noKey.status)
    }

    @Test
    fun `tutor sends x-goog-api-key header instead of query param and normalizes reply`() = testApplication {
        var seenKeyHeader: String? = null
        var seenUrl = ""
        val mockEngine = MockEngine { request ->
            seenKeyHeader = request.headers["x-goog-api-key"]
            seenUrl = request.url.toString()
            respond(
                content = """{"candidates":[{"content":{"parts":[{"text":"[EMOCION:animo_curioso] Cuenta despacio cada manzana."}]}}]}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val mockClient = createBffHttpClient(mockEngine)
        application {
            configurePlugins()
            configureRouting(httpClient = mockClient, secrets = FakeSecrets())
        }

        val res = client.post("/tutor") {
            contentType(ContentType.Application.Json)
            setBody("""{"nivel": 1, "operacion": "COUNT", "intento": 1, "pregunta": "cuantas hay"}""")
        }
        assertEquals(HttpStatusCode.OK, res.status)
        assertEquals("test-gemini-key", seenKeyHeader)
        assertFalse(seenUrl.contains("key="))
        val body = res.bodyAsText()
        assertTrue(body.contains("emocion_avatar"))
        assertTrue(body.contains("pensando"))
        assertTrue(body.contains("Cuenta despacio cada manzana."))
    }

    @Test
    fun `tts validates text and proxies audio bytes with eleven_flash_v2_5`() = testApplication {
        var seenHeader: String? = null
        val mockEngine = MockEngine { request ->
            seenHeader = request.headers["xi-api-key"]
            respond(
                content = byteArrayOf(1, 2, 3, 4),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "audio/mpeg"),
            )
        }
        val mockClient = createBffHttpClient(mockEngine)
        application {
            configurePlugins()
            configureRouting(httpClient = mockClient, secrets = FakeSecrets())
        }

        val bad = client.post("/tts") {
            contentType(ContentType.Application.Json)
            setBody("""{"texto": "   "}""")
        }
        assertEquals(HttpStatusCode.BadRequest, bad.status)

        val ok = client.post("/tts") {
            contentType(ContentType.Application.Json)
            setBody("""{"texto": "Hola Haru", "emocion": "euforia"}""")
        }
        assertEquals(HttpStatusCode.OK, ok.status)
        assertEquals("test-eleven-key", seenHeader)
        assertEquals(4, ok.bodyAsBytes().size)
    }

    @Test
    fun `tts returns 502 when upstream returns 500`() = testApplication {
        val mockEngine = MockEngine { request ->
            respond(
                content = """{"error": "internal server error", "message": "algo salio mal"}""",
                status = HttpStatusCode.InternalServerError,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val mockClient = createBffHttpClient(mockEngine)
        application {
            configurePlugins()
            configureRouting(httpClient = mockClient, secrets = FakeSecrets())
        }

        val res = client.post("/tts") {
            contentType(ContentType.Application.Json)
            setBody("""{"texto": "Hola Haru"}""")
        }
        assertEquals(HttpStatusCode.BadGateway, res.status)
        val body = res.bodyAsText()
        assertTrue(body.contains("tts remoto no disponible"))
    }

    @Test
    fun `tts returns 502 when upstream throws network exception`() = testApplication {
        val mockEngine = MockEngine { request ->
            throw java.net.SocketTimeoutException("Connection timed out")
        }
        val mockClient = createBffHttpClient(mockEngine)
        application {
            configurePlugins()
            configureRouting(httpClient = mockClient, secrets = FakeSecrets())
        }

        val res = client.post("/tts") {
            contentType(ContentType.Application.Json)
            setBody("""{"texto": "Hola Haru"}""")
        }
        assertEquals(HttpStatusCode.BadGateway, res.status)
        val body = res.bodyAsText()
        assertTrue(body.contains("error en proxy tts"))
    }
}
