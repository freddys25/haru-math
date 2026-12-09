package com.haru.math.domain.tutor

/**
 * Reglas de voz del tutor socratico.
 *
 * `texto_voz` se lee en voz alta a un menor: debe ser breve, sin emojis y sin
 * markdown. Estas funciones son puras y multiplataforma, y se aplican tanto a la
 * respuesta del proveedor como a la pista de respaldo local.
 */
object TutorVoiceRules {

    const val MAX_WORDS = 30
    const val MAX_SENTENCES = 2

    private val sentenceEnd = Regex("""[.!?]+(?=\s|$)""")
    private val whitespace = Regex("""\s+""")
    private val markdownChars = Regex("""[`*_#>~|\[\]]""")

    /** Limpia markdown, emojis y exceso de longitud, preservando el sentido. */
    fun sanitize(raw: String): String {
        if (raw.isBlank()) return ""
        var text = raw.replace('\u00A0', ' ')
        text = markdownChars.replace(text, " ")
        text = text.filterNot { isEmoji(it) }
        text = whitespace.replace(text, " ").trim()
        text = limitSentences(text, MAX_SENTENCES)
        text = limitWords(text, MAX_WORDS)
        return text.trim()
    }

    fun wordCount(text: String): Int =
        text.split(whitespace).count { it.isNotBlank() }

    fun sentenceCount(text: String): Int {
        if (text.isBlank()) return 0
        return sentenceEnd.findAll(text).count().coerceAtLeast(1)
    }

    fun containsEmoji(text: String): Boolean = text.any { isEmoji(it) }

    /** Verdadero si el texto respeta brevedad y limpieza sin recortes pendientes. */
    fun isCompliant(text: String): Boolean =
        text.isNotBlank() &&
            !containsEmoji(text) &&
            !markdownChars.containsMatchIn(text) &&
            wordCount(text) <= MAX_WORDS &&
            sentenceCount(text) <= MAX_SENTENCES

    private fun limitSentences(text: String, max: Int): String {
        val matches = sentenceEnd.findAll(text).toList()
        if (matches.size <= max) return text
        val cut = matches[max - 1].range.last + 1
        return text.substring(0, cut).trim()
    }

    private fun limitWords(text: String, max: Int): String {
        val words = text.split(whitespace).filter { it.isNotBlank() }
        if (words.size <= max) return text
        val joined = words.take(max).joinToString(" ")
        val last = joined.lastOrNull()
        return if (last == '.' || last == '!' || last == '?') joined else "$joined."
    }

    /**
     * Descarta unidades UTF-16 sustitutas (la mitad de un emoji fuera del plano
     * basico) y los rangos simbolicos que el proveedor suele colar.
     */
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
