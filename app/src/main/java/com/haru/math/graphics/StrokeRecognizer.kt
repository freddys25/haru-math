package com.haru.math.graphics

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class InkPoint(val x: Float, val y: Float)

data class Recognition(val symbol: String?, val confidence: Float)

/**
 * Reconocedor local de dígitos por comparación de plantillas.
 *
 * Es puro Kotlin (sin Android, sin Compose, sin TFLite, sin Google Play Services).
 * El objetivo es interpretar lo que un niño traza sobre la guía, no caligrafía libre.
 * Se puede sustituir por un recognizer TFLite detrás de esta misma API.
 */
class StrokeRecognizer {

    private val samplesPerStroke = 24
    private val templates: Map<Char, List<InkPoint>> = buildTemplates()

    fun recognize(
        strokes: List<List<InkPoint>>,
        allowed: Set<Char> = ('0'..'9').toSet(),
    ): Recognition {
        val points = strokes.flatMap { it }
            .filter { abs(it.x) < 1e6f && abs(it.y) < 1e6f }
        if (points.size < 2) return Recognition(null, 0f)

        val normalized = normalize(resample(points, samplesPerStroke))
        var best: Pair<Char, Float>? = null
        for (digit in allowed) {
            val template = templates[digit] ?: continue
            val direct = meanDistance(normalized, template)
            val reversed = meanDistance(normalized, template.reversed()) + 0.03f
            val score = min(direct, reversed)
            if (best == null || score < best.second) best = digit to score
        }
        val (digit, distance) = best ?: return Recognition(null, 0f)
        val confidence = (1f - distance / 0.42f).coerceIn(0f, 1f)
        return if (confidence < 0.18f) Recognition(null, confidence) else Recognition("$digit", confidence)
    }

    /** Pinta la guía del nombre del número: se usa en FULL_TRACE. */
    fun guideFor(digit: Char): List<InkPoint> = templates[digit]?.map { it } ?: emptyList()

    private fun meanDistance(a: List<InkPoint>, b: List<InkPoint>): Float {
        val size = min(a.size, b.size)
        if (size == 0) return 1f
        var total = 0f
        for (index in 0 until size) {
            total += hypot(a[index].x - b[index].x, a[index].y - b[index].y)
        }
        return total / size
    }

    private fun normalize(points: List<InkPoint>): List<InkPoint> {
        if (points.isEmpty()) return points
        val xs = points.map { it.x }
        val ys = points.map { it.y }
        val minX = xs.min()
        val maxX = xs.max()
        val minY = ys.min()
        val maxY = ys.max()
        val width = max(maxX - minX, 0.001f)
        val height = max(maxY - minY, 0.001f)
        return points.map { InkPoint((it.x - minX) / width, (it.y - minY) / height) }
    }

    private fun resample(points: List<InkPoint>, count: Int): List<InkPoint> {
        if (points.size < 2) return List(count) { points.firstOrNull() ?: InkPoint(0f, 0f) }
        val work = points.toMutableList()
        var length = 0f
        for (index in 1 until work.size) {
            length += hypot(
                work[index].x - work[index - 1].x,
                work[index].y - work[index - 1].y,
            )
        }
        if (length < 0.0001f) return List(count) { work.first() }

        // Remuestreo de distancia constante que SIEMPRE termina en el último punto.
        // Así una guía ya remuestreada vuelve a dar exactamente la misma guía.
        val step = length / (count - 1)
        var accumulated = 0f
        val result = mutableListOf(work.first())
        var index = 1
        while (index < work.size && result.size < count) {
            val segment = hypot(
                work[index].x - work[index - 1].x,
                work[index].y - work[index - 1].y,
            )
            if (accumulated + segment >= step && segment > 0f) {
                val ratio = (step - accumulated) / segment
                val interpolated = InkPoint(
                    work[index - 1].x + (work[index].x - work[index - 1].x) * ratio,
                    work[index - 1].y + (work[index].y - work[index - 1].y) * ratio,
                )
                result.add(interpolated)
                work[index - 1] = interpolated
                accumulated = 0f
            } else {
                accumulated += segment
                index++
            }
        }
        while (result.size < count) result.add(work.last())
        return result
    }

