package com.haru.math.domain.math

import com.haru.math.domain.curriculum.LevelSpec
import com.haru.math.domain.curriculum.Operation

/**
 * Motor matemático 100 % local y determinista.
 *
 * La generación de los 50 niveles vive en [ExerciseGenerator]. Aquí solo se
 * comprueba la respuesta y se diagnostica el error para que Gemini explique sin
 * spoilers. Nunca llama a la red.
 */
class MathEvaluationEngine(
    private val generator: ExerciseGenerator = ExerciseGenerator(),
) {

    fun generate(spec: LevelSpec, attempt: Int = 0): Exercise = generator.generate(spec, attempt)

    fun evaluate(exercise: Exercise, userAnswer: String): EvaluationResult {
        val answer = normalize(userAnswer)
        val expected = normalize(exercise.expectedResult)
        if (answer == expected) {
            return EvaluationResult(true, ErrorDiagnosis.NONE, "¡Exacto! Haru lo ha visto claro.", "")
        }

        val numeric = answer.toIntOrNull()
        val a = exercise.operands.getOrNull(0) ?: 0
        val b = exercise.operands.getOrNull(1) ?: 0

        if (exercise.operation == Operation.FRACTION) {
            return evaluateFraction(exercise, answer, numeric)
        }
        if (numeric == null) {
            return wrong(
                ErrorDiagnosis.GENERAL_MISMATCH,
                "No he entendido bien lo que has escrito.",
                "Escribe solo el número, con calma. Haru espera.",
            )
        }

        val expectedInt = expected.toIntOrNull() ?: return wrong(
            ErrorDiagnosis.GENERAL_MISMATCH,
            "No he podido comparar la respuesta.",
            "Inténtalo otra vez con un número.",
        )

        when (exercise.operation) {
            Operation.MUL -> {
                if (numeric == a + b) {
                    return wrong(
                        ErrorDiagnosis.CONFUSED_OPERATION,
                        "Parece que has sumado en lugar de multiplicar.",
                        "Recuerda: $a × $b significa sumar $a exactamente $b veces.",
                    )
                }
                if (numeric == expectedInt - a || numeric == expectedInt + a ||
                    numeric == expectedInt - b || numeric == expectedInt + b
                ) {
                    return wrong(
                        ErrorDiagnosis.OFF_BY_ONE_GROUP,
                        "Casi: te ha faltado o te ha sobrado un grupo completo.",
                        "Cuenta las filas de bloques de una en una antes de escribir.",
                    )
                }
            }

            Operation.ADD -> {
                if (numeric == a * b && a > 1 && b > 1) {
                    return wrong(
                        ErrorDiagnosis.CONFUSED_OPERATION,
                        "Aquí tocaba sumar, no multiplicar.",
                        "Junta $a y $b en lugar de hacer grupos.",
                    )
                }
                if (exercise.levelId.unit == 2 && exercise.levelId.level >= 7 &&
                    (numeric == expectedInt - 10 || numeric == expectedInt - 1 ||
                        numeric == expectedInt + 10 || numeric == expectedInt + 1)
                ) {
                    return wrong(
                        ErrorDiagnosis.CARRY_OVER_ERROR,
                        "El fallo está en el acarreo, muy cerca del resultado.",
                        "Suma primero las unidades y lleva la decena a su sitio.",
                    )
                }
            }

            Operation.SUB -> {
                if (numeric == b - a && b != a) {
                    return wrong(
                        ErrorDiagnosis.ORDER_OR_SIGN_ERROR,
                        "En la resta el orden sí importa: has dado la vuelta.",
                        "Empieza por $a y quita $b, no al revés.",
                    )
                }
                if (exercise.levelId.unit == 3 && exercise.levelId.level >= 7 && numeric == a + b && b > 0) {
                    return wrong(
                        ErrorDiagnosis.ORDER_OR_SIGN_ERROR,
                        "El signo menos de la izquierda manda quitar.",
                        "Ese número se resta: camina hacia la izquierda en la recta.",
                    )
                }
                if (numeric == a + b) {
                    return wrong(
                        ErrorDiagnosis.CONFUSED_OPERATION,
                        "Has sumado donde había que quitar.",
                        "Imagina que te quitan fichas: el total baja.",
                    )
                }
                if (exercise.levelId.unit == 3 && exercise.levelId.level >= 7 &&
                    (numeric == expectedInt - 1 || numeric == expectedInt + 1)
                ) {
                    return wrong(
                        ErrorDiagnosis.CARRY_OVER_ERROR,
                        "Te has quedado a un paso de la respuesta.",
                        "Cuenta los pasos en la recta, uno por uno.",
                    )
                }
            }

            Operation.DIV -> {
                if (numeric == a * b) {
                    return wrong(
                        ErrorDiagnosis.CONFUSED_OPERATION,
                        "Eso es lo contrario de dividir.",
                        "Reparte $a entre $b grupos iguales y cuenta lo que toca a cada uno.",
                    )
                }
                if (numeric == expectedInt - b || numeric == expectedInt + b) {
                    return wrong(
                        ErrorDiagnosis.OFF_BY_ONE_GROUP,
                        "Te falta o te sobra un grupo al repartir.",
                        "Comprueba que todos los grupos tengan exactamente lo mismo.",
                    )
                }
            }

            Operation.COUNT, Operation.PLACE_VALUE, Operation.FRACTION -> Unit
        }

        return wrong(
            ErrorDiagnosis.GENERAL_MISMATCH,
            "Algo no cuadra en el cálculo.",
            "Toma papel y lápiz y prueba un paso más despacio.",
        )
    }

    private fun evaluateFraction(
        exercise: Exercise,
        answer: String,
        numeric: Int?,
    ): EvaluationResult {
        val parts = answer.split("/")
        if (parts.size == 2) {
            val numerator = parts[0].toIntOrNull()
            val denominator = parts[1].toIntOrNull()
            if (numerator != null && denominator != null) {
                val expectedNumerator = exercise.visual.selectedParts
                val expectedDenominator = exercise.visual.parts
                if (numerator == expectedDenominator && denominator == expectedNumerator) {
                    return wrong(
                        ErrorDiagnosis.FRACTION_INVERTED,
                        "Has dado la vuelta a la fracción.",
                        "Abajo va el total de partes; arriba, las que se toman.",
                    )
                }
                if (numerator == expectedNumerator + expectedDenominator ||
                    numerator == expectedNumerator - expectedDenominator
                ) {
                    return wrong(
                        ErrorDiagnosis.FRACTION_INVERTED,
                        "Parece que has confundido la raya con una suma o una resta.",
                        "La raya no suma: separa «partes tomadas» de «partes totales».",
                    )
                }
            }
        }
        if (numeric != null && numeric == exercise.visual.selectedParts + exercise.visual.parts) {
            return wrong(
                ErrorDiagnosis.FRACTION_INVERTED,
                "Has juntado las dos partes de la fracción.",
                "La raya de fracción no es una suma.",
            )
        }
        return wrong(
            ErrorDiagnosis.GENERAL_MISMATCH,
            "La fracción no encaja todavía.",
            "Cuenta primero en cuántas partes está cortado el todo.",
        )
    }

    private fun normalize(value: String): String = value.trim()
        .replace(" ", "")
        .replace(",", ".")
        .replace('−', '-')
        .replace('⁄', '/')

    private fun wrong(diagnosis: ErrorDiagnosis, explanation: String, hint: String) =
        EvaluationResult(false, diagnosis, explanation, hint)
}
