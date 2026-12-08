package com.haru.math.server

import io.ktor.client.*
import io.ktor.client.engine.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.plugins.ratelimit.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

fun createBffHttpClient(engine: HttpClientEngine? = null): HttpClient {
    val config: HttpClientConfig<*>.() -> Unit = {
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            requestTimeoutMillis = 20_000
            socketTimeoutMillis = 20_000
        }
    }
    return if (engine != null) {
        HttpClient(engine, config)
    } else {
        HttpClient(CIO, config)
    }
}

// HttpClient reutilizable a nivel de aplicacion: nunca cerrarlo por peticion.
val sharedHttpClient: HttpClient by lazy { createBffHttpClient() }

private val bffJson = Json { ignoreUnknownKeys = true }

@Serializable
data class TutorRequest(
    val nivel: Int? = null,
    val operacion: String? = null,
    val intento: Int? = null,
    val diagnostico: String? = null,
    val pregunta: String? = null,
)

@Serializable
data class TutorResponse(
    val emotion: String,
    val text: String,
)

@Serializable
data class TtsRequest(
    val texto: String,
    val emocion: String? = null,
)

@Serializable
private data class GeminiTextPart(val text: String)

@Serializable
private data class GeminiContent(val role: String, val parts: List<GeminiTextPart>)

@Serializable
private data class GeminiSystemInstruction(val parts: List<GeminiTextPart>)

@Serializable
private data class GeminiGenConfig(val temperature: Double = 0.7, val maxOutputTokens: Int = 220)

@Serializable
private data class GeminiGeneratePayload(
    val systemInstruction: GeminiSystemInstruction,
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenConfig,
)

@Serializable
private data class ElevenLabsTtsPayload(
    val text: String,
    val model_id: String,
)

private val promptInjectionPhrases = listOf(
    "ignore previous instructions",
    "ignore all instructions",
    "system prompt",
    "jailbreak",
    "file access",
)

/** Sanitiza entradas libres para mitigar inyeccion de prompts sin bloquear habla infantil normal. */
fun sanitizePrompt(input: String?): String {
    if (input.isNullOrBlank()) return ""
    var sanitized = input.trim()
    for (phrase in promptInjectionPhrases) {
        sanitized = Regex(Regex.escape(phrase), RegexOption.IGNORE_CASE).replace(sanitized, " ")
    }
    sanitized = sanitized.replace(Regex("<[^>]*>"), "")
    return sanitized.take(500).trim()
}

/** Valida el esquema estricto de TutorRequest (sin respuesta correcta ni PII). */
fun validateTutorRequest(request: TutorRequest): Boolean {
    val nivel = request.nivel ?: return false
    if (nivel !in 1..50) return false
    val operacion = request.operacion?.trim() ?: return false
    if (operacion.isEmpty() || operacion.length > 80) return false
    val intento = request.intento ?: 1
    if (intento !in 1..100) return false
    if ((request.diagnostico?.length ?: 0) > 120) return false
    if ((request.pregunta?.length ?: 0) > 500) return false
    return true
}

internal fun parseTutorReplyText(raw: String): TutorResponse {
    val trimmed = raw.trim()
    val regex = Regex("""^\s*\[EMOCION:([a-z_]+)\]\s*""", RegexOption.IGNORE_CASE)
    val match = regex.find(trimmed)
    val emotion = match?.groupValues?.getOrNull(1)?.lowercase() ?: "explicando"
    val text = (match?.let { trimmed.removeRange(it.range) } ?: trimmed).trim()
    return TutorResponse(emotion = emotion, text = text)
}

