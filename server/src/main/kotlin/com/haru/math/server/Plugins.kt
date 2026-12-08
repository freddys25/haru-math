package com.haru.math.server

import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.plugins.ratelimit.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import kotlinx.serialization.json.Json
import org.slf4j.event.Level
import java.net.URI
import kotlin.time.Duration.Companion.minutes

fun Application.configurePlugins() {
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true; prettyPrint = false })
    }
    install(CORS) {
        val rawOrigins = (System.getenv("CORS_ALLOWED_ORIGINS") ?: "http://localhost:8080,http://localhost:3000")
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "*" }
        rawOrigins.forEach { origin ->
            runCatching { URI(origin) }.getOrNull()?.let { uri ->
                val host = uri.host ?: return@let
                val hostWithPort = if (uri.port > 0) "$host:${uri.port}" else host
                val scheme = uri.scheme?.lowercase()?.takeIf { it == "http" || it == "https" } ?: "https"
                allowHost(hostWithPort, schemes = listOf(scheme))
            }
        }
        allowMethod(HttpMethod.Options)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Get)
        allowHeader(HttpHeaders.ContentType)
        allowHeader("X-Haru-Session")
    }
    install(CallLogging) {
        level = Level.INFO
        format { call ->
            val status = call.response.status()
            val method = call.request.httpMethod.value
            val path = call.request.path()
            "$method $path -> ${status?.value ?: "-"}"
        }
    }
    install(RateLimit) {
        register(RateLimitName("default")) {
            rateLimiter(limit = 60, refillPeriod = 1.minutes)
            requestKey { call ->
                val session = call.request.headers["X-Haru-Session"]?.trim()?.takeIf { it.isNotEmpty() }
                val ip = call.request.headers["X-Forwarded-For"]
                    ?.substringBefore(",")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: call.request.local.remoteHost
                session ?: ip
            }
        }
    }
    install(StatusPages) {
        exception<BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, mapOf("error" to "solicitud invalida"))
        }
        exception<Throwable> { call, _ ->
            call.respond(HttpStatusCode.InternalServerError, mapOf("error" to "error interno del servidor"))
        }
    }
}
