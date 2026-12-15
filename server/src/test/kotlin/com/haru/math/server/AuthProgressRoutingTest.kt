package com.haru.math.server

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

class AuthProgressRoutingTest {

    private fun testJson() = Json { ignoreUnknownKeys = true }

    @Test
    fun `login registers new user and returns token`() = testApplication {
        val store = InMemoryUserProgressStore()
        application {
            configurePlugins()
            configureRouting(secrets = object : BffSecrets {
                override fun geminiApiKey(): String? = null
                override fun geminiModel(): String = "gemini-flash-lite-latest"
                override fun elevenLabsApiKey(): String? = null
                override fun elevenLabsVoiceId(): String? = null
                override fun elevenLabsModelId(): String = "eleven_flash_v2_5"
            }, userProgressStore = store)
        }

        val response = client.post("/auth/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"haru_kid","pin":"1234"}""")
        }

        assertEquals(HttpStatusCode.OK, response.status)
        val body = testJson().parseToJsonElement(response.bodyAsText()).jsonObject
        assertEquals("haru_kid", body["username"]?.jsonPrimitive?.content)
        assertTrue((body["userId"]?.jsonPrimitive?.long ?: 0L) > 0L)
        assertTrue(!body["token"]?.jsonPrimitive?.content.isNullOrBlank())
    }

    @Test
    fun `login accepts valid pin and rejects invalid pin`() = testApplication {
        val store = InMemoryUserProgressStore()
        application {
            configurePlugins()
            configureRouting(secrets = object : BffSecrets {
                override fun geminiApiKey(): String? = null
                override fun geminiModel(): String = "gemini-flash-lite-latest"
                override fun elevenLabsApiKey(): String? = null
                override fun elevenLabsVoiceId(): String? = null
                override fun elevenLabsModelId(): String = "eleven_flash_v2_5"
            }, userProgressStore = store)
        }

        val created = client.post("/auth/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"player1","pin":"4321"}""")
        }
        assertEquals(HttpStatusCode.OK, created.status)

        val valid = client.post("/auth/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"player1","pin":"4321"}""")
        }
        assertEquals(HttpStatusCode.OK, valid.status)
        val validBody = testJson().parseToJsonElement(valid.bodyAsText()).jsonObject
        assertEquals("player1", validBody["username"]?.jsonPrimitive?.content)

        val invalid = client.post("/auth/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"player1","pin":"9999"}""")
        }
        assertEquals(HttpStatusCode.Unauthorized, invalid.status)
    }

    @Test
    fun `progress requires token and supports read write`() = testApplication {
        val store = InMemoryUserProgressStore()
        application {
            configurePlugins()
            configureRouting(secrets = object : BffSecrets {
                override fun geminiApiKey(): String? = null
                override fun geminiModel(): String = "gemini-flash-lite-latest"
                override fun elevenLabsApiKey(): String? = null
                override fun elevenLabsVoiceId(): String? = null
                override fun elevenLabsModelId(): String = "eleven_flash_v2_5"
            }, userProgressStore = store)
        }

        val unauthorized = client.get("/progress")
        assertEquals(HttpStatusCode.Unauthorized, unauthorized.status)

        val login = client.post("/auth/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"kid2","pin":"1111"}""")
        }
        val loginBody = testJson().parseToJsonElement(login.bodyAsText()).jsonObject
        val token = loginBody["token"]?.jsonPrimitive?.content ?: error("token faltante")

        val save = client.post("/progress") {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Authorization, "Bearer $token")
            setBody("""{"xp":120,"streak":3,"completedLevels":["1-1","1-2"]}""")
        }
        assertEquals(HttpStatusCode.OK, save.status)
        val saveBody = testJson().parseToJsonElement(save.bodyAsText()).jsonObject
        assertEquals(120, saveBody["xp"]?.jsonPrimitive?.int)
        assertEquals(3, saveBody["streak"]?.jsonPrimitive?.int)
        assertEquals(listOf("1-1", "1-2"), saveBody["completedLevels"]?.jsonArray?.map { it.jsonPrimitive.content })

        val read = client.get("/progress") {
            header("X-Haru-Session", token)
        }
        assertEquals(HttpStatusCode.OK, read.status)
        val readBody = testJson().parseToJsonElement(read.bodyAsText()).jsonObject
        assertEquals("kid2", readBody["username"]?.jsonPrimitive?.content)
        assertEquals(120, readBody["xp"]?.jsonPrimitive?.int)
        assertEquals(3, readBody["streak"]?.jsonPrimitive?.int)
        assertEquals(2, readBody["completedLevels"]?.jsonArray?.size)
    }
}
