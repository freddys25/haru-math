package com.haru.math.data

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BffHttpClientAuthProgressTest {

    private val jsonHeaders =
        headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    @Test
    fun login_posts_credentials_and_returns_response_on_success() = runTest {
        var capturedMethod: HttpMethod? = null
        var capturedPath = ""
        var capturedBody = ""
        val engine = MockEngine { request ->
            capturedMethod = request.method
            capturedPath = request.url.encodedPath
            capturedBody = request.body.toByteArray().decodeToString()
            respond(
                content = """{"userId":7,"username":"nina","token":"haru_v1.7.test"}""",
                status = HttpStatusCode.OK,
                headers = jsonHeaders,
            )
        }
        val client = BffHttpClient("http://bff.test", createBffHttpClient(engine))

        val result = client.login("nina", "1234")

        assertEquals(HttpMethod.Post, capturedMethod)
        assertEquals("/auth/login", capturedPath)
        val payload = Json.parseToJsonElement(capturedBody).jsonObject
        assertEquals("nina", payload["username"]?.jsonPrimitive?.content)
        assertEquals("1234", payload["pin"]?.jsonPrimitive?.content)
        assertTrue(result.isSuccess)
        val data = result.getOrThrow()
        assertEquals(7L, data.userId)
        assertEquals("nina", data.username)
        assertEquals("haru_v1.7.test", data.token)
    }

    @Test
    fun login_returns_failure_on_http_error() = runTest {
        val engine = MockEngine {
            respond(
                content = """{"error":"credenciales invalidas"}""",
                status = HttpStatusCode.Unauthorized,
                headers = jsonHeaders,
            )
        }
        val client = BffHttpClient("http://bff.test", createBffHttpClient(engine))

        val result = client.login("nina", "9999")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("401") == true)
    }

    @Test
    fun getProgress_sends_session_header_and_returns_dto_on_success() = runTest {
        var capturedMethod: HttpMethod? = null
        var capturedPath = ""
        var capturedHeader = ""
        val engine = MockEngine { request ->
            capturedMethod = request.method
            capturedPath = request.url.encodedPath
            capturedHeader = request.headers["X-Haru-Session"].orEmpty()
            respond(
                content = """{"userId":7,"username":"nina","xp":120,"streak":3,"completedLevels":["1-1","1-2"]}""",
                status = HttpStatusCode.OK,
                headers = jsonHeaders,
            )
        }
        val client = BffHttpClient("http://bff.test", createBffHttpClient(engine))

        val result = client.getProgress("haru_v1.7.test")

        assertEquals(HttpMethod.Get, capturedMethod)
        assertEquals("/progress", capturedPath)
        assertEquals("haru_v1.7.test", capturedHeader)
        assertTrue(result.isSuccess)
        val dto = result.getOrThrow()
        assertEquals(120, dto.xp)
        assertEquals(3, dto.streak)
        assertEquals(listOf("1-1", "1-2"), dto.completedLevels)
    }

    @Test
    fun getProgress_returns_failure_on_http_error() = runTest {
        val engine = MockEngine {
            respond(
                content = """{"error":"sesion invalida"}""",
                status = HttpStatusCode.Unauthorized,
                headers = jsonHeaders,
            )
        }
        val client = BffHttpClient("http://bff.test", createBffHttpClient(engine))

        val result = client.getProgress("bad-token")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("401") == true)
    }

    @Test
    fun saveProgress_posts_body_with_session_header_on_success() = runTest {
        var capturedMethod: HttpMethod? = null
        var capturedPath = ""
        var capturedHeader = ""
        var capturedBody = ""
        val engine = MockEngine { request ->
            capturedMethod = request.method
            capturedPath = request.url.encodedPath
            capturedHeader = request.headers["X-Haru-Session"].orEmpty()
            capturedBody = request.body.toByteArray().decodeToString()
            respond(
                content = """{"userId":7,"username":"nina","xp":200,"streak":4,"completedLevels":["1-1","1-2","1-3"]}""",
                status = HttpStatusCode.OK,
                headers = jsonHeaders,
            )
        }
        val client = BffHttpClient("http://bff.test", createBffHttpClient(engine))

        val result = client.saveProgress(
            token = "haru_v1.7.test",
            progress = UserProgressDto(xp = 200, streak = 4, completedLevels = listOf("1-1", "1-2", "1-3")),
        )

        assertEquals(HttpMethod.Post, capturedMethod)
        assertEquals("/progress", capturedPath)
        assertEquals("haru_v1.7.test", capturedHeader)
        val payload = Json.parseToJsonElement(capturedBody).jsonObject
        assertEquals(200, payload["xp"]?.jsonPrimitive?.int)
        assertEquals(4, payload["streak"]?.jsonPrimitive?.int)
        assertEquals(
            listOf("1-1", "1-2", "1-3"),
            payload["completedLevels"]?.jsonArray?.map { it.jsonPrimitive.content },
        )
        assertTrue(result.isSuccess)
    }

    @Test
    fun saveProgress_returns_failure_on_http_error() = runTest {
        val engine = MockEngine {
            respond(
                content = """{"error":"error interno del servidor"}""",
                status = HttpStatusCode.InternalServerError,
                headers = jsonHeaders,
            )
        }
        val client = BffHttpClient("http://bff.test", createBffHttpClient(engine))

        val result = client.saveProgress("haru_v1.7.test", UserProgressDto(xp = 1, streak = 1))

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("500") == true)
    }
}
