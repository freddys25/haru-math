package com.haru.math.domain.tutor

import com.haru.math.domain.math.NumberWords

/**
 * Ultima barrera contra spoilers del tutor remoto.
 *
 * La solucion vive en el dominio local. Aunque el proveedor la filtrase, una
 * respuesta con la solucion no puede llegar a la UI mientras el ejercicio siga
 * pendiente: se sustituye por una pista segura y una emocion segura.
 *
 * La deteccion combina tres capas deterministas:
 * 1. Numero exacto (cifras) o escrito en palabras.
 * 2. Frases que revelan la respuesta de forma explicita.
 * 3. Similaridad de Levenshtein para variaciones y respuestas textuales.
 */
object TutorReplyGuard {

    /**
     * Umbral de similaridad para considerar que un fragmento de la voz revela la
     * respuesta. Se mantiene alto para no degradar pistas legitimas: por debajo
     * del umbral el texto se conserva.
     */
    const val MIN_SIMILARITY: Double = 0.80

    private const val MAX_FUZZY_TOKENS = 4

    private const val FALLBACK_HINT =
        "Mira la pizarra y cuenta despacio conmigo. Vamos paso a paso."

    private const val CELEBRATION_FALLBACK =
        "Excelente, lo lograste. Vamos con el siguiente."

    private val integerPattern = Regex("""-?\d+""")
    private val fractionPattern = Regex("""(-?\d+)\s*/\s*(\d+)""")
    private val nonReadable = Regex("""[^a-z0-9]+""")
    private val multiSpace = Regex(""" +""")

    /**
     * Declaraciones que anuncian la respuesta. Se comparan sobre el texto
     * normalizado (minusculas, sin acentos y con espacios colapsados).
     */
    private val revealKeywords = listOf(
        "la respuesta es",
        "el resultado es",
        "la solucion es",
        "la respuesta correcta",
        "te doy la respuesta",
        "te revelo",
        "spoiler",
    )

    /**
     * Formas escritas del denominador de una fraccion. El numerador se resuelve
     * con [NumberWords].
     */
    private val denominatorWords = mapOf(
        2 to setOf("medio", "medios", "mitad"),
        3 to setOf("tercio", "tercios"),
        4 to setOf("cuarto", "cuartos"),
        5 to setOf("quinto", "quintos"),
        6 to setOf("sexto", "sextos"),
        7 to setOf("septimo", "septimos"),
        8 to setOf("octavo", "octavos"),
        9 to setOf("noveno", "novenos"),
        10 to setOf("decimo", "decimos"),
    )

    /**
     * Devuelve [reply] sin cambios si el ejercicio ya fue aceptado, si no hay
     * solucion local o si el texto no revela la solucion. En caso contrario,
     * responde con una pista segura.
     */
    fun guard(reply: TutorReply, context: TutorContext): TutorReply {
        if (context.respuesta_aceptada) return reply
        val expected = context.resultado_correcto_interno.trim()
        if (expected.isEmpty()) return reply
        if (!revealsSolution(reply.text, expected)) return reply
        return reply.copy(
            emotion = HaruEmotion.EMPATIA_SUAVE,
            text = safeHint(context),
            socratic = reply.socratic?.let {
                it.copy(
                    emocionAvatar = TutorAvatarEmotion.ANIMANDO,
                    textoVoz = safeHint(context),
                )
            },
        )
    }

    /**
     * Filtro anti-spoilers sobre el contrato estructurado. Limpia la voz y, si
     * el texto revela [expected], lo sustituye por una pista generica segura.
     *
     * La emocion de reemplazo es `TutorAvatarEmotion.ANIMANDO`, cuyo valor de
     * cable (`animando`) corresponde a la emocion interna
     * [HaruEmotion.EMPATIA_SUAVE]. El contrato no admite `empatia_suave` como
     * `emocion_avatar`; usar ese literal produciria un valor invalido.
     *
     * Esta variante no conoce `pista_local`; la sobrecarga con [TutorContext]
     * es la que aplica la pista aprobada del ejercicio.
     */
    fun sanitize(reply: TutorResponseSocratic, expected: String): TutorResponseSocratic =
        sanitize(reply, expected, FALLBACK_HINT)

    /** Variante con pista explicita: conserva el texto de reemplazo recibido. */
    fun sanitize(
        reply: TutorResponseSocratic,
        expected: String,
        hint: String,
    ): TutorResponseSocratic {
        val clean = reply.copy(textoVoz = TutorVoiceRules.sanitize(reply.textoVoz))
        if (expected.isBlank() || !revealsSolution(clean.textoVoz, expected)) return clean
        val safe = TutorVoiceRules.sanitize(hint).ifBlank { FALLBACK_HINT }
        return clean.copy(
            emocionAvatar = TutorAvatarEmotion.ANIMANDO,
            textoVoz = safe,
        )
    }