    private fun buildTemplates(): Map<Char, List<InkPoint>> = mapOf(
        '0' to ellipse(0.5f, 0.5f, 0.28f, 0.42f, 24),
        // Nariz corta y trazo superior estrecho: el niño y el recognizer ven un 1, no un 7.
        '1' to pts(0.38f, 0.28f, 0.50f, 0.08f, 0.50f, 0.94f),
        // 2: curvita superior, diagonal descendente y base recta.
        '2' to pts(
            0.08f, 0.24f, 0.22f, 0.10f, 0.46f, 0.05f, 0.70f, 0.10f,
            0.88f, 0.26f, 0.78f, 0.46f, 0.54f, 0.66f, 0.28f, 0.84f,
            0.08f, 0.94f, 0.92f, 0.94f,
        ),
        // 3: dos pancitas a la derecha; la inferior queda algo más amplia.
        '3' to pts(
            0.10f, 0.14f, 0.32f, 0.06f, 0.62f, 0.08f, 0.82f, 0.22f,
            0.66f, 0.42f, 0.46f, 0.49f, 0.72f, 0.52f, 0.88f, 0.70f,
            0.76f, 0.88f, 0.46f, 0.96f, 0.16f, 0.90f, 0.06f, 0.82f,
        ),
        // 4: L abierta arriba con la barra al 62% y una vertical que la cruza.
        '4' to pts(0.70f, 0.06f, 0.10f, 0.62f, 0.92f, 0.62f, 0.70f, 0.06f, 0.70f, 0.96f),
        // 5: techito corto, cuello izquierdo y panza abierta por la izquierda.
        '5' to pts(
            0.86f, 0.08f, 0.20f, 0.08f, 0.16f, 0.46f, 0.48f, 0.42f,
            0.76f, 0.52f, 0.88f, 0.72f, 0.72f, 0.92f, 0.32f, 0.94f,
            0.08f, 0.84f,
        ),
        // 6: bajada curvada desde arriba a la derecha que cierra el bucle inferior.
        '6' to pts(
            0.82f, 0.12f, 0.56f, 0.18f, 0.30f, 0.40f, 0.16f, 0.66f,
            0.20f, 0.84f, 0.42f, 0.96f, 0.70f, 0.90f, 0.84f, 0.72f,
            0.72f, 0.56f, 0.46f, 0.58f, 0.24f, 0.70f,
        ),
        // 7: techo recto y diagonal inclinada, sin barra cruzada.
        '7' to pts(0.08f, 0.10f, 0.92f, 0.10f, 0.60f, 0.50f, 0.34f, 0.94f),
        // 8: dos bucles unidos; el de arriba es un poco menor.
        '8' to ellipse(0.5f, 0.27f, 0.22f, 0.21f, 14) + ellipse(0.5f, 0.73f, 0.28f, 0.24f, 14),
        // 9: círculo cerrado arriba y bajada recta, sin gancho inferior.
        '9' to (ellipse(0.5f, 0.30f, 0.24f, 0.23f, 14) + pts(0.76f, 0.52f, 0.72f, 0.78f, 0.54f, 0.96f)),
    ).mapValues { (_, value) -> resample(normalize(value), samplesPerStroke) }

    private fun pts(vararg coordinates: Float): List<InkPoint> =
        coordinates.toList().chunked(2).map { InkPoint(it[0], it[1]) }

    private fun ellipse(
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        segments: Int,
    ): List<InkPoint> = (0..segments).map { step ->
        val angle = -PI.toFloat() / 2f + 2f * PI.toFloat() * step / segments
        InkPoint(cx + rx * cos(angle), cy + ry * sin(angle))
    }
}
