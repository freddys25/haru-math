package com.haru.math.domain.tutor

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** Etiquetas emocionales que HaruAvatarWidget entiende y parsea. */
enum class HaruEmotion(val tag: String) {
    EUFORIA("euforia"),
    ANIMO_CURIOSO("animo_curioso"),
    EMPATIA_SUAVE("empatia_suave"),
    EXPLICANDO("explicando"),
    CELEBRACION_NIVEL("celebracion_nivel");

    companion object {
        fun fromTag(tag: String): HaruEmotion = entries.firstOrNull { it.tag == tag } ?: EXPLICANDO
    }
}

/**
 * Emocion del avatar en el contrato socratico. Los valores de cable son los que
 * exige `TutorResponseSocratic`; no se reutiliza [HaruEmotion] para no mezclar
 * el contrato remoto con el enum interno que consume la UI Android.
 */
@Serializable
enum class TutorAvatarEmotion(val wire: String) {
    @SerialName("celebrando")
    CELEBRANDO("celebrando"),

    @SerialName("animando")
    ANIMANDO("animando"),

    @SerialName("pensando")
    PENSANDO("pensando"),

    @SerialName("explicando")
    EXPLICANDO("explicando");

    /** Traduce a la emocion interna que ya consumen avatar y TTS. */
    fun toHaruEmotion(): HaruEmotion = when (this) {
        CELEBRANDO -> HaruEmotion.EUFORIA
        ANIMANDO -> HaruEmotion.EMPATIA_SUAVE
        PENSANDO -> HaruEmotion.ANIMO_CURIOSO
        EXPLICANDO -> HaruEmotion.EXPLICANDO
    }

    companion object {
        fun fromWire(value: String?): TutorAvatarEmotion =
            entries.firstOrNull { it.wire == value?.trim()?.lowercase() } ?: PENSANDO
    }
}

/** Accion de interfaz que Haru puede pedir tras una respuesta del menor. */
@Serializable
enum class TutorUiAction(val wire: String) {
    @SerialName("ninguna")
    NINGUNA("ninguna"),

    @SerialName("resaltar_objetos")
    RESALTAR_OBJETOS("resaltar_objetos"),

    @SerialName("mostrar_recta_numerica")
    MOSTRAR_RECTA_NUMERICA("mostrar_recta_numerica"),

    @SerialName("descomponer_numero")
    DESCOMPONER_NUMERO("descomponer_numero"),

    @SerialName("habilitar_siguiente")
    HABILITAR_SIGUIENTE("habilitar_siguiente");

    companion object {
        fun fromWire(value: String?): TutorUiAction =
            entries.firstOrNull { it.wire == value?.trim()?.lowercase() } ?: NINGUNA
    }
}

/**
 * Contrato socratico de respuesta del tutor (web/apk <-> BFF).
 *
 * Los nombres de campo son los del JSON publico y estan en espanol a proposito.
 * El objeto no tiene campo para la solucion ni para datos del menor, de modo que
 * el contrato mismo impide transportarlos.
 */
