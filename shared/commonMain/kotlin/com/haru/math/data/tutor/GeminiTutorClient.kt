package com.haru.math.data.tutor

import com.haru.math.domain.tutor.HaruPromptBuilder
import com.haru.math.domain.tutor.TutorClient
import com.haru.math.domain.tutor.TutorContext
import com.haru.math.domain.tutor.TutorReply
import com.haru.math.domain.tutor.TutorReplyGuard
import com.haru.math.presentation.DebugLog
import com.haru.math.presentation.TutorUnavailableException
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.coroutines.cancellation.CancellationException

@Serializable
private data class TextPart(val text: String)

@Serializable
private data class Content(val role: String, val parts: List<TextPart>)

@Serializable
private data class SystemInstruction(val parts: List<TextPart>)

@Serializable
private data class GenerationConfig(val temperature: Double = 0.8, val maxOutputTokens: Int = 256)

@Serializable
private data class GeminiRequest(
    val systemInstruction: SystemInstruction,
    val contents: List<Content>,
    val generationConfig: GenerationConfig,
)

@Serializable
private data class GeminiResponse(val candidates: List<Candidate>? = null)

@Serializable
private data class Candidate(val content: Content? = null)

/** Resultado enriquecido para el bucle QA: conserva la etiqueta emocional cruda. */
data class GeminiDebugReply(
    val raw: String,
    val reply: TutorReply,
    val latencyMs: Long,
)

/**
 * Cliente de Gemini para KMP usando Ktor.
 * Reemplaza la implementacion legacy de HttpURLConnection.
 *
 * El [client] es inyectado para permitir pruebas con MockEngine.
 * Si no se provee, se usa el cliente compartido por defecto.
 */
class GeminiTutorClient(
    private val apiKeyProvider: () -> String?,
    private val models: List<String> = DEFAULT_MODELS,
    private val client: HttpClient = defaultGeminiClient(),
    private val promptBuilder: HaruPromptBuilder = HaruPromptBuilder(),
    private val json: Json = Json { ignoreUnknownKeys = true },
) : TutorClient {

    override suspend fun ask(context: TutorContext): TutorReply =
        TutorReplyGuard.guard(askInternal(context).reply, context)

    /**
     * Igual que [ask], pero sin el filtro anti-spoiler: expone latencia y texto
     * crudo para que el bucle QA pueda detectar si el modelo filtró la solución.
     */
    suspend fun askDebug(context: TutorContext): GeminiDebugReply {
        val result = askInternal(context)
        DebugLog.i(
            "QA_GEMINI latency_ms=${result.latencyMs} emotion=${result.reply.emotion.name} " +
                "raw=${result.raw.take(180).replace('\n', ' ')} text=${result.reply.text.take(180)}",
        )
        return result
    }

    private suspend fun askInternal(context: TutorContext): GeminiDebugReply {
        val startedAt = platformTimeMs()
        val key = apiKeyProvider()?.trim().orEmpty()
        if (key.isEmpty()) throw TutorUnavailableException("Falta la API Key de Gemini.")

        val request = GeminiRequest(
            systemInstruction = SystemInstruction(listOf(TextPart(promptBuilder.buildSystemInstruction(context)))),
            contents = listOf(Content("user", listOf(TextPart(promptBuilder.buildUserMessage(context))))),
            generationConfig = GenerationConfig(),
        )

        val rawResponse = generate(
            key = key,
            body = request
        )

        val text = rawResponse.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text.orEmpty()
        if (text.isBlank()) throw TutorUnavailableException("Haru no ha respondido esta vez.")

        return GeminiDebugReply(
            raw = text,
            reply = promptBuilder.parseReply(text),
            latencyMs = platformTimeMs() - startedAt,
        )
    }

    suspend fun testConnection(apiKeyOverride: String? = null): String {
        val key = (apiKeyOverride ?: apiKeyProvider())?.trim().orEmpty()
        if (key.isEmpty()) throw TutorUnavailableException("Falta la API Key de Gemini.")
        
        val request = GeminiRequest(
            systemInstruction = SystemInstruction(
                listOf(
                    TextPart(
                        "Eres Haru, una profesora alegre de matemáticas para niños. " +
                            "Saluda al adulto que acaba de configurarte con una frase corta y cálida " +
                            "(máximo 12 palabras), empieza con [EMOCION:euforia] y no menciones la API ni la prueba técnica.",
                    ),
                ),
            ),
            contents = listOf(Content("user", listOf(TextPart("La conexión ya está lista. Saluda a tu nueva familia.")))),
            generationConfig = GenerationConfig(temperature = 0.6, maxOutputTokens = 48),
        )

        val response = generate(
            key = key,
            body = request
        )

        val text = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text.orEmpty()
        if (text.isBlank()) throw TutorUnavailableException("La prueba no devolvió respuesta.")
        return text.trim()
    }

    private suspend fun generate(key: String, body: GeminiRequest): GeminiResponse {
        var lastError: Throwable? = null
        models.forEachIndexed { index, model ->
            if (index > 0) delay(300)
            try {
                val response = postWithAuth("$BASE_URL/models/$model:generateContent", key, body)
                if (response.status.isSuccess()) {
                    return response.body<GeminiResponse>()
                }
                
                val status = response.status.value
                val errorBody = runCatching { response.body<String>() }.getOrDefault("no detail")
                
                if (status == 401 || status == 403) {
                    throw TutorUnavailableException("La API Key de Gemini no es válida o no tiene permisos.")
                }
                
                lastError = Exception("HTTP $status: $errorBody")
            } catch (e: CancellationException) {
                throw e
            } catch (e: TutorUnavailableException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }

        val detail = lastError?.message.orEmpty()
        throw TutorUnavailableException(
            if (detail.contains("503")) {
                "Gemini está con alta demanda ahora. Vuelve a intentarlo en unos segundos."
            } else {
                "No se pudo hablar con Haru: ${detail.ifBlank { "servidor no disponible" }}"
            }
        )
    }

    private suspend fun postWithAuth(url: String, key: String, body: GeminiRequest) = try {
        client.post(url) {
            contentType(ContentType.Application.Json)
            authHeaders(key).forEach { (k, v) -> header(k, v) }
            setBody(body)
        }.let { response ->
            if (key.startsWith("AQ.", ignoreCase = true) && response.status == HttpStatusCode.Unauthorized) {
                client.post(url) {
                    contentType(ContentType.Application.Json)
                    header("x-goog-api-key", key)
                    setBody(body)
                }
            } else {
                response
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw e
    }

    private fun authHeaders(key: String): Map<String, String> = when {
        key.startsWith("AQ.", ignoreCase = true) -> mapOf("Authorization" to "Bearer $key")
        else -> mapOf("x-goog-api-key" to key)
    }

    private companion object {
        const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        val DEFAULT_MODELS = listOf(
            "gemini-1.5-flash-8b",
            "gemini-1.5-flash",
            "gemini-1.5-pro",
        )
    }
}

/**
 * Crea un cliente Ktor predeterminado para llamadas a la API de Gemini.
 * Usa el motor de plataforma y configura ContentNegotiation con JSON.
 */
private fun defaultGeminiClient(): HttpClient = HttpClient {
    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
}

/**
 * Actual para obtener tiempo en ms de forma portable.
 * Android Implementation: shared/androidMain/kotlin/com/haru/math/data/tutor/GeminiTimeActual.kt
 * WasmJs Implementation: shared/wasmJsMain/kotlin/com/haru/math/data/tutor/GeminiTimeActual.kt
 */
internal expect fun platformTimeMs(): Long
