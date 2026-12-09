package com.haru.math.server

/**
 * Reglas de voz del contrato socratico en el BFF.
 *
 * El servidor no comparte codigo con `:shared` para no arrastrar Compose al
 * backend; esta copia minima se mantiene cubierta por
 * `TutorJsonSchemaTest` y debe evolucionar junto a `TutorVoiceRules`.
 */
object SocraticText {

    const val MAX_VOICE_WORDS = 30
    const val MAX_VOICE_SENTENCES = 2
    const val CELEBRATION_TEXT = "Excelente, lo lograste. Vamos con el siguiente."

    val AVATAR_EMOTIONS = setOf("celebrando", "animando", "pensando", "explicando")
    val UI_ACTIONS = setOf(
        "ninguna",
        "resaltar_objetos",
        "mostrar_recta_numerica",
        "descomponer_numero",
        "habilitar_siguiente",
    )

    private val sentenceEnd = Regex("""[.!?]+(?=\s|$)""")
    private val whitespace = Regex("""\s+""")
    private val markdownChars = Regex("""[`*_#>~|\[\]]""")

    fun sanitizeVoice(raw: String): String {
        if (raw.isBlank()) return ""
        var text = raw.replace('\u00A0', ' ')
        text = markdownChars.replace(text, " ")
        text = text.filterNot { isEmoji(it) }
        text = whitespace.replace(text, " ").trim()
        text = limitSentences(text, MAX_VOICE_SENTENCES)
        text = limitWords(text, MAX_VOICE_WORDS)
        return text.trim()
    }

    fun wordCount(text: String): Int = text.split(whitespace).count { it.isNotBlank() }

    fun sentenceCount(text: String): Int {
        if (text.isBlank()) return 0
        return sentenceEnd.findAll(text).count().coerceAtLeast(1)
    }

    fun containsEmoji(text: String): Boolean = text.any { isEmoji(it) }

    fun isCompliant(text: String): Boolean =
        text.isNotBlank() &&
            !containsEmoji(text) &&
            !markdownChars.containsMatchIn(text) &&
            wordCount(text) <= MAX_VOICE_WORDS &&
            sentenceCount(text) <= MAX_VOICE_SENTENCES

    private fun limitSentences(text: String, max: Int): String {
        val matches = sentenceEnd.findAll(text).toList()
        if (matches.size <= max) return text
        return text.substring(0, matches[max - 1].range.last + 1).trim()
    }

    private fun limitWords(text: String, max: Int): String {
        val words = text.split(whitespace).filter { it.isNotBlank() }
        if (words.size <= max) return text
        val joined = words.take(max).joinToString(" ")
        val last = joined.lastOrNull()
        return if (last == '.' || last == '!' || last == '?') joined else "$joined."
    }

    private fun isEmoji(char: Char): Boolean {
        val code = char.code
        return code in 0xD800..0xDFFF ||
            code == 0xFE0F || code == 0x200D || code == 0x20E3 ||
            code in 0x00A9..0x00AE ||
            code in 0x203C..0x2049 ||
            code in 0x2122..0x2139 ||
            code in 0x2190..0x21FF ||
            code == 0x24C2 ||
            code in 0x25AA..0x25FE ||
            code in 0x2600..0x27BF ||
            code in 0x2934..0x2935 ||
            code in 0x2B00..0x2BFF ||
            code == 0x3030 || code == 0x303D ||
            code in 0x3297..0x3299
    }
}