/** Comando de pizarra que el tutor puede pedir en una leccion conversacional. */
@Serializable
data class TutorBoardCommand(
    @SerialName("board_type")
    val boardType: com.haru.math.domain.curriculum.MissionBoardType,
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

@Serializable
data class TutorResponseSocratic(
    @SerialName("emocion_avatar")
    val emocionAvatar: TutorAvatarEmotion,
    @SerialName("texto_voz")
    val textoVoz: String,
    @SerialName("accion_ui")
    val accionUi: TutorUiAction,
    @SerialName("nivel_pista")
    val nivelPista: Int,
    /** Etapa pedagogica de esta respuesta. Solo presente en flujos conversacionales. */
    @SerialName("etapa_clase")
    val etapaClase: LessonStage? = null,
    /** Pizarra sugerida por el tutor. Opcional; ausente equivale a NONE. */
    @SerialName("comando_pizarra")
    val comandoPizarra: TutorBoardCommand? = null,
)

data class TutorReply(
    val emotion: HaruEmotion,
    val text: String,
    val result: com.haru.math.domain.math.EvaluationResult? = null,
    val solvedInLesson: Int = 0,
    /**
     * Respuesta socratica completa cuando el transporte la devolvio. Los
     * consumidores actuales siguen leyendo `emotion` y `text`; este campo queda
     * disponible para las olas de UI que usen `accion_ui` y `nivel_pista`.
     */
    val socratic: TutorResponseSocratic? = null,
)

/** Traduce el contrato socratico a la respuesta interna que consume la UI. */
fun TutorResponseSocratic.toTutorReply(): TutorReply = TutorReply(
    emotion = emocionAvatar.toHaruEmotion(),
    text = textoVoz,
    socratic = this,
)

/**
 * Estado del ejercicio. La solución ([resultado_correcto_interno]) vive solo en el
 * dominio local: está marcada como transitoria y nunca se serializa, así que no
 * puede viajar al proveedor remoto. Los nombres de campo están en español a
 * propósito porque [HaruPromptBuilder] los inserta tal cual en el system instruction.
 */
@Serializable
data class TutorContext(
    val unidad: Int,
    val titulo_unidad: String,
    val nivel: String,
    val titulo_nivel: String,
    val operacion: String,
    val enunciado: String,
    @Transient val resultado_correcto_interno: String = "",
    val respuesta_del_nino: String,
    val diagnostico_error: String,
    val pista_local: String,
    val pregunta_o_duda_del_nino: String,
    val respuesta_aceptada: Boolean,
    val andamiaje: String,
    val vocabulo_clave: String = "",
    val objetivo_pedagogico: String = "",
    /**
     * Equivocaciones acumuladas en el ejercicio antes de esta respuesta. El
     * andamiaje socratico deriva de aqui el `nivel_pista` (1..3). Es opcional
     * para no romper las construcciones existentes de [TutorContext].
     */
    val intentos_fallidos: Int = 0,
    /**
     * Historial de conversación con el tutor (maximo 8 turnos recientes).
     * Cada turno usa "role" HARU o STUDENT y "text" sanitizado antes de enviarlo.
     */
    val conversation_history: List<ConversationTurn> = emptyList(),
    /**
     * Identificador de la misión activa (N1, N2, etc.) o null si no hay.
     */
    val mission_id: String? = null,
    /**
     * Etapa del lesson: TEACHING, EXPLORING, PRACTICING, MASTERED.
     */
    val lesson_stage: LessonStage? = null,
    /**
     * Evento del tablero: descripcion breve y acotada de la accion del nino.
     * Viaja al BFF como texto para que el tutor comente el estado real del reto.
     */
    val board_event: String? = null,
)

/**
 * Un turno de conversación en el historial.
 */
@Serializable
data class ConversationTurn(
    val role: String,  // "HARU" o "STUDENT"
    val text: String,
) {
    init {
        require(role in listOf("HARU", "STUDENT")) { "Role debe ser HARU o STUDENT" }
        require(text.isNotBlank()) { "El texto del turno no puede estar vacío" }
    }

    companion object {
        fun haru(text: String) = ConversationTurn("HARU", text)
        fun student(text: String) = ConversationTurn("STUDENT", text)

        @Deprecated("Usar student(text)", ReplaceWith("student(text)"))
        fun user(text: String) = student(text)

        @Deprecated("Usar haru(text)", ReplaceWith("haru(text)"))
        fun assistant(text: String) = haru(text)
    }
}

/**
 * Etapas del lesson según el esquema pedagogico.
 */
@Serializable
enum class LessonStage {
    TEACHING,
    EXPLORING,
    PRACTICING,
    MASTERED,
    ;

    companion object {
        fun fromString(value: String?): LessonStage = when (value?.uppercase()) {
            "TEACHING", "ENSEñanza" -> TEACHING
            "EXPLORING", "EXPLORACIÓN" -> EXPLORING
            "PRACTICING", "PRACTICA" -> PRACTICING
            "MASTERED", "DOMINADO" -> MASTERED
            else -> TEACHING
        }
    }
}

/**
 * Tipos de eventos del tablero para notificar al tutor.
 */
@Serializable
enum class BoardEvent {
    OBJECT_PLACED,
    OBJECT_REMOVED,
    SCALE_BALANCED,
    SCALE_TIPPED_LEFT,
    SCALE_TIPPED_RIGHT,
    COUNT_COMPLETED,
    ;

    companion object {
        fun fromString(value: String?): BoardEvent = when (value?.uppercase()) {
            "OBJECT_PLACED" -> OBJECT_PLACED
            "OBJECT_REMOVED" -> OBJECT_REMOVED
            "SCALE_BALANCED" -> SCALE_BALANCED
            "SCALE_TIPPED_LEFT" -> SCALE_TIPPED_LEFT
            "SCALE_TIPPED_RIGHT" -> SCALE_TIPPED_RIGHT
            "COUNT_COMPLETED" -> COUNT_COMPLETED
            else -> OBJECT_PLACED
        }
    }
}

interface TutorClient {
    suspend fun ask(context: TutorContext): TutorReply
}
