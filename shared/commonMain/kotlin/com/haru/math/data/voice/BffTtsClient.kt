package com.haru.math.data.voice

import com.haru.math.data.DEFAULT_BFF_BASE_URL
import com.haru.math.data.sharedBffHttpClient
import com.haru.math.domain.ports.IOResult
import com.haru.math.domain.tutor.HaruEmotion
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.accept
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlin.coroutines.cancellation.CancellationException

/**
 * Esquema exacto de `POST /tts` del BFF. La emocion viaja como etiqueta para que
 * el servidor pueda ajustar el estilo sin conocer al menor.
 */
@Serializable
internal data class TtsRequestDto(
    val texto: String,
    val emocion: String,
)

/**
 * Adaptador de voz contra el BFF Ktor.
 *
 * El cliente nunca conoce las claves de ElevenLabs: pide audio al gateway, que
 * las custodia. El HttpClient es compartido y no se cierra por llamada. Si el
 * servicio falla, devuelve [IOResult.Error] para que la capa superior degrade en
 * silencio al TTS nativo.
 */
class BffTtsClient(
    baseUrl: String = DEFAULT_BFF_BASE_URL,
    private val client: HttpClient = sharedBffHttpClient,
    private val sessionTokenProvider: () -> String? = { null },
) {

    private val ttsUrl: String = "${baseUrl.trimEnd('/')}/tts"
    private val healthUrl: String = "${baseUrl.trimEnd('/')}/health"

    /** Solicita audio MPEG al BFF. Devuelve los bytes o un error controlado. */
    suspend fun synthesize(
        text: String,
        emotion: HaruEmotion = HaruEmotion.EXPLICANDO,
    ): IOResult<ByteArray> {
        val clean = text.trim().take(MAX_TEXT_LENGTH)
        if (clean.isEmpty()) {
            return IOResult.Error("texto vacio para /tts")
        }
        return try {
            val response = client.post(ttsUrl) {
                contentType(ContentType.Application.Json)
                accept(ContentType.Audio.MPEG)
                sessionTokenProvider()?.takeIf { it.isNotBlank() }?.let { token ->
                    header(SESSION_HEADER, token)
                }
                setBody(TtsRequestDto(texto = clean, emocion = emotion.tag))
            }
            if (!response.status.isSuccess()) {
                IOResult.Error("HTTP ${response.status.value} en /tts")
            } else {
                IOResult.Success(response.bodyAsBytes())
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            IOResult.Error(error.message ?: "fallo de red en /tts")
        }
    }

    /** Comprueba el estado del BFF antes de intentar rutas de voz o tutor. */
    suspend fun health(): IOResult<Unit> = try {
        val response = client.get(healthUrl)
        if (response.status.isSuccess()) {
            IOResult.Success(Unit)
        } else {
            IOResult.Error("HTTP ${response.status.value} en /health")
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Throwable) {
        IOResult.Error(error.message ?: "fallo de red en /health")
    }
}

private const val MAX_TEXT_LENGTH = 600
private const val SESSION_HEADER = "X-Haru-Session"
