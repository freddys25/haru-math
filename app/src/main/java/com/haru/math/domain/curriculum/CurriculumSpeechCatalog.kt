package com.haru.math.domain.curriculum

import com.haru.math.domain.math.CanvasInputMode
import com.haru.math.domain.math.Exercise
import com.haru.math.domain.math.NumberWords
import com.haru.math.domain.math.PedagogicalExercisePayload
import com.haru.math.domain.math.VisualKind
import com.haru.math.domain.tutor.HaruPromptBuilder

/**
 * Catálogo pedagógico de los 50 niveles. Es puro Kotlin: ni Android, ni red.
 * Se engancha en el constructor central de [com.haru.math.domain.math.ExerciseGenerator],
 * así que las 50 ramas de generación y los 1.000 ejercicios existentes no cambian.
 */
class CurriculumSpeechCatalog(
    private val prompts: HaruPromptBuilder = HaruPromptBuilder(),
) {

    fun payload(spec: LevelSpec, exercise: Exercise): PedagogicalExercisePayload {
        val level = spec.levelNumber
        val expected = exercise.expectedResult
        val a = exercise.operands.getOrNull(0) ?: expected.filter { it.isDigit() }.take(1).toIntOrNull() ?: 0
        val b = exercise.operands.getOrNull(1) ?: 0
        val intro = intro(level, exercise, a, b)
        return PedagogicalExercisePayload(
            id = exercise.id,
            levelNumber = level,
            unitId = spec.unitId,
            exerciseIndex = 1,
            nodeType = spec.nodeType.name,
            scaffoldLevel = spec.scaffoldLevel.name,
            visualAidType = spec.visualAidType.name,
            physicalToolHint = toolHint(level),
            expressionDisplay = exercise.prompt,
            expectedAnswer = expected,
            inputMode = inputMode(level, expected),
            objectCountPrimary = exercise.visual.count,
            objectCountSecondary = exercise.visual.groups,
            fractionNumerator = expected.substringBefore('/').toIntOrNull() ?: 0,
            fractionDenominator = expected.substringAfter('/', "1").toIntOrNull() ?: 1,
            introSpeech = intro,
            haruBubbleText = intro,
            stageActionPrompt = stageAction(level, exercise),
            tapNarrationTemplates = (1..9).map { prompts.countAloud(it) },
            strategicTipSpeech = tip(level, a, b, expected),
            celebrationSpeech = prompts.celebration(expected, completed = false),
            defaultEmotion = "EXPLICANDO",
        )
    }

    private fun intro(level: Int, exercise: Exercise, a: Int, b: Int): String {
        val expected = exercise.expectedResult
        val word = NumberWords::word
        return when (level) {
            in 1..5 -> if (expected.length == 1 && expected[0].isDigit()) {
                prompts.digitGuidance(expected[0])
            } else {
                prompts.digitGuidance(expected.firstOrNull { it.isDigit() } ?: '0')
            }
            6 -> prompts.sequenceGuidance(exercise.prompt)
            7 -> "¡Mira! Cuando juntamos diez cubitos, formamos una barra llamada Decena. " +
                "Aquí hay ${word(a)} barras de diez y cero cubitos sueltos. " +
                "Escribe el ${word(a)} en la columna azul y el cero en la verde."
            8 -> "Cuenta primero cuántas barras azules de diez hay a la izquierda, y luego cuántos cubitos verdes " +
                "sueltos hay a la derecha. Escribe ambos números juntos en la pizarra."
            9 -> prompts.labIntro(1)
            10 -> "¡Llegó el cofre de la Unidad 1! Vamos a mezclar conteo, secuencias y decenas con unidades. " +
                "Resuelve cada reto y abre el cofre dorado."
            11 -> "Sumar es juntar grupos para saber cuántos hay en total. Tenemos ${word(a)} manzanas y llegan " +
                "${word(b)} más. Tócalas para juntarlas o usa tus deditos y escribe el total."
            12 -> "Junta estos dos grupos: ${word(a)} más ${word(b)}. Puedes tocar cada objeto para contarlos " +
                "todos juntos y trazar la respuesta."
            13 -> "¡Usa tus dos manos como en el dibujo! Levanta ${word(a)} dedos en una mano y ${word(b)} dedos " +
                "en la otra. ¿Cuántos dedos tienes levantados en total?"
            14 -> "¡Los Amigos del Diez! Tenemos ${word(a)} fichas en la caja de diez espacios. Mira cuántos " +
                "espacios vacíos faltan para llenarla por completo y escribe ese número."
            15 -> if (a <= b) {
                "Calcula cuánto es ${word(a)} más ${word(b)}. Fíjate bien en el resultado: en la suma, " +
                    "el orden no cambia el resultado y muy pronto verás estos mismos números al revés."
            } else {
                "¡Mira! Ahora los números cambiaron de lugar: es ${word(a)} más ${word(b)}. " +
                    "En la suma, el orden no cambia el resultado. ¿Cuánto da?"
            }
            16 -> "Tenemos ${word(a)} más ${word(b)}. Como en la suma podemos cambiar el orden, empieza por el " +
                "número más grande, el ${word(b)}, y súmale solo ${word(a)} más."
            17 -> "¡Ya sabes sumar números grandes! Puedes usar lápiz y papel si quieres. Suma primero los números " +
                "verdes de la derecha y luego los azules de la izquierda."
            18 -> "¡Atención! Al sumar los cubitos de la derecha se juntan diez o más, así que formamos una nueva " +
                "decena que viaja a la columna azul. Usa tu cuaderno para sumar ${word(a)} más ${word(b)}."
            19 -> prompts.labIntro(2)
            20 -> "¡Cofre de la Unidad 2! Vamos a mezclar amigos del diez, sumas en equilibrio y números de dos " +
                "cifras. Tú puedes con todo."
            21 -> "Restar es quitar. Teníamos ${word(a)} estrellas y quitamos ${word(b)}. Toca las estrellas que " +
                "quedan encendidas para contarlas y traza el resultado."
            22 -> "De ${word(a)} manzanas quitamos ${word(b)}. Cuenta cuántas manzanas quedaron en la cesta y " +
                "escribe el número en la pizarra."
            23 -> "¡Cuidado! En la resta el orden sí importa. Empezamos en el ${word(a)} y saltamos ${word(b)} " +
                "pasos hacia la izquierda en la recta numérica. ¿A qué número llegamos?"
            24 -> "Resta números de dos cifras empezando siempre por la derecha. Coloca el número más grande arriba " +
                "en tu cuaderno y quita primero las unidades sueltas."
            25 -> "¡Mira! Al número de arriba no le podemos quitar el de abajo, así que le pedimos prestada una " +
                "barra de diez a su vecino de la izquierda. Usa lápiz y papel para resolver ${word(a)} menos ${word(b)}."
            26 -> "¡Mira la recta numérica! A la derecha del cero están los números normales, y a la izquierda " +
                "están los negativos con su rayita delante. ¿Dónde quedas?"
            27 -> "¡Aquí ves por qué el orden sí importa! Tenemos ${word(a)} menos ${word(b)}. Saltamos desde el " +
                "${word(a)} hasta llegar al cero, y todavía nos faltan pasos hacia la izquierda. " +
                "Usa el botón de menos o dibuja la rayita antes del número."
            28 -> "Sigue los saltos en la recta numérica. Recuerda: positivo salta a la derecha y negativo salta " +
                "a la izquierda. ¿Dónde termina la ficha?"
            29 -> prompts.labIntro(3)
            30 -> "¡Cofre de la Unidad 3! Aquí se esconden restas con llevada, el orden de la resta y números " +
                "negativos. Demuestra que dominas el signo menos."
            31 -> "Mira bien qué significa ${word(a)} por ${word(b)}: el número de la derecha, el ${word(b)}, " +
                "nos dice cuántas veces repetimos el ${word(a)}. Es decir, sumamos ${word(a)} exactamente " +
                "${word(b)} veces. ¿Cuánto da en total?"
            32 -> "Sumar ${word(a)} repetido ${word(b)} veces es exactamente lo mismo que multiplicar ${word(a)} " +
                "por ${word(b)}. Cuenta los grupos y escribe el resultado."
            33 -> "¡Las tablas amigables del dos y del cuatro! Multiplicar por dos es calcular el doble, y " +
                "multiplicar por cuatro es hacer el doble dos veces seguidas. Resuelve ${word(a)} por ${word(b)}."
            34 -> "¡El ocho también es amigo nuestro porque es el doble del cuatro! Para calcular ${word(a)} por " +
                "ocho, puedes duplicar tres veces. ¿Cuánto es ${word(a)} por ${word(b)}?"
            35 -> "¡Las tablas más rápidas del mundo: el cinco y el diez! Todo número por diez termina en cero, " +
                "y por cinco termina siempre en cinco o en cero. Calcula ${word(a)} por ${word(b)}."
            36 -> "Ahora subimos de nivel con las tablas del tres y del seis. Recuerda que el seis es el doble " +
                "del tres. Si quieres, apóyate en tu cuaderno para resolver ${word(a)} por ${word(b)}."
            37 -> "¡Llegamos a los números valientes: el siete y el ocho! Aquí es genial usar lápiz y papel. " +
                "Truco: calcula primero por cinco y súmale los grupos que faltan para resolver ${word(a)} por ${word(b)}."
            38 -> "¡El gran truco de la tabla del nueve! Como nueve es uno menos que diez, multiplica primero por " +
                "diez y réstale una vez el número. Resuelve ${word(a)} por ${word(b)}."
            39 -> prompts.labIntro(4)
            40 -> "¡Cofre de la Unidad 4! Te esperan las tablas intermedias y difíciles. Recuerda los trucos del " +
                "doble, del cinco y del nueve."
            41 -> "Dividir es repartir en partes exactamente iguales sin que sobre nada. Tenemos ${word(a)} " +
                "estrellas para repartir entre ${word(b)} platos. Toca para repartirlas y dime cuántas quedan " +
                "en cada plato."
            42 -> "La división es la operación contraria a multiplicar. Si sabes qué número multiplicado por " +
                "${word(b)} da ${word(a)}, ya tienes la respuesta de ${word(a)} dividido entre ${word(b)}."
            43 -> "¡Divisiones amigables entre dos y entre cinco! Dividir entre dos es buscar la mitad exacta. " +
                "Calcula ${word(a)} dividido entre ${word(b)}."
            44 -> "Usa todo lo que aprendiste en las tablas de multiplicar para resolver ${word(a)} dividido " +
                "entre ${word(b)}. Puedes usar tu cuaderno si lo necesitas."
            45 -> if (exercise.prompt.contains('/')) {
                "¡Mira este nuevo símbolo! La barra en ${a} / ${b} significa exactamente lo mismo que el signo " +
                    "de dividir: repartir ${word(a)} entre ${word(b)}. ¿Cuál es el resultado?"
            } else {
                "Ahora lo ves escrito de forma clásica: ${word(a)} entre ${word(b)}. Ambas formas significan " +
                    "dividir. Escribe el resultado."
            }
            46 -> "¡Domina ambas escrituras! Resuelve la expresión recordando que tanto el signo de división como " +
                "la barra indican repartir en partes iguales."
            47 -> {
                val parts = exercise.visual.parts.coerceAtLeast(2)
                val selected = exercise.visual.selectedParts
                "¡Bienvenido al mundo de las fracciones! Una fracción representa partes iguales de un todo " +
                    "entero. Este pastel está dividido en ${word(parts)} partes iguales y tomamos " +
                    "${word(selected)}. Escribe el $selected arriba de la raya y el $parts abajo."
            }
            48 -> "¡Descubre el puente entre dividir y las fracciones! Toda fracción también es una división " +
                "indicada: mira el dibujo y escribe la fracción equivalente o el resultado en la pizarra."
            49 -> prompts.labIntro(5)
            50 -> "¡Gran graduación! Este cofre reúne las cinco unidades: valor posicional, sumas, restas, " +
                "multiplicaciones y fracciones. ¡Tú puedes con todo!"
            else -> "Mira la pizarra con calma y dibuja tu respuesta. Haru te acompaña."
        }
    }

    private fun stageAction(level: Int, exercise: Exercise): String = when {
        exercise.visual.kind == VisualKind.COUNT_OBJECTS && exercise.visual.count == 0 ->
            "Toca la cesta vacía para descubrir qué significa el cero."
        level == 9 -> "Toca las barras azules de diez, los cubitos sueltos o los botones +10, -10, +1 y -1."
        level == 19 -> "Toca los platillos de la balanza para comparar los dos órdenes de la suma."
        level == 29 -> "Toca la recta o usa los botones -5, -1, +1 y +5 para cruzar el cero."
        level == 39 -> "Toca las filas y columnas y gira la cuadrícula para comparar las multiplicaciones."
        level == 49 -> "Toca las porciones del pastel para pintarlas y escuchar cómo se llama tu fracción."
        else -> when (exercise.visual.kind) {
            VisualKind.COUNT_OBJECTS -> "Toca cada manzana para contarla en voz alta."
            VisualKind.TENS_ONES -> "Toca las barras azules de diez y los cubitos verdes sueltos."
            VisualKind.BLOCKS -> "Toca los bloques y agrúpalos para repartir en partes iguales."
            VisualKind.BALANCE -> "Toca los platillos de la balanza para comparar ambos lados."
            VisualKind.NUMBER_LINE -> "Toca la recta numérica para saltar hacia la derecha o hacia la izquierda."
            VisualKind.GROUP_ROWS -> "Toca los grupos para contarlos uno por uno."
            VisualKind.PIE -> "Toca las porciones del pastel para colorearlas."
        }
    }

    private fun inputMode(level: Int, expected: String): CanvasInputMode = when {
        expected.contains('/') -> CanvasInputMode.FRACTION_SPLIT
        level in 26..30 || level == 50 || expected.startsWith('-') -> CanvasInputMode.SIGNED_NEGATIVE
        expected.length > 1 -> CanvasInputMode.MULTI_DIGIT
        else -> CanvasInputMode.SINGLE_DIGIT
    }

    private fun toolHint(level: Int): String = when (level) {
        in 11..14 -> "Dedos"
        in 17..18, in 24..25, in 36..38, 44, 46 -> "Lápiz y papel"
        else -> "Ninguno"
    }

    private fun tip(level: Int, a: Int, b: Int, expected: String): String {
        val word = NumberWords::word
        return when (level) {
            1 -> "Sigue con tu dedo la línea punteada despacio sin levantar el dedo hasta llegar al final."
            2 -> "Mira tu propia mano: tienes cinco dedos. Si cuentas cada estrella con un dedo, nunca te perderás."
            3 -> "Si la caja está vacía, recuerda que es el cero. Si hay objetos, tócalos uno a uno antes de escribir."
            4 -> "No empieces desde el uno: la fila de arriba ya tiene cinco, así que cuenta cinco, seis..."
            5 -> "Fíjate en la fila de abajo: al nueve solo le falta un espacio para llenar las dos filas de cinco."
            6 -> "Di los números en voz alta como si subieras o bajaras una escalera."
            7 -> "Cada barra azul vale diez. Cuenta cuántas hay y pon un cero a su derecha."
            8 -> "El número de la izquierda cuenta las barras largas; el de la derecha, los cubitos sueltos."
            9 -> "Agrupa diez cubitos sueltos para formar una barra azul antes de contar."
            10 -> "Cuenta despacio cada reto y usa los trucos que ya aprendiste."
            11 -> "Guarda el número ${word(a)} en tu cabeza y levanta ${word(b)} dedos para seguir contando."
            12 -> "Cuenta primero el grupo de la izquierda y sigue sin parar con el de la derecha."
            13 -> "Si una mano tiene los cinco dedos abiertos, solo suma los dedos de la otra mano."
            14 -> "Los espacios vacíos de la caja de diez siempre completan los diez."
            15 -> "Usa el superpoder del orden: ${word(a)} más ${word(b)} y ${word(b)} más ${word(a)} tienen los mismos bloques."
            16 -> "Guarda el ${word(b)} en tu mente y cuenta solo ${word(a)} pasitos hacia adelante."
            17 -> "Empieza por la derecha: suma primero las unidades sueltas y luego las decenas."
            18 -> "Si la columna de la derecha da diez o más, deja solo la cifra de la derecha y lleva el uno."
            19 -> "Cambia los bloques de platillo y comprobarás que el equilibrio no se mueve."
            20 -> "Repasa los amigos del diez antes de abrir el cofre."
            21 -> "Pon ${word(a)} dedos en tu mano y baja ${word(b)}: los que quedan son la respuesta."
            22 -> "Cuenta hacia atrás desde ${word(a)} dando ${word(b)} pasitos hacia abajo."
            23 -> "En la recta, restar siempre significa saltar hacia la izquierda."
            24 -> "Coloca el número más grande arriba y resta primero la columna de la derecha."
            25 -> "Cuando arriba hay menos, pide una decena prestada al de al lado."
            26 -> "Piensa en el cero como el suelo: cada paso a la izquierda baja un escalón."
            27 -> "Cuenta los pasos hasta el cero; los que te sobren quedan a la izquierda con signo menos."
            28 -> "Ubica el número inicial y cuenta los saltos uno a uno según el signo."
            29 -> "Fíjate en la temperatura: cruzar el cero te lleva a los negativos."
            30 -> "Revisa el signo antes de escribir y salta despacio en la recta."
            31 -> "El número de la derecha dice cuántas veces repetimos el de la izquierda."
            32 -> "Cuenta de ${word(a)} en ${word(a)} tocando cada grupo."
            33 -> "Para multiplicar por cuatro, calcula el doble y vuelve a duplicar."
            34 -> "Doble para el dos, doble del doble para el cuatro y otro doble para el ocho."
            35 -> "Si es por diez, ponle un cero al final; si es por cinco, cuenta de cinco en cinco."
            36 -> "Calcula primero por tres y luego súmalo consigo mismo para la tabla del seis."
            37 -> "Multiplica primero por cinco y súmale el doble del número."
            38 -> "Multiplica por diez y réstale una sola vez ese mismo número."
            39 -> "Gira la cuadrícula para ver que filas por columnas y columnas por filas dan lo mismo."
            40 -> "Elige el truco más fácil antes de multiplicar."
            41 -> "Reparte una estrella a cada plato por turnos hasta que no quede ninguna."
            42 -> "Pregúntate: ¿qué número en la tabla del ${word(b)} me da ${word(a)}?"
            43 -> "Si divides entre dos, busca la mitad; si es entre cinco, cuenta de cinco en cinco."
            44 -> "Busca en tu mente qué número multiplicado por ${word(b)} da exactamente ${word(a)}."
            45 -> "No importa el símbolo: siempre divides el primer número entre el segundo."
            46 -> "Lee la expresión en voz alta como ${word(a)} dividido entre ${word(b)} y usa la tabla al revés."
            47 -> "El de abajo cuenta las partes iguales; el de arriba, las que pintaste."
            48 -> "Compara el tamaño coloreado en ambos dibujos: si cubren lo mismo, son equivalentes."
            49 -> "Pinta las porciones y escucha cómo cambia el nombre de la fracción."
            50 -> "Repasa una unidad a la vez y respira: ya sabes todo lo que necesitas."
            else -> "Cuenta despacio y traza con calma. Haru te acompaña."
        }
    }
}
