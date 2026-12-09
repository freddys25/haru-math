package com.haru.math.graphics

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Normalizacion de candidatos "parecidos a digitos" y respaldo geometrico para el cero.
 *
 * Los niños escriben con el dedo y los motores de tinta digital suelen devolver la
 * letra que se parece al numero (O por 0, S por 5, B por 8...). Este objeto se aplica
 * en la frontera del reconocedor, asi que funciona igual con las plantillas locales,
 * con un futuro ML Kit Digital Ink y con el campo de texto.
 */
object DigitRecognizer {

    /** Equivalencias visuales que un niño dibuja y un OCR interpreta como letra. */
    private val lookalikes = mapOf(
        'O' to '0', 'o' to '0',
        'I' to '1', 'l' to '1',
        'Z' to '2', 'z' to '2',
        'E' to '3', '€' to '3',
        'A' to '4', 'H' to '4', '+' to '4',
        'S' to '5', 's' to '5', '$' to '5',
        'b' to '6', 'G' to '6',
        'T' to '7', '/' to '7', '?' to '7',
        'B' to '8', '&' to '8',
        'g' to '9', 'q' to '9', 'P' to '9',
    )

    private fun singleDigitContext(expected: String?): Boolean =
        expected?.length == 1 && expected[0].isDigit()

    /**
     * Convierte el simbolo devuelto por el reconocedor a un digito.
     * Solo se reescriben letras cuando el ejercicio espera un unico digito,
     * para no romper fracciones, negativos ni numeros de varias cifras.
     */
    fun normalize(candidate: String?, expected: String?): String? {
        val raw = candidate?.trim()?.take(8) ?: return null
        if (raw.length == 1) {
            val char = raw[0]
            if (char.isDigit()) return char.toString()
            return if (singleDigitContext(expected)) lookalikes[char]?.toString() else null
        }
        val digits = raw.filter { it.isDigit() }
        return digits.ifBlank { null }
    }

    /** Igual que [normalize], pero para lo que el niño escribe en el campo de texto. */
    fun normalizeTyped(value: String, expected: String?): String {
        if (!singleDigitContext(expected)) return value.take(8)
        return value.take(8).map { char ->
            when {
                char.isDigit() -> char
                else -> lookalikes[char] ?: char
            }
        }.joinToString("")
    }

    /**
     * Deteccion geometrica de respaldo: un trazo cerrado con proporcion de ovalo
     * vertical se acepta como cero aunque el reconocedor principal devuelva vacio.
     */
    fun isClosedOval(strokes: List<List<InkPoint>>): Boolean {
        val points = strokes.flatten().filter {
            it.x.isFinite() && it.y.isFinite() && abs(it.x) < 1e6f && abs(it.y) < 1e6f
        }
        if (points.size < 8) return false

        val minX = points.minOf { it.x }
        val maxX = points.maxOf { it.x }
        val minY = points.minOf { it.y }
        val maxY = points.maxOf { it.y }
        val width = maxX - minX
        val height = maxY - minY
        if (width < 12f || height < 12f) return false

        val aspect = width / height
        if (aspect !in 0.30f..1.45f) return false

        val closure = hypot(points.first().x - points.last().x, points.first().y - points.last().y)
        if (closure > maxOf(width, height) * 0.40f) return false

        val centerX = (minX + maxX) / 2f
        val centerY = (minY + maxY) / 2f
        val occupied = points.map { (it.x < centerX) to (it.y < centerY) }.toSet()
        return occupied.size >= 3
    }
}