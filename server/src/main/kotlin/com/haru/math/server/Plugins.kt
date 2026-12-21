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

private val VERCEL_PREVIEW_ORIGIN = Regex("^https://haru-math(?:-[a-z0-9-]+)?\\.vercel\\.app$")

private fun normalizeOrigin(value: String): String = value.trim().trimEnd('/').lowercase()

private fun configuredOrigins(): Set<String> {
    val raw = System.getenv("CORS_ALLOWED_ORIGINS")
        ?: "http://localhost:8080,http://localhost:3000"
    return raw.split(',')
        .map(::normalizeOrigin)
        .filter { it.isNotEmpty() && it != "*" }
        .toSet()
}

/**
 * Lista blanca acotada: orÃ­genes configurados explÃ­citamente, previewsHTTPS del
 * proyecto en Vercel y, solo sin lista restrictiva, localhost de desarrollo.
 */
private fun isAllowedOrigin(origin: String): Boolean {
    val normalized = normalizeOrigin(origin)
    if (normalized.isEmpty() || normalized == "*") return false
    if (normalized in configuredOrigins()) return true
    if (VERCEL_PREVIEW_ORIGIN.matches(normalized)) return true

    val restricted = System.getenv("CORS_ALLOWED_ORIGINS")?.isNotBlank() == true
    if (restricted) return false

    val uri = runCatching { URI(normalized) }.getOrNull() ?: return false
    val host = uri.host?.lowercase()
    return uri.scheme?.lowercase() == "http" &&
        (host == "localhost" || host == "127.0.0.1") &&
        uri.port > 0
}

fun Application.configurePlugins() {
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true; prettyPrint = false })
    }
    install(CORS) {
        allowOrigins { origin -> isAllowedOrigin(origin) }
        allowMethod(HttpMethod.Options)
        allowMethod(HttpMethod.Get)
        allowMethod(HttpMethod.Post)
        allowMethod(HttpMethod.Put)
        allowMethod(HttpMethod.Delete)
        allowHeader(HttpHeaders.ContentType)
        allowHeader(HttpHeaders.Authorization)
        allowHeader("X-Haru-Session")
        allowHeader("x-haru-tts-cache")
        exposeHeader("X-Haru-Tts-Cache")
        allowNonSimpleContentTypes = true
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

