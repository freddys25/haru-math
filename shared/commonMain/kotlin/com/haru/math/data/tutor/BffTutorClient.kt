package com.haru.math.data.tutor

import com.haru.math.data.DEFAULT_BFF_BASE_URL
import com.haru.math.data.sharedBffHttpClient
import com.haru.math.domain.curriculum.MissionBoardType
import com.haru.math.domain.ports.IOResult
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.LessonStage
import com.haru.math.domain.tutor.TutorAvatarEmotion
import com.haru.math.domain.tutor.TutorBoardCommand
import com.haru.math.domain.tutor.TutorClient
import com.haru.math.domain.tutor.TutorContext
import com.haru.math.domain.tutor.TutorReply
import com.haru.math.domain.tutor.TutorReplyGuard
import com.haru.math.domain.tutor.TutorResponseSocratic
import com.haru.math.domain.tutor.TutorUiAction
import com.haru.math.domain.tutor.TutorVoiceRules
import com.haru.math.domain.tutor.toTutorReply
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.coroutines.cancellation.CancellationException

/**
 * Turno de conversación para el historial (formato JSON).
 */
@Serializable
internal data class ConversationTurnDto(
    val role: String,  // "HARU" o "STUDENT"
    val text: String,
)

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
    val intentos_fallidos: Int,
    val respuesta_aceptada: Boolean,
    val enunciado: String,
    val objetivo_pedagogico: String,
    val respuesta_del_nino: String,
    /**
     * Historial de conversación sanitizado (max 8 turns).
     */
    val conversation_history: List<ConversationTurnDto> = emptyList(),
    /**
     * Identificador de la misión activa (N1, N2, etc.) o null si no hay.
     */
    val mission_id: String? = null,
    /**
     * Etapa del lesson: TEACHING, EXPLORING, PRACTICING o MASTERED.
     */
    val lesson_stage: String? = null,
    /**
     * Evento del tablero: notificar acciones del niño.
     */
    val board_event: String? = null,
)

/** Comando de pizarra tal como llega del BFF, acotado antes de entrar al dominio. */
@Serializable
internal data class TutorBoardCommandDto(
    @SerialName("board_type")
    val boardType: String? = null,
    val theme: String? = null,
    @SerialName("left_count")
    val leftCount: Int? = null,
    @SerialName("right_count")
    val rightCount: Int? = null,
    @SerialName("target_count")
    val targetCount: Int? = null,
    @SerialName("highlight_indices")
    val highlightIndices: List<Int> = emptyList(),
    @SerialName("instruction_short")
    val instructionShort: String? = null,
)

/**
 * Respuesta del BFF. Acepta el contrato socratico conversacional y, durante la
 * transicion, el formato heredado `{emotion, text}` para que un servidor antiguo
 * no rompa la app.
 */