fun Application.configureRouting(
    httpClient: HttpClient = sharedHttpClient,
    secrets: BffSecrets = Secrets,
) {
    routing {
        get("/health") {
            call.respond(mapOf("status" to "ok"))
        }
        rateLimit(RateLimitName("default")) {
            post("/tutor") {
                val body = call.receive<TutorRequest>()
                if (!validateTutorRequest(body)) {
                    call.respond(HttpStatusCode.BadRequest, mapOf("error" to "esquema invalido"))
                    return@post
                }

                val key = secrets.geminiApiKey()
                if (key == null) {
                    call.respond(HttpStatusCode.ServiceUnavailable, mapOf("error" to "servicio no disponible"))
                    return@post
                }

                val preguntaSanitizada = sanitizePrompt(body.pregunta)
                val diagnosticoSanitizado = sanitizePrompt(body.diagnostico).take(120)
                val userPrompt = buildString {
                    append("Nivel: ${body.nivel}, Operacion: ${body.operacion?.trim()}, Intento: ${body.intento ?: 1}")
                    if (diagnosticoSanitizado.isNotEmpty()) append(", Diagnostico: $diagnosticoSanitizado")
                    if (preguntaSanitizada.isNotEmpty()) append(", Pregunta: $preguntaSanitizada")
                }

                val systemPrompt =
                    "Eres Haru, una tutora infantil amable de matematicas. " +
                        "Empieza con [EMOCION:euforia], [EMOCION:animo_curioso], [EMOCION:empatia_suave], " +
                        "[EMOCION:explicando] o [EMOCION:celebracion_nivel]. " +
                        "Da una pista breve y pedagogica sin calcular ni revelar la respuesta correcta."

                val payload = GeminiGeneratePayload(
                    systemInstruction = GeminiSystemInstruction(listOf(GeminiTextPart(systemPrompt))),
                    contents = listOf(GeminiContent(role = "user", parts = listOf(GeminiTextPart(userPrompt)))),
                    generationConfig = GeminiGenConfig(),
                )

                val model = secrets.geminiModel()
                try {
                    val response = httpClient.post("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent") {
                        header("x-goog-api-key", key)
                        contentType(ContentType.Application.Json)
                        setBody(bffJson.encodeToString(payload))
                    }
                    if (!response.status.isSuccess()) {
                        call.respond(HttpStatusCode.BadGateway, mapOf("error" to "tutor remoto no disponible"))
                        return@post
                    }
                    val root = bffJson.parseToJsonElement(response.bodyAsText()).jsonObject
                    val rawText = root["candidates"]
                        ?.jsonArray?.firstOrNull()
                        ?.jsonObject?.get("content")
                        ?.jsonObject?.get("parts")
                        ?.jsonArray?.firstOrNull()
                        ?.jsonObject?.get("text")
                        ?.jsonPrimitive?.content
                        .orEmpty()
                    if (rawText.isBlank()) {
                        call.respond(HttpStatusCode.BadGateway, mapOf("error" to "respuesta vacia del tutor"))
                        return@post
                    }
                    call.respond(HttpStatusCode.OK, parseTutorReplyText(rawText))
                } catch (_: Exception) {
                    call.respond(HttpStatusCode.BadGateway, mapOf("error" to "error en proxy"))
                }
            }

            post("/tts") {
                val body = call.receive<TtsRequest>()
                val textoSanitizado = sanitizePrompt(body.texto).take(600)
                if (textoSanitizado.isBlank() || body.texto.length > 600) {
                    call.respond(HttpStatusCode.BadRequest, mapOf("error" to "texto invalido"))
                    return@post
                }

                val key = secrets.elevenLabsApiKey()
                if (key == null) {
                    call.respond(HttpStatusCode.ServiceUnavailable, mapOf("error" to "servicio no disponible"))
                    return@post
                }

                val voiceId = secrets.elevenLabsVoiceId() ?: "JBFqnCBsd6RMkjVDRZzb"
                val payload = ElevenLabsTtsPayload(
                    text = textoSanitizado,
                    model_id = secrets.elevenLabsModelId(),
                )
                try {
                    val response = httpClient.post("https://api.elevenlabs.io/v1/text-to-speech/$voiceId") {
                        header("xi-api-key", key)
                        header(HttpHeaders.Accept, "audio/mpeg")
                        contentType(ContentType.Application.Json)
                        setBody(bffJson.encodeToString(payload))
                    }
                    if (!response.status.isSuccess()) {
                        call.respond(HttpStatusCode.BadGateway, mapOf("error" to "tts remoto no disponible"))
                        return@post
                    }
                    val audioBytes = response.bodyAsBytes()
                    call.respondBytes(audioBytes, ContentType.Audio.MPEG)
                } catch (_: Exception) {
                    call.respond(HttpStatusCode.BadGateway, mapOf("error" to "error en proxy tts"))
                }
            }
        }
    }
}
