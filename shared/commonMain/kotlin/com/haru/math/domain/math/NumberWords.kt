package com.haru.math.domain.math

/**
 * Lectura en palabras de los números que aparecen en los laboratorios y en las
 * instrucciones habladas. Se usa para que Haru nunca lea "34" como una cifra fría.
 */
object NumberWords {

    private val UNITS = listOf(
        "cero", "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve",
        "diez", "once", "doce", "trece", "catorce", "quince", "dieciséis", "diecisiete",
        "dieciocho", "diecinueve",
    )

    private val TENS = listOf(
        "", "", "veinte", "treinta", "cuarenta", "cincuenta",
        "sesenta", "setenta", "ochenta", "noventa",
    )

    fun word(value: Int): String {
        val n = kotlin.math.abs(value)
        if (n <= 19) return UNITS[n]
        val tens = n / 10
        val unit = n % 10
        if (n in 20..29 && unit > 0) return "veinti${UNITS[unit]}"
        return if (unit == 0) TENS[tens] else "${TENS[tens]} y ${UNITS[unit]}"
    }

    /** "Tres quintos", "Un medio"... para nombrar las porciones pintadas. */
    fun fraction(numerator: Int, denominator: Int): String {
        val singular = when (denominator) {
            2 -> "medio"
            3 -> "tercio"
            4 -> "cuarto"
            5 -> "quinto"
            6 -> "sexto"
            7 -> "séptimo"
            8 -> "octavo"
            9 -> "noveno"
            10 -> "décimo"
            else -> return "${numerator} de $denominator partes"
        }
        val plural = if (singular.endsWith('o')) "${singular.dropLast(1)}os" else "${singular}s"
        val head = if (numerator == 1) "Un" else word(numerator).replaceFirstChar { it.uppercaseChar() }
        return "$head ${if (numerator == 1) singular else plural}"
    }
}
