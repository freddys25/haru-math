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
import kotlin.test.assertFalse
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
    fun `register creates new user and returns token`() = testApplication {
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

        val response = client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"haru_kid","pin":"1234"}""")
        }

        assertEquals(HttpStatusCode.Created, response.status)
        val body = testJson().parseToJsonElement(response.bodyAsText()).jsonObject
        assertEquals("haru_kid", body["username"]?.jsonPrimitive?.content)
        assertTrue((body["userId"]?.jsonPrimitive?.long ?: 0L) > 0L)
        assertTrue(!body["token"]?.jsonPrimitive?.content.isNullOrBlank())
    }

    @Test
    fun `register rejects duplicate username`() = testApplication {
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

        val first = client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"player1","pin":"4321"}""")
        }
        assertEquals(HttpStatusCode.Created, first.status)

        val duplicate = client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"player1","pin":"4321"}""")
        }
        assertEquals(HttpStatusCode.Conflict, duplicate.status)
    }

    @Test
    fun `login rejects non-existent user`() = testApplication {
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
            setBody("""{"username":"nonexistent","pin":"1234"}""")
        }

        assertEquals(HttpStatusCode.Unauthorized, response.status)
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

        // First register the user
        val created = client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"player1","pin":"4321"}""")
        }
        assertEquals(HttpStatusCode.Created, created.status)

        // Then login with valid pin
        val valid = client.post("/auth/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"player1","pin":"4321"}""")
        }
        assertEquals(HttpStatusCode.OK, valid.status)
        val validBody = testJson().parseToJsonElement(valid.bodyAsText()).jsonObject
        assertEquals("player1", validBody["username"]?.jsonPrimitive?.content)

        // Login with invalid pin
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

        // Register and then login
        val register = client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"kid2","pin":"1111"}""")
        }
        val registerBody = testJson().parseToJsonElement(register.bodyAsText()).jsonObject
        var token = registerBody["token"]?.jsonPrimitive?.content ?: error("token faltante")

        // Also login to get a fresh token
        val login = client.post("/auth/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"kid2","pin":"1111"}""")
        }
        val loginBody = testJson().parseToJsonElement(login.bodyAsText()).jsonObject
        token = loginBody["token"]?.jsonPrimitive?.content ?: error("token faltante")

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

    @Test
    fun `logout invalidates session`() = testApplication {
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

        // Register and login
        client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"logoutuser","pin":"1234"}""")
        }
        val login = client.post("/auth/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"logoutuser","pin":"1234"}""")
        }
        val loginBody = testJson().parseToJsonElement(login.bodyAsText()).jsonObject
        val token = loginBody["token"]?.jsonPrimitive?.content ?: error("token faltante")

        // Logout
        val logout = client.post("/auth/logout") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
        assertEquals(HttpStatusCode.OK, logout.status)

        // Token should be invalid now
        val invalidAccess = client.get("/progress") {
            header("X-Haru-Session", token)
        }
        assertEquals(HttpStatusCode.Unauthorized, invalidAccess.status)
    }

    @Test
    fun `session token persists across requests`() = testApplication {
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

        // Register user
        val register = client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"persistent_user","pin":"5555"}""")
        }
        val registerBody = testJson().parseToJsonElement(register.bodyAsText()).jsonObject
        val token = registerBody["token"]?.jsonPrimitive?.content ?: error("token faltante")

        // Access protected resource with the same token (simulating session persistence)
        val access1 = client.get("/progress") {
            header("Authorization", "Bearer $token")
        }
        assertEquals(HttpStatusCode.OK, access1.status)

        // Logout and verify token is invalidated
        val logout = client.post("/auth/logout") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
        assertEquals(HttpStatusCode.OK, logout.status)

        // Token should be invalid after logout
        val access2 = client.get("/progress") {
            header("X-Haru-Session", token)
        }
        assertEquals(HttpStatusCode.Unauthorized, access2.status)
    }

    @Test
    fun `learning notes preserve semicolon delimiter correctly`() = testApplication {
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

        // Register and login
        val register = client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"notes_user","pin":"1234"}""")
        }
        val registerBody = testJson().parseToJsonElement(register.bodyAsText()).jsonObject
        val token = registerBody["token"]?.jsonPrimitive?.content ?: error("token faltante")

        // Save progress with learning notes that contain commas
        val save1 = client.post("/progress") {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Authorization, "Bearer $token")
            setBody("""{"xp":100,"streak":1,"completedLevels":["1-1"],"learningNotes":"error en numeros, confundí decimales"}""")
        }
        assertEquals(HttpStatusCode.OK, save1.status)

        // Read back and verify semicolons are normalized
        val read1 = client.get("/progress") {
            header("X-Haru-Session", token)
        }
        val readBody1 = testJson().parseToJsonElement(read1.bodyAsText()).jsonObject
        val notes1 = readBody1["learningNotes"]?.jsonPrimitive?.content ?: ""
        // Commas should be normalized to "; "
        assertTrue(notes1.contains("; "), "Learning notes should normalize commas to '; ': $notes1")
        assertFalse(notes1.contains(","), "Learning notes should not contain commas: $notes1")
    }

    @Test
    fun `merge learning notes preserves distinct entries`() = testApplication {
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

        // Register and login
        val register = client.post("/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"username":"merge_user","pin":"1234"}""")
        }
        val registerBody = testJson().parseToJsonElement(register.bodyAsText()).jsonObject
        val token = registerBody["token"]?.jsonPrimitive?.content ?: error("token faltante")

        // First update with learning notes
        val update1 = client.post("/progress") {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Authorization, "Bearer $token")
            setBody("""{"xp":50,"streak":1,"completedLevels":["1-1"],"learningNotes":"primer error"}""")
        }
        assertEquals(HttpStatusCode.OK, update1.status)

        // Second update - merge should add new notes without duplicates
        val update2 = client.post("/progress") {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Authorization, "Bearer $token")
            setBody("""{"xp":100,"streak":2,"completedLevels":["1-1","1-2"],"learningNotes":"segundo error"}""")
        }
        assertEquals(HttpStatusCode.OK, update2.status)

        // Verify merged notes
        val read = client.get("/progress") {
            header("X-Haru-Session", token)
        }
        val readBody = testJson().parseToJsonElement(read.bodyAsText()).jsonObject
        val notes = readBody["learningNotes"]?.jsonPrimitive?.content ?: ""
        
        // Should contain both notes separated by semicolon
        assertTrue(notes.contains("primer error"), "Notes should contain 'primer error': $notes")
        assertTrue(notes.contains("segundo error"), "Notes should contain 'segundo error': $notes")
        assertTrue(notes.contains("; "), "Notes should use semicolon delimiter: $notes")
    }
}