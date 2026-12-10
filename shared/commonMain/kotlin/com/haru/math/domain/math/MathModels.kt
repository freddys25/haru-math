package com.haru.math.domain.math

import com.haru.math.domain.curriculum.LevelId
import com.haru.math.domain.curriculum.Operation
import com.haru.math.domain.curriculum.ScaffoldLevel

/** Enumeracion de los tipos de visualizacion para los ejercicios. */
enum class VisualKind {
    COUNT_OBJECTS,   // Cestas con frutas, manzanas, etc.
    TENS_ONES,       // Bloques de decenas y unidades
    BLOCKS,          // Grupos de bloques rectangular
    BALANCE,         // Balanza con pesos
    NUMBER_LINE,     // Linea numerica
    GROUP_ROWS,      // Filas de grupos (ej. 3 grupos de 4)
    PIE,             // Diagrama de pastel
}

/** Especificacion visual declarativa para los ejercicios. */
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
