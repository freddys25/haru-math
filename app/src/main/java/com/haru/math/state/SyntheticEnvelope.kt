package com.haru.math.state

import kotlin.math.sin

/**
 * Envolvente determinista para el lip-sync cuando el audio aún no está disponible.
 * Convierte el tiempo y la longitud del texto en una amplitud suave y acotada.
 */
object SyntheticEnvelope {
    fun value(elapsedMs: Long, text: String): Float {
        if (text.isBlank()) return 0f
        val syllables = text.count { it.isLetter() }.coerceAtLeast(1).toFloat()
        val phase = elapsedMs.toFloat() / 90f
        val carrier = sin(phase) * 0.5f + 0.5f
        val accent = sin(phase / syllables * 2f) * 0.5f + 0.5f
        return (carrier * 0.75f + accent * 0.25f).coerceIn(0f, 1f)
    }
}