@Serializable
internal data class TutorReplyDto(
    val emotion: String? = null,
    val text: String? = null,
    @SerialName("emocion_avatar")
    val emocionAvatar: String? = null,
    @SerialName("texto_voz")
    val textoVoz: String? = null,
    @SerialName("accion_ui")
    val accionUi: String? = null,
    @SerialName("nivel_pista")
    val nivelPista: Int? = null,
    @SerialName("etapa_clase")
    val etapaClase: String? = null,
    @SerialName("comando_pizarra")
    val comandoPizarra: TutorBoardCommandDto? = null,
) {
    /** Devuelve el contrato socratico si el cuerpo lo trae; null si es heredado. */
    fun toSocratic(): TutorResponseSocratic? {
        val voz = textoVoz?.takeIf { it.isNotBlank() } ?: return null
        val board = comandoPizarra?.let { dto ->
            TutorBoardCommand(
                boardType = MissionBoardType.fromWire(dto.boardType),
                theme = dto.theme?.take(40)?.trim()?.takeIf { it.isNotBlank() },
                leftCount = dto.leftCount?.coerceIn(0, 20),
                rightCount = dto.rightCount?.coerceIn(0, 20),
                targetCount = dto.targetCount?.coerceIn(0, 20),
                highlightIndices = dto.highlightIndices.filter { it in 0..19 }.distinct().take(10),
                instructionShort = dto.instructionShort?.take(80)?.trim()?.takeIf { it.isNotBlank() },
            )
        }
        return TutorResponseSocratic(
            emocionAvatar = TutorAvatarEmotion.fromWire(emocionAvatar),
            textoVoz = voz,
            accionUi = TutorUiAction.fromWire(accionUi),
            nivelPista = (nivelPista ?: 0).coerceIn(0, 3),
            etapaClase = etapaClase?.let { LessonStage.fromString(it) },
            comandoPizarra = board,
        )
    }
}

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
    private val sessionTokenProvider: () -> String? = { null },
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
            sessionTokenProvider()?.takeIf { it.isNotBlank() }?.let { token ->
                header("X-Haru-Session", token)
            }
            setBody(context.toBffRequest())
        }
        if (!response.status.isSuccess()) {
            IOResult.Error("HTTP ${response.status.value} en /tutor")
        } else {
            val dto = response.body<TutorReplyDto>()
            // El filtro anti-spoilers se aplica antes de que la respuesta salga
            // del cliente hacia VoiceConversationController o la UI. `guardSocratic`
            // vuelve a filtrar (idempotente) y anade el andamiaje por intentos.
            val socratic = dto.toSocratic()?.let { TutorReplyGuard.sanitize(it, context) }
            val reply = when {
                socratic != null -> TutorReplyGuard.guardSocratic(socratic, context).toTutorReply()
                !dto.text.isNullOrBlank() -> {
                    // La rama heredada tambien pasa por las reglas de voz para
                    // que un servidor antiguo no envie emojis o parrafos al TTS.
                    val clean = TutorVoiceRules.sanitize(dto.text)
                    if (clean.isBlank()) {
                        null
                    } else {
                        TutorReply(HaruEmotion.fromTag(dto.emotion ?: "explicando"), clean)
                    }
                }
                else -> null
            }
            if (reply == null) {
                IOResult.Error("respuesta vacia del tutor")
            } else {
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
internal fun TutorContext.toBffRequest(): TutorRequestDto {
    // Historial conversacional: maximo 8 turnos, roles HARU/STUDENT y texto acotado.
    val sanitizedHistory = conversation_history
        .takeLast(8)
        .mapNotNull { turn ->
            val cleanText = turn.text.take(500).trim()
            if (cleanText.isBlank()) return@mapNotNull null
            ConversationTurnDto(
                role = when (turn.role.trim().uppercase()) {
                    "HARU", "ASSISTANT" -> "HARU"
                    else -> "STUDENT"
                },
                text = cleanText,
            )
        }

    return TutorRequestDto(
        nivel = bffLevelNumber(),
        operacion = operacion.trim().take(MAX_OPERATION_LENGTH),
        // El BFF recibe el numero de intento actual y las equivocaciones acumuladas
        // para derivar el andamiaje socratico (nivel_pista).
        intento = (intentos_fallidos.coerceIn(0, MAX_FAILED_ATTEMPTS) + 1),
        diagnostico = diagnostico_error.trim().take(MAX_DIAGNOSIS_LENGTH),
        pregunta = pregunta_o_duda_del_nino.trim().take(MAX_QUESTION_LENGTH),
        intentos_fallidos = intentos_fallidos.coerceIn(0, MAX_FAILED_ATTEMPTS),
        respuesta_aceptada = respuesta_aceptada,
        // Campos pedagogicos para el scaffold de aprendizaje
        enunciado = enunciado.trim().take(MAX_ENUNCIADO_LENGTH),
        objetivo_pedagogico = objetivo_pedagogico.trim().take(MAX_OBJETIVO_LENGTH),
        respuesta_del_nino = respuesta_del_nino.trim().take(MAX_RESPUESTA_LENGTH),
        conversation_history = sanitizedHistory,
        mission_id = mission_id?.trim()?.uppercase()?.take(10),
        lesson_stage = lesson_stage?.name,
        board_event = board_event?.trim()?.take(30)?.takeIf { it.isNotBlank() },
    )
}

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
private const val MAX_FAILED_ATTEMPTS = 99
private const val MAX_OPERATION_LENGTH = 80
private const val MAX_DIAGNOSIS_LENGTH = 120
private const val MAX_QUESTION_LENGTH = 500
private const val MAX_ENUNCIADO_LENGTH = 300
private const val MAX_OBJETIVO_LENGTH = 100
private const val MAX_RESPUESTA_LENGTH = 50