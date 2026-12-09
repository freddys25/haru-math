package com.haru.math.data.tutor

import com.haru.math.data.DEFAULT_BFF_BASE_URL
import com.haru.math.data.sharedBffHttpClient
import com.haru.math.domain.ports.IOResult
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.TutorClient
import com.haru.math.domain.tutor.TutorContext
import com.haru.math.domain.tutor.TutorReply
import com.haru.math.domain.tutor.TutorReplyGuard
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlin.coroutines.cancellation.CancellationException

/**
 * Esquema exacto de `POST /tutor` del BFF ya certificado.
 *
 * No existe campo para `resultado_correcto_interno` ni para datos del menor
 * (nombre o edad): lo que no esta en el DTO no puede viajar al proveedor. La
 * solucion vive solo en el dominio local y en [TutorContext], donde es transitoria.
 */
@Serializable
internal data class TutorRequestDto(
    val nivel: Int,
    val operacion: String,
    val intento: Int,
    val diagnostico: String,
    val pregunta: String,
)

/** Respuesta normalizada del BFF: `{emotion, text}`. */
@Serializable
internal data class TutorReplyDto(
    val emotion: String = "explicando",
    val text: String = "",
)

/**
 * Adaptador de [TutorClient] contra el BFF Ktor. El cliente HTTP es compartido
 * y perezoso: se reutiliza entre peticiones y nunca se cierra aqui.
 *
 * Reglas invariantes:
 * 1. El cuerpo enviado nunca incluye la solucion ni datos identificables del menor.
 * 2. Toda respuesta pasa por [TutorReplyGuard] antes de llegar a la UI.
 * 3. Los fallos de red o HTTP degradan con una pista local segura, sin excepciones
 *    no controladas hacia la UI y sin registrar contenido sensible.
 */
class BffTutorClient(
    baseUrl: String = DEFAULT_BFF_BASE_URL,
    private val client: HttpClient = sharedBffHttpClient,
) : TutorClient {

    private val tutorUrl: String = "${baseUrl.trimEnd('/')}/tutor"

    /**
     * Devuelve siempre una respuesta segura: nunca lanza por fallo de red, cuota
     * o clave ausente. Si el BFF no responde se usa la pista local saneada.
     */
    override suspend fun ask(context: TutorContext): TutorReply {
        val reply = when (val result = askResult(context)) {
            is IOResult.Success -> result.data
            is IOResult.Error -> degradedReply(context)
        }
        return TutorReplyGuard.guard(reply, context)
    }

    /**
     * Variante observable para telemetria de QA y ViewModels: distingue exito de
     * degradacion sin exponer detalles tecnicos al menor. El exito ya viene
     * filtrado por [TutorReplyGuard].
     */
    suspend fun askResult(context: TutorContext): IOResult<TutorReply> = try {
        val response = client.post(tutorUrl) {
            contentType(ContentType.Application.Json)
            setBody(context.toBffRequest())
        }
        if (!response.status.isSuccess()) {
            IOResult.Error("HTTP ${response.status.value} en /tutor")
        } else {
            val dto = response.body<TutorReplyDto>()
            val text = dto.text.trim()
            if (text.isEmpty()) {
                IOResult.Error("respuesta vacia del tutor")
            } else {
                val reply = TutorReply(HaruEmotion.fromTag(dto.emotion), text)
                IOResult.Success(TutorReplyGuard.guard(reply, context))
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Throwable) {
        IOResult.Error(error.message ?: "fallo de red en /tutor")
    }

    private fun degradedReply(context: TutorContext): TutorReply = TutorReply(
        emotion = HaruEmotion.EMPATIA_SUAVE,
        text = TutorReplyGuard.safeHint(context),
    )
}

/**
 * Traduce el contexto de dominio al esquema estricto del BFF. Trunca los textos
 * a los limites que valida el gateway para no provocar un 400 por longitud.
 */
internal fun TutorContext.toBffRequest(): TutorRequestDto = TutorRequestDto(
    nivel = bffLevelNumber(),
    operacion = operacion.trim().take(MAX_OPERATION_LENGTH),
    // TutorContext no modela el numero de intento; el BFF lo acepta opcional y
    // lo interpreta como primer intento, suficiente para la pedagogia remota.
    intento = DEFAULT_ATTEMPT,
    diagnostico = diagnostico_error.trim().take(MAX_DIAGNOSIS_LENGTH),
    pregunta = pregunta_o_duda_del_nino.trim().take(MAX_QUESTION_LENGTH),
)

/** Numero global de nivel (1..50) a partir de `unidad` y `nivel` ("1.3"). */
internal fun TutorContext.bffLevelNumber(): Int {
    val local = nivel.substringAfter('.', missingDelimiterValue = "").toIntOrNull()
    val global = if (local != null && local in 1..NODES_PER_UNIT) {
        (unidad.coerceIn(1, UNITS) - 1) * NODES_PER_UNIT + local
    } else {
        unidad.coerceIn(1, UNITS)
    }
    return global.coerceIn(1, MAX_LEVEL_NUMBER)
}

private const val UNITS = 5
private const val NODES_PER_UNIT = 10
private const val MAX_LEVEL_NUMBER = UNITS * NODES_PER_UNIT
private const val DEFAULT_ATTEMPT = 1
private const val MAX_OPERATION_LENGTH = 80
private const val MAX_DIAGNOSIS_LENGTH = 120
private const val MAX_QUESTION_LENGTH = 500