    /**
     * Filtro con contexto real: usa la `pista_local` aprobada, respeta el acierto
     * y degrada un texto vacio a una pista segura.
     */
    fun sanitize(reply: TutorResponseSocratic, context: TutorContext): TutorResponseSocratic {
        val clean = reply.copy(textoVoz = TutorVoiceRules.sanitize(reply.textoVoz))
        if (context.respuesta_aceptada) return clean
        val expected = context.resultado_correcto_interno.trim()
        val leaked = expected.isNotEmpty() && revealsSolution(clean.textoVoz, expected)
        if (!leaked && clean.textoVoz.isNotBlank()) return clean
        return clean.copy(
            emocionAvatar = TutorAvatarEmotion.ANIMANDO,
            textoVoz = TutorVoiceRules.sanitize(safeHint(context)),
            accionUi = if (clean.accionUi == TutorUiAction.HABILITAR_SIGUIENTE) {
                TutorUiAction.RESALTAR_OBJETOS
            } else {
                clean.accionUi
            },
        )
    }

    /**
     * Aplica las reglas socraticas de forma determinista sobre la respuesta
     * remota: limpia la voz, deriva el andamiaje de los intentos fallidos y
     * bloquea cualquier spoiler. Gana siempre sobre lo que proponga el modelo.
     *
     * Delega en [sanitize] para que el filtro anti-spoilers sea unico; la
     * aplicacion repetida es idempotente.
     */
    fun guardSocratic(
        reply: TutorResponseSocratic,
        context: TutorContext,
    ): TutorResponseSocratic {
        val clean = sanitize(reply, context)
        if (context.respuesta_aceptada) {
            return clean.copy(
                emocionAvatar = TutorAvatarEmotion.CELEBRANDO,
                accionUi = TutorUiAction.HABILITAR_SIGUIENTE,
                nivelPista = 0,
                textoVoz = clean.textoVoz.ifBlank { CELEBRATION_FALLBACK },
            )
        }

        val level = hintLevel(context)
        var guarded = clean.copy(nivelPista = level)
        if (guarded.emocionAvatar == TutorAvatarEmotion.CELEBRANDO) {
            guarded = guarded.copy(emocionAvatar = TutorAvatarEmotion.ANIMANDO)
        }
        if (guarded.accionUi == TutorUiAction.HABILITAR_SIGUIENTE) {
            guarded = guarded.copy(accionUi = TutorUiAction.RESALTAR_OBJETOS)
        }

        val expected = context.resultado_correcto_interno.trim()
        if (expected.isNotEmpty() && revealsSolution(guarded.textoVoz, expected)) {
            guarded = guarded.copy(
                emocionAvatar = TutorAvatarEmotion.ANIMANDO,
                textoVoz = TutorVoiceRules.sanitize(safeHint(context)),
            )
        }
        if (guarded.textoVoz.isBlank()) {
            guarded = guarded.copy(textoVoz = TutorVoiceRules.sanitize(safeHint(context)))
        }
        return guarded
    }

    /** Nivel de pista segun las equivocaciones acumuladas antes de esta respuesta. */
    fun hintLevel(context: TutorContext): Int =
        (context.intentos_fallidos + 1).coerceIn(1, 3)

    /** Accion de interfaz coherente con el nivel de andamiaje. */
    fun actionForHint(level: Int): TutorUiAction = when (level.coerceIn(1, 3)) {
        1 -> TutorUiAction.NINGUNA
        2 -> TutorUiAction.RESALTAR_OBJETOS
        else -> TutorUiAction.DESCOMPONER_NUMERO
    }

    /** Respuesta socratica de respaldo cuando el proveedor no devuelve nada usable. */
    fun fallbackSocratic(context: TutorContext): TutorResponseSocratic {
        if (context.respuesta_aceptada) {
            return TutorResponseSocratic(
                emocionAvatar = TutorAvatarEmotion.CELEBRANDO,
                textoVoz = CELEBRATION_FALLBACK,
                accionUi = TutorUiAction.HABILITAR_SIGUIENTE,
                nivelPista = 0,
            )
        }
        val level = hintLevel(context)
        return TutorResponseSocratic(
            emocionAvatar = TutorAvatarEmotion.ANIMANDO,
            textoVoz = TutorVoiceRules.sanitize(safeHint(context)),
            accionUi = actionForHint(level),
            nivelPista = level,
        )
    }

    /**
     * Pista apta para el tutor remoto. Se usa `pista_local` salvo que este vacia
     * o que filtre la solucion; en ese caso se aplica una pista generica.
     * No muta [context].
     */
    fun safeHint(context: TutorContext): String {
        val hint = context.pista_local.trim()
        if (hint.isEmpty() || revealsSolution(hint, context.resultado_correcto_interno)) {
            return FALLBACK_HINT
        }
        return hint
    }

