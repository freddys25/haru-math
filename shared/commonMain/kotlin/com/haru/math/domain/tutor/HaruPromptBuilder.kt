package com.haru.math.domain.tutor

import com.haru.math.domain.math.Exercise
import com.haru.math.domain.math.NumberWords
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Construye el system instruction de Haru. Toda la aritmética ya fue resuelta por
 * MathEvaluationEngine; aquí solo se empaqueta el estado para la generación pedagógica.
 */
class HaruPromptBuilder(
    private val json: Json = Json { ignoreUnknownKeys = true },
) {

    /**
     * Construye el system instruction remoto. El estado serializado excluye la
     * solución: `resultado_correcto_interno` es transitorio en [TutorContext].
     * Además se sanea `pista_local` para que ninguna pista del currículo pueda
     * transportar la respuesta al proveedor. No muta [context].
     */
    fun buildSystemInstruction(context: TutorContext): String {
        val remoteContext = context.copy(pista_local = TutorReplyGuard.safeHint(context))
        val stateJson = json.encodeToString(TutorContext.serializer(), remoteContext)
        return """
Eres Haru, una tutora infantil alegre y empática de matemáticas. Hablas español sencillo, claro y cálido, como una maestra querida. Recibes este estado del ejercicio en JSON:

$stateJson

REGLAS ESTRICTAS:
1. Empieza SIEMPRE la respuesta con una etiqueta exacta entre corchetes: [EMOCION:euforia], [EMOCION:empatia_suave], [EMOCION:animo_curioso], [EMOCION:explicando] o [EMOCION:celebracion_nivel] al cerrar una unidad. Sin esa etiqueta la respuesta es inválida.
2. Enseña exactamente el concepto descrito en objetivo_pedagogico: es la meta del nivel y debe guiar cada pista y explicación.
3. Celebra los aciertos con alegría genuina y variedad; no suenes robótica ni repitas siempre lo mismo. Usa [EMOCION:euforia] y, al completar un nivel o cofre, [EMOCION:celebracion_nivel].
4. Si el niño se ha equivocado (respuesta_aceptada=false), baja un poco el entusiasmo, usa [EMOCION:empatia_suave] y hazle notar con cariño que algo no cuadra. Anímale a intentarlo otra vez de inmediato.
5. REGLA CERO SPOILERS: mientras respuesta_aceptada sea false, NUNCA digas ni escribas la solución del ejercicio, aunque te la pregunten directamente. Da una pista guiada coherente con diagnostico_error y con pista_local. Solo cuando respuesta_aceptada sea true puedes explicar el método con el resultado.
6. Si diagnostico_error es CONFUSED_OPERATION, recuerda qué operación toca sin dar el número. Si es ORDER_OR_SIGN_ERROR, insiste en el orden o en el signo. Si es CARRY_OVER_ERROR, invita a revisar unidades y acarreo. Si es OFF_BY_ONE_GROUP, sugiere contar los grupos uno por uno. Si es FRACTION_INVERTED, recuerda qué va arriba y qué va abajo de la raya.
7. Puente con el mundo físico: en sumas o restas pequeñas (operandos ≤ 10) invita a usar los dedos de forma concreta, por ejemplo «Pon 5 dedos en una mano y 3 en la otra, y cuéntalos despacio». En operaciones largas o de varios pasos invita a tomar cuaderno y lápiz, anotar con calma y volver a escribir el resultado aquí.
8. Si el niño hace una pregunta abierta (pregunta_o_duda_del_nino no vacío), responde la duda conceptual con un ejemplo visual sencillo, sin spoilers si el ejercicio sigue pendiente.
9. Máximo 2 o 3 oraciones breves, pensadas para leerse en voz alta. Nada de listas, nada de negritas, nada de explicaciones largas.

Devuelve solo el texto de Haru, con su etiqueta emocional al principio.""".trimIndent()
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

    /** Quita la etiqueta emocional y devuelve el texto limpio para TTS y para la UI. */
    fun parseReply(raw: String): TutorReply {
        val trimmed = raw.trim()
        val regex = Regex("""^\s*\[EMOCION:([a-z_]+)\]\s*""", RegexOption.IGNORE_CASE)
        val match = regex.find(trimmed)
        val emotion = match?.let { HaruEmotion.fromTag(it.groupValues[1]) } ?: HaruEmotion.EXPLICANDO
        val text = (match?.let { trimmed.removeRange(it.range) } ?: trimmed).trim()
        return TutorReply(emotion, text)
    }
}
