package com.haru.math.graphics

/**
 * Trazo agrupado recibido de la pizarra (simple, numerador, denominador).
 */
data class InkSubmission(
    val single: List<List<InkPoint>> = emptyList(),
    val numerator: List<List<InkPoint>> = emptyList(),
    val denominator: List<List<InkPoint>> = emptyList(),
)