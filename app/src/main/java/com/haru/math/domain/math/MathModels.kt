package com.haru.math.domain.math

import com.haru.math.domain.curriculum.LevelId
import com.haru.math.domain.curriculum.Operation
import com.haru.math.domain.curriculum.ScaffoldLevel

/** Clasificación del error antes de pedirle ayuda a Gemini. */
enum class ErrorDiagnosis {
    NONE,
    CONFUSED_OPERATION,
    ORDER_OR_SIGN_ERROR,
    CARRY_OVER_ERROR,
    OFF_BY_ONE_GROUP,
    FRACTION_INVERTED,
    GENERAL_MISMATCH;

    /** Etiqueta estable que se envía en el JSON del prompt de Haru. */
    val wireName: String get() = name
}

enum class VisualKind {
    COUNT_OBJECTS,
    TENS_ONES,
    BLOCKS,
    BALANCE,
    NUMBER_LINE,
    GROUP_ROWS,
    PIE,
}

/**
 * Descripción declarativa de lo que debe dibujar la UI. El motor matemático decidirá
 * QUÉ se dibuja; ProceduralArtCanvas decidirá CÓMO se dibuja.
 */
data class VisualSpec(
    val kind: VisualKind,
    val count: Int = 0,
    val groups: Int = 0,
    val perGroup: Int = 0,
    val valueA: Int = 0,
    val valueB: Int = 0,
    val parts: Int = 0,
    val selectedParts: Int = 0,
    val label: String = "",
)

data class Exercise(
    val id: String,
    val levelId: LevelId,
    val operation: Operation,
    val prompt: String,
    val visual: VisualSpec,
    val expectedResult: String,
    val stepByStepBreakdown: List<String>,
    val scaffold: ScaffoldLevel,
    val operands: List<Int> = emptyList(),
    val hintPool: List<String> = emptyList(),
    val acceptedAnswers: Set<String> = setOf(expectedResult),
    /** Contrato pedagógico sincronizado; por defecto neutral para ejercicios de test. */
    val pedagogy: PedagogicalExercisePayload = PedagogicalExercisePayload.EMPTY,
)

data class EvaluationResult(
    val correct: Boolean,
    val diagnosis: ErrorDiagnosis,
    val explanation: String,
    val hint: String,
) {
    /** Alias explícito usado por la suite de verificación curricular. */
    val isCorrect: Boolean get() = correct
}
