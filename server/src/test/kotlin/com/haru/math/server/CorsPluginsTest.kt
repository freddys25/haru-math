package com.haru.math.server

import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.testing.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CorsPluginsTest {

    @Test
    fun `OPTIONS auth login from vercel preview returns Allow-Origin`() = testApplication {
        System.setProperty("CORS_ALLOWED_ORIGINS", "")
        application {
            configurePlugins()
            configureRouting()
        }
        val response = client.options("/auth/login") {
            header(HttpHeaders.Origin, "https://haru-math-a6rckua6c-freddyeguezvillasana-5889.vercel.app")
            header(HttpHeaders.AccessControlRequestMethod, "POST")
            header(HttpHeaders.AccessControlRequestHeaders, "content-type,x-haru-session")
        }
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(
            "https://haru-math-a6rckua6c-freddyeguezvillasana-5889.vercel.app",
            response.headers[HttpHeaders.AccessControlAllowOrigin]
        )
    }

    @Test
    fun `OPTIONS tts from vercel preview allows Put and Delete methods and custom headers`() = testApplication {
        System.setProperty("CORS_ALLOWED_ORIGINS", "")
        application {
            configurePlugins()
            configureRouting()
        }
        val response = client.options("/tts") {
            header(HttpHeaders.Origin, "https://haru-math.vercel.app")
            header(HttpHeaders.AccessControlRequestMethod, "POST")
            header(HttpHeaders.AccessControlRequestHeaders, "content-type,x-haru-session,x-haru-tts-cache")
            header("X-Haru-Session", "test-session-vercel")
        }
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(
            "https://haru-math.vercel.app",
            response.headers[HttpHeaders.AccessControlAllowOrigin]
        )
        val allowMethods = response.headers[HttpHeaders.AccessControlAllowMethods] ?: ""
        assertEquals(
            true,
            allowMethods.contains("PUT"),
            "PUT method should be allowed but got: $allowMethods"
        )
        assertEquals(
            true,
            allowMethods.contains("DELETE"),
            "DELETE method should be allowed but got: $allowMethods"
        )
        val allowHeaders = response.headers[HttpHeaders.AccessControlAllowHeaders] ?: ""
        assertEquals(
            true,
            allowHeaders.contains("x-haru-tts-cache"),
            "x-haru-tts-cache header should be allowed but got: $allowHeaders"
        )
    }

    @Test
    fun `OPTIONS auth login from unauthorized vercel app is blocked`() = testApplication {
        System.setProperty("CORS_ALLOWED_ORIGINS", "")
        application {
            configurePlugins()
            configureRouting()
        }
        val response = client.options("/auth/login") {
            header(HttpHeaders.Origin, "https://otro-proyecto.vercel.app")
            header(HttpHeaders.AccessControlRequestMethod, "POST")
            header(HttpHeaders.AccessControlRequestHeaders, "content-type,x-haru-session")
        }
        assertEquals(HttpStatusCode.Forbidden, response.status)
        assertNull(response.headers[HttpHeaders.AccessControlAllowOrigin])
    }
}