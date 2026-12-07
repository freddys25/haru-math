package com.haru.math.data.tutor

import android.os.SystemClock
import android.util.Log
import com.haru.math.domain.tutor.HaruPromptBuilder
import com.haru.math.domain.tutor.TutorClient
import com.haru.math.domain.tutor.TutorContext
import com.haru.math.domain.tutor.TutorReply
import com.haru.math.domain.tutor.TutorReplyGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class TutorUnavailableException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Puente HTTP pequeño y sustituible en tests. Sin OkHttp, sin Google Play Services. */
fun interface HttpPost {
    fun post(url: String, headers: Map<String, String>, body: String): String
}

class DefaultHttpPost : HttpPost {
    override fun post(url: String, headers: Map<String, String>, body: String): String =
        try {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 12_000
                readTimeout = 20_000
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                headers.forEach { (key, value) -> setRequestProperty(key, value) }
            }
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            connection.disconnect()
            if (code !in 200..299) throw IOException("HTTP $code: $response")
            response
        } catch (e: IOException) {
            throw TutorUnavailableException("No se pudo hablar con Haru: ${e.message}", e)
        }
}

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

class GeminiTutorClient(
    private val apiKeyProvider: () -> String?,
    private val models: List<String> = DEFAULT_MODELS,
    private val http: HttpPost = DefaultHttpPost(),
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
        Log.i(
            TAG,
            "QA_GEMINI latency_ms=${result.latencyMs} emotion=${result.reply.emotion.name} " +
                "raw=${result.raw.take(180).replace('\n', ' ')} text=${result.reply.text.take(180)}",
        )
        return result
    }

    private suspend fun askInternal(context: TutorContext): GeminiDebugReply = withContext(Dispatchers.IO) {
        val startedAt = SystemClock.elapsedRealtime()
        val key = apiKeyProvider()?.trim().orEmpty()
        if (key.isEmpty()) throw TutorUnavailableException("Falta la API Key de Gemini.")

        val request = GeminiRequest(
            systemInstruction = SystemInstruction(listOf(TextPart(promptBuilder.buildSystemInstruction(context)))),
            contents = listOf(Content("user", listOf(TextPart(promptBuilder.buildUserMessage(context))))),
            generationConfig = GenerationConfig(),
        )
        val rawResponse = generate(
            key = key,
            body = json.encodeToString(GeminiRequest.serializer(), request),
        )
        val response = runCatching { json.decodeFromString(GeminiResponse.serializer(), rawResponse) }
            .getOrElse { throw TutorUnavailableException("Respuesta de Haru no legible.", it) }
        val text = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text.orEmpty()
        if (text.isBlank()) throw TutorUnavailableException("Haru no ha respondido esta vez.")
        GeminiDebugReply(
            raw = text,
            reply = promptBuilder.parseReply(text),
            latencyMs = SystemClock.elapsedRealtime() - startedAt,
        )
    }

    suspend fun testConnection(apiKeyOverride: String? = null): String = withContext(Dispatchers.IO) {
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
        val raw = generate(
            key = key,
            body = json.encodeToString(GeminiRequest.serializer(), request),
        )
        val response = json.decodeFromString(GeminiResponse.serializer(), raw)
        val text = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text.orEmpty()
        if (text.isBlank()) throw TutorUnavailableException("La prueba no devolvió respuesta.")
        text.trim()
    }

    /** Prueba varios modelos ligeros antes de rendirse si uno está saturado (HTTP 503). */
    private suspend fun generate(key: String, body: String): String {
        var lastError: Throwable? = null
        models.forEachIndexed { index, model ->
            if (index > 0) delay(300)
            runCatching {
                postWithAuth("$BASE_URL/models/$model:generateContent", key, body)
            }.onSuccess { return it }.onFailure { error ->
                val message = error.message.orEmpty()
                if (message.contains("HTTP 401") || message.contains("HTTP 403")) {
                    throw TutorUnavailableException("La API Key de Gemini no es válida o no tiene permisos.", error)
                }
                lastError = error
            }
        }
        val detail = lastError?.message.orEmpty()
        throw TutorUnavailableException(
            if (detail.contains("HTTP 503")) {
                "Gemini está con alta demanda ahora. Vuelve a intentarlo en unos segundos."
            } else {
                "No se pudo hablar con Haru: ${detail.ifBlank { "servidor no disponible" }}"
            },
            lastError,
        )
    }

    /** AQ. se envía como Bearer; si el proveedor lo rechaza, se reintenta como API Key. */
    private fun postWithAuth(url: String, key: String, body: String): String = runCatching {
        http.post(url, authHeaders(key), body)
    }.getOrElse { error ->
        if (key.startsWith("AQ.", ignoreCase = true) && error.message.orEmpty().contains("HTTP 401")) {
            http.post(url, mapOf("x-goog-api-key" to key), body)
        } else {
            throw error
        }
    }

    /** AIza -> cabecera de API Key; AQ. -> token OAuth/Cloud como Bearer. */
    private fun authHeaders(key: String): Map<String, String> = when {
        key.startsWith("AQ.", ignoreCase = true) -> mapOf("Authorization" to "Bearer $key")
        else -> mapOf("x-goog-api-key" to key)
    }

    private companion object {
        const val TAG = "HaruDebug"
        const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        val DEFAULT_MODELS = listOf(
            "gemini-3.5-flash-lite",
            "gemini-flash-lite-latest",
            "gemini-3.8-flash",
        )
    }
}
