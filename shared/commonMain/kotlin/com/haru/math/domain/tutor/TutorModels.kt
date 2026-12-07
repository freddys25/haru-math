package com.haru.math.domain.tutor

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

data class TutorReply(
    val emotion: HaruEmotion,
    val text: String,
    val result: com.haru.math.domain.math.EvaluationResult? = null,
    val solvedInLesson: Int = 0,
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
)

interface TutorClient {
    suspend fun ask(context: TutorContext): TutorReply
}
