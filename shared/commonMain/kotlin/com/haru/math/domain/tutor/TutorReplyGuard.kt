package com.haru.math.domain.tutor

import com.haru.math.domain.math.NumberWords

/**
 * Ultima barrera contra spoilers del tutor remoto.
 *
 * La solucion vive en el dominio local. Aunque el proveedor la filtrase, una
 * respuesta con la solucion no puede llegar a la UI mientras el ejercicio siga
 * pendiente: se sustituye por una pista segura y una emocion segura.
 */
object TutorReplyGuard {

    private const val FALLBACK_HINT =
        "Mira la pizarra y cuenta despacio conmigo. Vamos paso a paso."

    /**
     * Devuelve [reply] sin cambios si el ejercicio ya fue aceptado, si no hay
     * solucion local o si el texto no revela la solucion. En caso contrario,
     * responde con una pista segura.
     */
    fun guard(reply: TutorReply, context: TutorContext): TutorReply {
        if (context.respuesta_aceptada) return reply
        val expected = context.resultado_correcto_interno.trim()
        if (expected.isEmpty()) return reply
        if (!containsSolution(reply.text, expected)) return reply
        return reply.copy(
            emotion = HaruEmotion.EMPATIA_SUAVE,
            text = safeHint(context),
        )
    }

    /**
     * Pista apta para el tutor remoto. Se usa `pista_local` salvo que este vacia
     * o que filtre la solucion; en ese caso se aplica una pista generica.
     * No muta [context].
     */
    fun safeHint(context: TutorContext): String {
        val hint = context.pista_local.trim()
        if (hint.isEmpty() || containsSolution(hint, context.resultado_correcto_interno)) {
            return FALLBACK_HINT
        }
        return hint
    }

    /**
     * Detecta la solucion como numero completo o, para enteros del 0 al 99,
     * escrita en palabras con [NumberWords.word].
     */
    fun containsSolution(text: String, expected: String): Boolean {
        val target = expected.trim()
        if (target.isEmpty() || text.isBlank()) return false
        if (containsWholeNumber(text, target)) return true
        val value = target.toIntOrNull() ?: return false
        if (value !in 0..99) return false
        val word = NumberWords.word(value)
        return containsWholeWord(text, word)
    }

    /** Compara numeros completos: "56" no coincide dentro de "156" ni de "560". */
    fun containsWholeNumber(text: String, value: String): Boolean {
        val target = value.trim()
        if (target.isEmpty()) return false
        var start = 0
        while (start <= text.length - target.length) {
            val found = text.indexOf(target, startIndex = start)
            if (found < 0) return false
            val beforeOk = found == 0 || !text[found - 1].isDigit()
            val afterIndex = found + target.length
            val afterOk = afterIndex == text.length || !text[afterIndex].isDigit()
            if (beforeOk && afterOk) return true
            start = found + 1
        }
        return false
    }

    private fun containsWholeWord(text: String, word: String): Boolean {
        if (word.isEmpty()) return false
        var start = 0
        while (start <= text.length - word.length) {
            val found = text.indexOf(word, startIndex = start, ignoreCase = true)
            if (found < 0) return false
            val beforeOk = found == 0 || !text[found - 1].isLetterOrDigit()
            val afterIndex = found + word.length
            val afterOk = afterIndex == text.length || !text[afterIndex].isLetterOrDigit()
            if (beforeOk && afterOk) return true
            start = found + 1
        }
        return false
    }
}
