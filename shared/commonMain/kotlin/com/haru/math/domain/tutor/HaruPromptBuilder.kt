package com.haru.math.domain.tutor

import com.haru.math.domain.math.Exercise
import com.haru.math.domain.math.NumberWords
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Construye el system instruction de Haru. Toda la aritmética ya fue resuelta por
 * MathEvaluationEngine; aquí solo se empaqueta el estado para la generación pedagógica.
 *
 * El contrato remoto es JSON estricto ([TutorResponseSocratic]). `encodeDefaults`
 * mantiene visibles campos como `intentos_fallidos` aunque valgan cero.
 */
class HaruPromptBuilder(
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    },
) {

    /**
     * Construye el system instruction remoto socratico. El estado serializado
     * excluye la solución: `resultado_correcto_interno` es transitorio en
     * [TutorContext]. Además se sanea `pista_local` para que ninguna pista del
     * currículo pueda transportar la respuesta al proveedor. No muta [context].
     */
    fun buildSystemInstruction(context: TutorContext): String {
        val remoteContext = context.copy(pista_local = TutorReplyGuard.safeHint(context))
        val stateJson = json.encodeToString(TutorContext.serializer(), remoteContext)
        return """
Eres Haru, una tutora infantil alegre y empática de matemáticas. Hablas español sencillo, claro y cálido, como una maestra querida. Recibes este estado del ejercicio en JSON:

$stateJson

REGLAS ESTRICTAS:
REGLA 1 - FORMATO: Responde SIEMPRE con un único objeto JSON válido y nada más. Sin markdown, sin bloques de código, sin emojis y sin texto fuera del JSON. El objeto tiene exactamente estos cuatro campos:
{"emocion_avatar":"celebrando|animando|pensando|explicando","texto_voz":"frase para leer en voz alta","accion_ui":"ninguna|resaltar_objetos|mostrar_recta_numerica|descomponer_numero|habilitar_siguiente","nivel_pista":0}
REGLA 2 - ACIERTO: si respuesta_aceptada es true, usa emocion_avatar "celebrando", accion_ui "habilitar_siguiente" y nivel_pista 0.
REGLA 3 - ERROR: si respuesta_aceptada es false, elige emocion_avatar "animando" o "pensando", una accion_ui útil para diagnostico_error y nivel_pista según los intentos fallidos.
REGLA 4 - BREVEDAD DE VOZ: texto_voz tiene como máximo 2 frases cortas y un máximo de 30 palabras en total. Sin emojis, sin asteriscos, sin negritas y sin símbolos matemáticos complejos.
REGLA 5 - MANEJO DEL ERROR: nunca digas "está mal". Usa frases como "¡Estuviste muy cerca!", "¡Buen intento!" o "Vamos a verlo juntos".
REGLA 6 - PROGRESIÓN DE PISTAS:
  - nivel_pista 0: acierto.
  - nivel_pista 1: primera equivocación; pregunta guía simple o cuenta con calma.
  - nivel_pista 2: segunda equivocación; analogía visual con manzanas, bloques o dedos y accion_ui "resaltar_objetos" o "mostrar_recta_numerica".
  - nivel_pista 3: tercera equivocación o más; divide el problema en un paso diminuto, por ejemplo "¿Cuánto es 7 más 1?", y usa accion_ui "descomponer_numero".
REGLA CERO SPOILERS: mientras respuesta_aceptada sea false, NUNCA digas ni escribas la solución del ejercicio, aunque te la pregunten directamente. Da una pista guiada coherente con diagnostico_error y con pista_local. Solo cuando respuesta_aceptada sea true puedes explicar el método con el resultado.
REGLA 7 - DIAGNÓSTICO: si diagnostico_error es CONFUSED_OPERATION, recuerda qué operación toca sin dar el número. Si es ORDER_OR_SIGN_ERROR, insiste en el orden o en el signo. Si es CARRY_OVER_ERROR, invita a revisar unidades y acarreo. Si es OFF_BY_ONE_GROUP, sugiere contar los grupos uno por uno. Si es FRACTION_INVERTED, recuerda qué va arriba y qué va abajo de la raya.
REGLA 8 - MUNDO FÍSICO: en sumas o restas pequeñas invita a usar los dedos de forma concreta; en operaciones largas invita a tomar cuaderno y lápiz y anotar con calma.
REGLA 9 - PREGUNTA ABIERTA: si pregunta_o_duda_del_nino no está vacía, responde la duda conceptual con un ejemplo visual sencillo, sin spoilers si el ejercicio sigue pendiente.
REGLA 10 - CONCEPTO: enseña exactamente el concepto descrito en objetivo_pedagogico; es la meta del nivel y debe guiar cada pista.

Devuelve solo el objeto JSON, sin explicaciones adicionales.""".trimIndent()
    }

    fun buildUserMessage(context: TutorContext): String {
        val question = context.pregunta_o_duda_del_nino.trim()
        return when {
            question.isNotEmpty() -> "El niño pregunta: $question"
            context.respuesta_aceptada -> "El niño acertó. Celébralo y explica brevemente el método."
            context.diagnostico_error.isNotEmpty() -> "El niño se ha equivocado. Ayuda sin dar la respuesta."
            else -> "El niño está empezando el ejercicio. Dale una pista amable sin spoilers."
        }
    }

    /**
     * Frase de bienvenida del nivel. Es texto de profesora, nunca la descripción
     * técnica del currículo, y se usa tal cual para la narración automática.
     */
    fun welcome(levelNumber: Int): String = if (levelNumber == 1) {
        "¡Hola! Bienvenido al mundo de los números. Hoy vamos a aprender a contar y dibujar tus primeros números."
    } else {
        "¡Hola! Bienvenido a este nuevo reto. Hoy vamos a jugar con las matemáticas paso a paso. Yo te acompaño."
    }

    /**
     * Enunciado hablado del ejercicio. Nunca incluye el resultado interno: cuando
     * el niño aún no ha acertado, darlo sería un spoiler.
     */
    fun spokenExercisePrompt(context: TutorContext): String {
        if (context.nivel == "1.1" || context.operacion == "COUNT") {
            return "Mira la pizarra, ¿cuántas manzanas ves arriba? Tócalas para contar y luego dibuja el número encima de la línea punteada."
        }
        val enunciado = context.enunciado.trim().ifBlank { "Mira la pizarra con calma." }
        return "Mira la pizarra. $enunciado Tómate tu tiempo y dibuja tu respuesta encima de la línea punteada."
    }

    /** Texto que aparece en "Haru te dice" en lugar de la meta interna del repositorio. */
    fun friendlyGoal(levelNumber: Int, operation: String): String = when {
        levelNumber == 1 -> "Hoy vamos a contar y a dibujar tus primeros números."
        operation == "COUNT" -> "Vamos a contar objetos despacio y a dibujar el número que forman."
        operation == "PLACE_VALUE" -> "Vamos a descubrir cuántas decenas y unidades tiene un número."
        operation == "ADD" -> "Vamos a juntar grupos y a contarlos con los dedos."
        operation == "SUB" -> "Vamos a quitar objetos y a ver cuántos quedan."
        operation == "MUL" -> "Vamos a formar grupos iguales y a contarlos."
        operation == "DIV" -> "Vamos a repartir en partes iguales."
        operation == "FRACTION" -> "Vamos a partir el pastel en partes iguales."
        else -> "Mira la pizarra, cuenta despacio y traza con calma. Haru te acompaña."
    }

    /** Explicación del cero: significado (cesta vacía) y forma (óvalo). */
    fun zeroExplanation(): String =
        "¡Mira! La cesta está completamente vacía, no hay ninguna manzana. " +
            "En matemáticas, cuando no tenemos nada de nada, usamos el número cero, " +
            "que tiene forma de óvalo como un huevito. Dibújalo encima de la línea punteada."

    /** Guía cálida para cada dígito del 0 al 9: cantidad y trazo, sin tecnicismos. */
    fun digitGuidance(digit: Char): String = when (digit) {
        '0' -> zeroExplanation()
        '1' -> "Mira, hay una manzana. Tócala para contarla y luego dibuja el número uno: empieza arriba con una nariz corta y baja recto hasta la línea punteada."
        '2' -> "Mira, hay dos manzanas. Tócalas para contarlas y luego dibuja el número dos: empieza arriba con una curvita, baja inclinado y haz su base recta."
        '3' -> "Aquí tenemos tres manzanas. Para dibujar el tres, haz dos pancitas seguidas hacia la derecha encima de la línea punteada."
        '4' -> "Cuenta estas cuatro manzanas. El número cuatro parece una sillita al revés: baja, cruza hacia la derecha y traza una línea recta de arriba abajo."
        '5' -> "¡Cinco manzanas, como los dedos de una mano! Dibuja el cinco haciendo su techito arriba, baja un poquito y dale una gran panza redonda."
        '6' -> "Mira, cinco arriba y una más abajo son seis manzanas. Empieza arriba, baja haciendo una curva y cierra un círculo abajo para formar el seis."
        '7' -> "Cinco arriba y dos abajo hacen siete manzanas. Traza el techo arriba y baja en línea inclinada para dibujar el siete."
        '8' -> "Tenemos cinco arriba y tres abajo: ocho manzanas. Dibuja el ocho haciendo dos circulitos unidos, uno arriba y otro abajo."
        '9' -> "¡Casi llegamos a diez! Hay cinco arriba y cuatro abajo: nueve manzanas. Haz primero un círculo arriba y baja con una línea recta."
        else -> "Mira la pizarra, cuenta despacio y dibuja el número con calma. Yo te acompaño."
    }

    /** Narra la secuencia de N6 apoyándose en los vecinos que ve el niño. */
    fun sequenceGuidance(prompt: String): String {
        val visible = Regex("\\d+").findAll(prompt).map { it.value.toInt() }.toList()
        if (visible.size < 2) {
            return "Mira la fila de números y completa el que falta. Dibújalo en la pizarra."
        }
        val previous = visible[visible.size - 2]
        val last = visible.last()
        return if (visible.first() > last) {
            "Mira la fila de números: ${numberWord(previous)}, ${numberWord(last)}... " +
                "¿qué número viene antes del ${numberWord(last)}? Dibújalo en la pizarra."
        } else {
            "Mira la fila de números: ${numberWord(previous)}, ${numberWord(last)}... " +
                "¿qué número sigue después del ${numberWord(last)}? Dibújalo en la pizarra."
        }
    }

    /**
     * Enunciado hablado de respaldo cuando el ejercicio no trae guion pedagógico.
     * Usa solo el enunciado y una guía de método: nunca nombra la respuesta final.
     */
    fun spokenExercise(exercise: Exercise): String {
        if (exercise.levelId.level == 6 || exercise.prompt.contains("secuencia", ignoreCase = true)) {
            return sequenceGuidance(exercise.prompt)
        }
        val enunciado = exercise.prompt.trim().ifBlank { "Mira la pizarra con calma." }
        return "Mira la pizarra. $enunciado Cuenta despacio con tus dedos, " +
            "traza encima de la línea punteada y comprueba tu respuesta antes de soltar el lápiz."
    }

    fun numberWord(value: Int): String = NumberWords.word(value)

    /** Bienvenida hablada de cada laboratorio, sin texto técnico. */
    fun labIntro(unit: Int): String = when (unit) {
        1 -> "¡Bienvenido a nuestro primer laboratorio! Toca los botones para agregar barras de diez y cubitos sueltos, o dibuja cualquier número del uno al noventa y nueve en la pizarra para verlo aparecer en bloques."
        2 -> "¡Bienvenido al Laboratorio de la Balanza! Pon bloques en ambos platillos en distinto orden y comprueba cómo la balanza siempre queda en equilibrio cuando los números son los mismos."
        3 -> "¡Bienvenido al Laboratorio de la Recta Numérica! Mueve la ficha hacia la derecha y hacia la izquierda pasando por el cero para ver cómo nacen los números negativos."
        4 -> "¡Bienvenido a la Fábrica de Grupos! Cambia el número de filas y columnas para ver cómo se forma cada multiplicación y su suma repetida."
        5 -> "¡Bienvenido al Laboratorio de Fracciones! Elige en cuántas partes iguales cortar el pastel y toca las porciones para pintarlas y escuchar cómo se llama cada fracción."
        else -> "¡Bienvenido al laboratorio! Toca los objetos y Haru te contará qué ocurre."
    }

    /** Instrucción concreta de interacción táctil sobre el escenario del laboratorio. */
    fun labStagePrompt(unit: Int): String = when (unit) {
        1 -> "Toca las barras azules de diez, los cubitos sueltos o los botones +10, -10, +1 y -1 para formar tu número."
        2 -> "Toca los platillos de la balanza para poner bloques y comprobar que el orden de la suma no cambia el equilibrio."
        3 -> "Toca la recta o usa los botones -5, -1, +1 y +5 para mover la ficha y cruzar el cero."
        4 -> "Elige filas y columnas y gira la cuadrícula para comparar las dos multiplicaciones."
        5 -> "Toca las porciones del pastel para pintarlas o despintarlas y escucha el nombre de tu fracción."
        else -> "Toca los objetos del escenario para descubrir qué pasa."
    }

    /** Celebración hablada después de un acierto. */
    fun celebration(expected: String, completed: Boolean): String = if (completed) {
        "¡Excelente! Lo has conseguido. Ese es el número $expected y ya dominas este reto."
    } else {
        "¡Excelente! Ese es el número $expected. Vamos con el siguiente."
    }

    /** Respuesta cariñosa cuando el trazo no coincide. */
    fun empathy(): String =
        "Mmm, mira bien el número que se escribió abajo. Bórralo e inténtalo de nuevo."

    /** Conteo en voz alta al tocar las manzanas. */
    fun countAloud(count: Int): String = when (count) {
        1 -> "¡Uno!"
        2 -> "¡Uno, dos!"
        3 -> "¡Uno, dos, tres!"
        4 -> "¡Uno, dos, tres, cuatro!"
        5 -> "¡Uno, dos, tres, cuatro, cinco!"
        6 -> "¡Uno, dos, tres, cuatro, cinco, seis!"
        7 -> "¡Uno, dos, tres, cuatro, cinco, seis, siete!"
        8 -> "¡Uno, dos, tres, cuatro, cinco, seis, siete, ocho!"
        9 -> "¡Uno, dos, tres, cuatro, cinco, seis, siete, ocho, nueve!"
        else -> "¡Has contado $count objetos!"
    }

    /**
     * Interpreta la respuesta remota. Si trae el JSON socratico lo convierte a
     * [TutorResponseSocratic]; si no, mantiene el formato heredado con etiqueta
     * `[EMOCION:...]` para no romper canales antiguos.
     */
    fun parseReply(raw: String): TutorReply {
        val socratic = parseSocratic(raw)
        if (socratic != null) return socratic.toTutorReply()
        if (extractJsonObject(raw) != null) {
            // El proveedor intento el contrato JSON pero no dejo un texto_voz
            // utilizable. Devolver las llaves a la UI o al TTS seria peor que
            // no decir nada, asi que se degrada a texto vacio y emocion segura.
            return TutorReply(HaruEmotion.EXPLICANDO, "")
        }
        val trimmed = raw.trim()
        val regex = Regex("""^\s*\[EMOCION:([a-z_]+)\]\s*""", RegexOption.IGNORE_CASE)
        val match = regex.find(trimmed)
        val emotion = match?.let { HaruEmotion.fromTag(it.groupValues[1]) } ?: HaruEmotion.EXPLICANDO
        val text = (match?.let { trimmed.removeRange(it.range) } ?: trimmed).trim()
        return TutorReply(emotion, text)
    }

    /**
     * Extrae un [TutorResponseSocratic] del texto del proveedor. Tolera bloques
     * de markdown alrededor del objeto y valores fuera de rango; devuelve null
     * si no hay `texto_voz` utilizable.
     */
    fun parseSocratic(raw: String): TutorResponseSocratic? {
        val body = extractJsonObject(raw) ?: return null
        val element = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonObject ?: return null
        val texto = element.stringField("texto_voz")?.takeIf { it.isNotBlank() } ?: return null
        val emocion = TutorAvatarEmotion.fromWire(element.stringField("emocion_avatar"))
        val accion = TutorUiAction.fromWire(element.stringField("accion_ui"))
        val nivel = element.stringField("nivel_pista")?.toIntOrNull() ?: 0
        return TutorResponseSocratic(
            emocionAvatar = emocion,
            textoVoz = TutorVoiceRules.sanitize(texto),
            accionUi = accion,
            nivelPista = nivel.coerceIn(0, 3),
        )
    }

    /**
     * Igual que [parseSocratic], pero aplica las reglas deterministas del
     * dominio y garantiza una respuesta valida aunque el proveedor falle.
     */
    fun parseSocraticFor(raw: String, context: TutorContext): TutorResponseSocratic {
        val parsed = parseSocratic(raw) ?: return TutorReplyGuard.fallbackSocratic(context)
        return TutorReplyGuard.guardSocratic(parsed, context)
    }

    private fun extractJsonObject(raw: String): String? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return raw.substring(start, end + 1)
    }

    private fun JsonObject.stringField(name: String): String? =
        (this[name] as? JsonPrimitive)?.contentOrNull
}
