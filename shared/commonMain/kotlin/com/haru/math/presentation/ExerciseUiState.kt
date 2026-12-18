package com.haru.math.presentation

import com.haru.math.domain.math.EvaluationResult
import com.haru.math.domain.math.Exercise
import com.haru.math.domain.tutor.TutorReply

/**
 * Estado observable del ejercicio de matematicas.
 * Parte de la capa de presentacion compartida.
 */
data class ExerciseUiState(
    val exercise: Exercise? = null,
    val answer: String = "",
    val recognition: String? = null,
    val recognitionConfidence: Float = 0f,
    val result: EvaluationResult? = null,
    val tutorReply: TutorReply? = null,
    val busy: Boolean = false,
    val clearSignal: Int = 0,
    val attempt: Int = 0,
    val solvedInLesson: Int = 0,
    val lessonTotal: Int = 5,
    val lessonCompleted: Boolean = false,
    val levelTitle: String = "",
    val levelGoal: String = "",
    /** Frase exacta que Haru esta diciendo ahora: la tarjeta superior la refleja. */
    val spokenText: String = "",
    /** Espejo pedagogico de [spokenText] usado por la tarjeta "Haru te dice". */
    val haruBubbleText: String = "",
    /** Instruccion tactil concreta de la pizarra, sin tecnicismos. */
    val stageActionPrompt: String = "",
    val numerator: String = "",
    val denominator: String = "",
    val signNegative: Boolean = false,
    val countedIndices: Set<Int> = emptySet(),
    val objetosContados: Int = 0,
    val backgroundColor: Int = 0xFFFFFFFF.toInt(),
    /** Equivocaciones acumuladas antes de esta respuesta correcta. */
    val failedAttempts: Int = 0,
)