    /**
     * Verdadero si [text] revela [expected]: numero exacto, palabra numerica,
     * frase reveladora, fraccion escrita o variante fuzzy.
     */
    fun revealsSolution(text: String, expected: String): Boolean {
        val target = expected.trim()
        if (target.isEmpty() || text.isBlank()) return false
        if (containsSolution(text, target)) return true
        if (containsRevealKeyword(text)) return true
        if (containsFraction(text, target)) return true
        return fuzzyContains(text, target)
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
        if (integerPattern.findAll(text).any { it.value.toIntOrNull() == value }) return true
        if (value !in 0..99) return false
        val word = normalize(NumberWords.word(value))
        return containsWholeWord(normalize(text), word)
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

    /** Similaridad de Levenshtein normalizada en el rango 0.0..1.0. */
    fun similarity(left: String, right: String): Double {
        val a = normalize(left)
        val b = normalize(right)
        if (a.isEmpty() && b.isEmpty()) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val max = maxOf(a.length, b.length)
        return 1.0 - levenshtein(a, b).toDouble() / max
    }

    /** Distancia de edicion entre dos cadenas normalizadas. */
    fun levenshtein(left: String, right: String): Int {
        if (left == right) return 0
        if (left.isEmpty()) return right.length
        if (right.isEmpty()) return left.length
        var previous = IntArray(right.length + 1) { it }
        var current = IntArray(right.length + 1)
        for (i in 1..left.length) {
            current[0] = i
            for (j in 1..right.length) {
                val cost = if (left[i - 1] == right[j - 1]) 0 else 1
                current[j] = minOf(
                    current[j - 1] + 1,
                    previous[j] + 1,
                    previous[j - 1] + cost,
                )
            }
            val swap = previous
            previous = current
            current = swap
        }
        return previous[right.length]
    }

    /** Variante fuzzy: alguna ventana de palabras del texto se parece al objetivo. */
    fun fuzzyContains(text: String, expected: String): Boolean {
        val target = normalize(expected).split(multiSpace).filter { it.isNotBlank() }
        if (target.isEmpty() || target.size > MAX_FUZZY_TOKENS) return false
        val tokens = normalize(text).split(multiSpace).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return false
        val targetText = target.joinToString(" ")
        val minSize = (target.size - 1).coerceAtLeast(1)
        val maxSize = (target.size + 1).coerceAtMost(tokens.size)
        for (size in minSize..maxSize) {
            for (start in 0..(tokens.size - size)) {
                val candidate = tokens.subList(start, start + size).joinToString(" ")
                if (similarity(candidate, targetText) >= MIN_SIMILARITY) return true
            }
        }
        return false
    }

    private fun containsRevealKeyword(text: String): Boolean {
        val normalized = normalize(text)
        return revealKeywords.any { keyword -> normalized.contains(keyword) }
    }

    private fun containsFraction(text: String, expected: String): Boolean {
        val match = fractionPattern.matchEntire(expected) ?: return false
        val numerator = match.groupValues[1].trimStart('+', '-').toIntOrNull() ?: return false
        val denominator = match.groupValues[2].toIntOrNull() ?: return false
        val numeric = fractionPattern.findAll(text).any {
            it.groupValues[1].trimStart('+', '-').toIntOrNull() == numerator &&
                it.groupValues[2].toIntOrNull() == denominator
        }
        if (numeric) return true
        val normalized = normalize(text)
        val numeratorWords = numeratorWords(numerator)
        val denominatorWords = denominatorWords[denominator] ?: return false
        val hasNumerator = numeratorWords.any { word -> containsWholeWord(normalized, word) }
        val hasDenominator = denominatorWords.any { word -> containsWholeWord(normalized, word) }
        return hasNumerator && hasDenominator
    }

    private fun numeratorWords(value: Int): Set<String> = when (value) {
        1 -> setOf("un", "uno", "una")
        else -> setOf(normalize(NumberWords.word(value)))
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

    /** Minusculas, sin acentos y sin signos, para comparar sin ruido. */
    private fun normalize(text: String): String {
        val folded = buildString(text.length) {
            text.lowercase().forEach { char ->
                append(
                    when (char) {
                        'á', 'à', 'ä', 'â' -> 'a'
                        'é', 'è', 'ë', 'ê' -> 'e'
                        'í', 'ì', 'ï', 'î' -> 'i'
                        'ó', 'ò', 'ö', 'ô' -> 'o'
                        'ú', 'ù', 'ü', 'û' -> 'u'
                        'ñ' -> 'n'
                        else -> char
                    },
                )
            }
        }
        return multiSpace.replace(nonReadable.replace(folded, " "), " ").trim()
    }
}
