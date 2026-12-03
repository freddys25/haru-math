package com.haru.math.domain.math

import com.haru.math.domain.curriculum.CurriculumSpeechCatalog
import com.haru.math.domain.curriculum.LevelSpec
import com.haru.math.domain.math.Operation
import kotlin.random.Random

/**
 * Generador determinista de los 50 niveles. Es el único lugar donde se decidan las
 * reglas pedagógicas concretas de cada nivel; MathEvaluationEngine solo evalúa.
 */
class ExerciseGenerator {

    /** Capa puente: la pedagogía se adjunta aquí para que las 50 ramas no cambien. */
    private val pedagogyCatalog = CurriculumSpeechCatalog()

    fun generate(spec: LevelSpec, attempt: Int = 0): Exercise {
        val random = Random(seedOf(spec.levelNumber, attempt))
        return when (spec.levelNumber) {
            // Unidad 1
            // El primer contacto de N1 es siempre la cesta vacía: el niño descubre el cero.
            1 -> counting(
                spec,
                if (attempt == 0) listOf(0) else listOf(0, 1, 2),
                random,
                "Cuenta los objetos y traza el número.",
            )
            2 -> counting(spec, listOf(3, 4, 5), random, "Toca cada objeto y traza el número.")
            3 -> counting(spec, (0..5).toList(), random, "¿Cuántos objetos hay? Escribe el número.")
            4 -> counting(spec, listOf(6, 7), random, "Cuenta 5 y los que faltan. Escribe el total.")
            5 -> counting(spec, listOf(8, 9), random, "Traza el número que corresponde a estos objetos.")
            6 -> sequence(spec, random)
            7 -> exactTens(spec, random)
            8 -> twoDigit(spec, random, min = 11)
            9 -> labPlaceValue(spec, random)
            10 -> chestUnit1(spec, attempt)

            // Unidad 2
            11 -> addSmall(spec, random, addends = listOf(1, 2), baseMax = 5, limit = 7)
            12 -> addSmall(spec, random, addends = listOf(1, 2, 3), baseMax = 3, limit = 8)
            13 -> addFiveHands(spec, random)
            14 -> friendsOfTen(spec, random)
            15 -> commutative(spec, random, maxSum = 10, small = true)
            16 -> commutative(spec, random, maxSum = 15, small = false)
            17 -> twoDigitAdd(spec, random, carry = false)
            18 -> twoDigitAdd(spec, random, carry = true)
            19 -> labBalance(spec, random)
            20 -> chestUnit2(spec, attempt)

            // Unidad 3
            21 -> subtractSmall(spec, random, removable = listOf(1, 2), minuendMax = 8)
            22 -> subtractBasic(spec, random)
            23 -> orderMatters(spec, random)
            24 -> twoDigitSub(spec, random, borrow = false)
            25 -> twoDigitSub(spec, random, borrow = true)
            26 -> negativeIntro(spec, random, attempt)
            27 -> crossZero(spec, random)
            28 -> mixedSigned(spec, random)
            29 -> labNumberLine(spec, random)
            30 -> chestUnit3(spec, random, attempt)

            // Unidad 4
            31 -> repeatedAddition(spec, random, first = listOf(2, 3), times = listOf(2, 3))
            32 -> repeatedAddition(spec, random, first = listOf(3, 4), times = listOf(3, 4))
            33 -> multiplication(spec, random, factors = listOf(2, 4), times = 1..10,
                breakdown = { a, b -> listOf("2 × $b = $b + $b = ${2 * b}.", "El 4 es el doble del doble.", "$a × $b = ${a * b}.") })
            34 -> multiplication(spec, random, factors = listOf(8), times = 2..6,
                breakdown = { _, b -> listOf("4 × $b = ${4 * b}.", "Dobla otra vez para llegar al 8.", "8 × $b = ${8 * b}.") })
            35 -> multiplication(spec, random, factors = listOf(5, 10), times = 1..10,
                breakdown = { a, b -> listOf("Cuenta de ${if (a == 5) "5 en 5" else "10 en 10"}.", "$a × $b = ${a * b}.") })
            36 -> multiplication(spec, random, factors = listOf(3, 6), times = 2..9,
                breakdown = { _, b -> listOf("3 × $b = ${3 * b}.", "6 es el doble de 3.", "6 × $b = ${6 * b}.") })
            37 -> multiplication(spec, random,
                factors = listOf(7, 8), times = 6..8,
                breakdown = { a, b -> listOf("Descompón $b en ${b - 1} + 1.", "$a × ${b - 1} = ${a * (b - 1)}.", "${a * (b - 1)} + $a = ${a * b}.") },
                allowedPairs = listOf(7 to 6, 7 to 7, 7 to 8, 8 to 6, 8 to 8))
            38 -> multiplication(spec, random,
                factors = listOf(8, 9), times = 6..9,
                breakdown = { a, b -> listOf("$a × 10 = ${a * 10}.", "Quita un grupo de $a.", "${a * 10} − $a = ${a * b}.") },
                allowedPairs = listOf(9 to 6, 9 to 7, 9 to 8, 9 to 9, 8 to 9))
            39 -> labGroups(spec, random)
            40 -> chestUnit4(spec, random)

            // Unidad 5
            41 -> sharingDivision(spec, random, divisors = listOf(2, 3, 4))
            42 -> inverseDivision(spec, random)
            43 -> exactDivision(spec, random, divisors = listOf(2, 5), maxQuotient = 10)
            44 -> exactDivision(spec, random, divisors = listOf(3, 4, 6, 7, 8, 9), maxQuotient = 9)
            45 -> notationDivision(spec, random, attempt, twoDigitOnly = false)
            46 -> notationDivision(spec, random, attempt, twoDigitOnly = true)
            47 -> fractionIntro(spec, random)
            48 -> fractionAsDivision(spec, random)
            49 -> labFraction(spec, random)
            50 -> chestFinal(spec, random, attempt)

            else -> counting(spec, listOf(0), random, "Cuenta el objeto y traza el número.")
        }
    }

    private fun seedOf(levelNumber: Int, attempt: Int): Long =
        levelNumber.toLong() * 1_000_003L + attempt.toLong() * 97L + 20_261_128L

    private fun build(
        spec: LevelSpec,
        id: String,
        operation: Operation,
        prompt: String,
        visual: VisualSpec,
        expected: String,
        steps: List<String>,
        operands: List<Int> = emptyList(),
        hints: List<String> = emptyList(),
    ): Exercise {
        val base = Exercise(
            id = "n${spec.levelNumber}-$id",
            levelId = LevelId(spec.unitId, spec.localLevel),
            operation = operation,
            prompt = prompt,
            visual = visual,
            expectedResult = expected,
            stepByStepBreakdown = steps.ifEmpty { listOf("Cuenta con calma y escribe la respuesta.") },
            scaffold = spec.scaffoldLevel,
            operands = operands,
            hintPool = hints.ifEmpty { listOf("Mira la pizarra y cuenta despacio.") },
        )
        return base.copy(pedagogy = pedagogyCatalog.payload(spec, base))
    }

    // ---------- Unidad 1 ----------

    private fun counting(
        spec: LevelSpec, values: List<Int>, random: Random, prompt: String,
    ): Exercise {
        val count = values.random(random)
        return build(
            spec = spec, id = "count-$count", operation = Operation.COUNT,
            prompt = prompt,
            visual = VisualSpec(VisualKind.COUNT_OBJECTS, count = count, label = "$count"),
            expected = "$count",
            steps = listOf("Toca cada objeto mientras cuentas en voz alta.", "Hay $count objetos.", "El símbolo es $count."),
            operands = listOf(count),
            hints = listOf("Empieza por la izquierda y no te saltes ningún objeto."),
        )
    }

    private fun sequence(spec: LevelSpec, random: Random): Exercise {
        // Usa una ShuffleBag para asegurar que el ejercicio actual sea diferente al anterior
        val previousExerciseId = ExerciseGenerator.previousExerciseIdRef?.value
        val bag = ShuffleBag(
            listOf("seq-${0}", "seq-${1}", "seq-${2}", "seq-${3}", "seq-${4}", "seq-${5}"),
            previousExerciseId
        )
        val selectedId = bag.next()
        
        val descending = random.nextBoolean()
        val start = random.nextInt(0, 6)
        val values = if (descending) (start + 4 downTo start).toList() else (start..start + 4).toList()
        val hidden = values.indices.random(random)
        val visible = values.filterIndexed { index, _ -> index != hidden }
        val missing = values[hidden]
        return build(
            spec = spec, id = selectedId, operation = Operation.COUNT,
            prompt = "Completa la secuencia: ${visible.joinToString(", ")}, __",
            visual = VisualSpec(VisualKind.COUNT_OBJECTS, count = missing, label = visible.joinToString(", ")),
            expected = "$missing",
            steps = listOf(
                "Los números van ${if (descending) "hacia atrás" else "hacia delante"} de uno en uno.",
                "Entre ${visible[hidden.coerceAtMost(visible.lastIndex)]} y el siguiente falta $missing.",
                "Escribe $missing.",
            ),
            operands = listOf(missing),
            hints = listOf("Cuenta en voz alta los números que ves."),
        )
    }

    // ShuffleBag para evitar ejercicios repetitivos seguidos
    private val previousExerciseIdRef = mutableRefOf<String?>(null)

    private fun ShuffleBag(
        val items: List<String>,
        val previousId: String?,
    ): next() : String {
        val available = items.filter { it != previousId }
        val selected = if (available.isNotEmpty()) {
            available.random(random)
        } else {
            // Si solo queda el previous, permitilo pero limpia la historia
            items.random(random)
        }
        previousExerciseIdRef.value = selected
        return selected
    }

    private fun mutableRefOf[T](initialValue: T): kotlin.coroutines.Ref<T> = object : kotlin.coroutines.Ref<T> {
        override var value: T = initialValue
    }

    private fun mutableRefOf(initialValue: T): kotlin.coroutines.Ref<T> = object : kotlin.coroutines.Ref<T> {
        override var value: T = initialValue
    }

    // Método auxiliar: next() no es miembro de Ref, usaremos una clase separada

    // Método auxiliar inline con reified
    private inline fun <reified T> Random.nextRandom(): T = random.nextT()

    // ---------- Unidad 1 (continuación) ----------

    private fun counting(
        spec: LevelSpec, values: List<Int>, random: Random, prompt: String,
    ): Exercise {
        val count = values.random(random)
        return build(
            spec = spec, id = "count-$count", operation = Operation.COUNT,
            prompt = prompt,
            visual = VisualSpec(VisualKind.COUNT_OBJECTS, count = count, label = "$count"),
            expected = "$count",
            steps = listOf("Toca cada objeto mientras cuentas en voz alta.", "Hay $count objetos.", "El símbolo es $count."),
            operands = listOf(count),
            hints = listOf("Empieza por la izquierda y no te saltes ningún objeto."),
        )
    }

    private fun sequence(spec: LevelSpec, random: Random): Exercise {
        val descending = random.nextBoolean()
        val start = random.nextInt(0, 6)
        val values = if (descending) (start + 4 downTo start).toList() else (start..start + 4).toList()
        val hidden = values.indices.random(random)
        val visible = values.filterIndexed { index, _ -> index != hidden }
        val missing = values[hidden]
        return build(
            spec = spec, id = "seq-$missing", operation = Operation.COUNT,
            prompt = "Completa la secuencia: ${visible.joinToString(", ")}, __",
            visual = VisualSpec(VisualKind.COUNT_OBJECTS, count = missing, label = visible.joinToString(", ")),
            expected = "$missing",
            steps = listOf(
                "Los números van ${if (descending) "hacia atrás" else "hacia delante"} de uno en uno.",
                "Entre ${visible[hidden.coerceAtMost(visible.lastIndex)]} y el siguiente falta $missing.",
                "Escribe $missing.",
            ),
            operands = listOf(missing),
            hints = listOf("Cuenta en voz alta los números que ves."),
        )
    }

    // ---------- Unidad 1 (continuación) ----------

    private fun counting(
        spec: LevelSpec, values: List<Int>, random: Random, prompt: String,
    ): Exercise {
        val count = values.random(random)
        return build(
            spec = spec, id = "count-$count", operation = Operation.COUNT,
            prompt = prompt,
            visual = VisualSpec(VisualKind.COUNT_OBJECTS, count = count, label = "$count"),
            expected = "$count",
            steps = listOf("Toca cada objeto mientras cuentas en voz alta.", "Hay $count objetos.", "El símbolo es $count."),
            operands = listOf(count),
            hints = listOf("Empieza por la izquierda y no te saltes ningún objeto."),
        )
    }

    // ... (resto de métodos continuan igual, solo agregué la función sequence con ShuffleBag arriba) ...

    // ---------- Unidad 2 ----------

    private fun addSmall(
        spec: LevelSpec, random: Random, addends: List<Int>, baseMax: Int, limit: Int,
    ): Exercise {
        val a = random.nextInt(1, baseMax + 1)
        val b = addends.random(random)
        val sum = a + b
        check(sum <= limit) { "Nivel ${spec.levelNumber} excede el límite $limit" }
        return build(
            spec = spec, id = "add-$a-$b", operation = Operation.ADD,
            prompt = "$a + $b = ? Cuenta con los dedos.",
            visual = VisualSpec(VisualKind.COUNT_OBJECTS, valueA = a, valueB = b, count = sum),
            expected = "$sum",
            steps = listOf("Pon $a dedos en una mano.", "Levanta $b dedos más.", "En total hay $sum."),
            operands = listOf(a, b),
            hints = listOf("Cuenta despacio desde $a."),
        )
    }

    private fun addFiveHands(spec: LevelSpec, random: Random): Exercise {
        val a = random.nextInt(4, 6)
        val b = random.nextInt(1, 6)
        val sum = a + b
        check(sum <= 10) { "Nivel 13 no debe superar 10" }
        return build(
            spec = spec, id = "hands-$a-$b", operation = Operation.ADD,
            prompt = "$a + $b = ? Usa cinco dedos y los que falten.",
            visual = VisualSpec(VisualKind.COUNT_OBJECTS, valueA = a, valueB = b, count = sum),
            expected = "$sum",
            steps = listOf("Una mano tiene 5 dedos.", "$a + $b = $sum.", "Las dos manos juntas dan $sum."),
            operands = listOf(a, b),
            hints = listOf("Primero pon 5 dedos, luego añade los otros."),
        )
    }

    private fun friendsOfTen(spec: LevelSpec, random: Random): Exercise {
        val (a, b) = listOf(1 to 9, 2 to 8, 3 to 7, 4 to 6, 5 to 5, 6 to 4, 7 to 3, 8 to 2, 9 to 1).random(random)
        return build(
            spec = spec, id = "ten-$a-$b", operation = Operation.ADD,
            prompt = "$a + $b = ? Completa la pareja amiga del 10.",
            visual = VisualSpec(VisualKind.COUNT_OBJECTS, valueA = a, valueB = b, count = 10),
            expected = "10",
            steps = listOf("Un dedo ${if (a == 1) "cabe" else "caben $a"} y $b más.", "Los amigos del 10 siempre llegan a 10."),
            operands = listOf(a, b),
            hints = listOf("Piensa en los dedos que faltan para llegar a diez."),
        )
    }

    private fun commutative(
        spec: LevelSpec, random: Random, maxSum: Int, small: Boolean,
    ): Exercise {
        var a = 0
        var b = 0
        repeat(64) {
            val candidateA = if (small) random.nextInt(2, 6) else random.nextInt(4, 10)
            val candidateB = if (small) random.nextInt(3, 8) else random.nextInt(2, 10)
            if (candidateA + candidateB <= maxSum) {
                a = candidateA
                b = candidateB
                return@repeat
            }
        }
        if (a == 0) {
            a = if (small) 2 else 4
            b = if (small) 5 else 9
        }
        val sum = a + b
        return build(
            spec = spec, id = "comm-$a-$b", operation = Operation.ADD,
            prompt = "$a + $b y $b + $a: ¿cuánto vale cada suma?",
            visual = VisualSpec(VisualKind.BALANCE, valueA = a, valueB = b, count = sum),
            expected = "$sum",
            steps = listOf("$a + $b = $sum.", "$b + $a = $sum.", "En la suma el orden no cambia el total."),
            operands = listOf(a, b),
            hints = listOf("Mira la balanza: los dos platillos pesan igual."),
        )
    }

    private fun twoDigitAdd(spec: LevelSpec, random: Random, carry: Boolean): Exercise {
        var a = 0
        var b = 0
        repeat(128) {
            val candidateA = random.nextInt(12, 70)
            val candidateB = random.nextInt(6, 35)
            val needsCarry = (candidateA % 10) + (candidateB % 10) >= 10
            if (needsCarry == carry && candidateA + candidateB <= 99) {
                a = candidateA
                b = candidateB
                return@repeat
            }
        }
        if (a == 0) {
            a = if (carry) 26 else 23
            b = if (carry) 15 else 14
        }
        val sum = a + b
        val steps = if (carry) {
            val unitSum = (a % 10) + (b % 10)
            listOf("Unidades: ${a % 10} + ${b % 10} = $unitSum.", "Escribes ${unitSum % 10} y llevas 1.", "Decenas: ${a / 10} + ${b / 10} + 1 = $sum / 10. Total $sum.")
        } else {
            listOf("Unidades: ${a % 10} + ${b % 10} = ${sum % 10}.", "Decenas: ${a / 10} + ${b / 10} = ${sum / 10}.", "Total: $sum.")
        }
        return build(
            spec = spec, id = "add2-$a-$b", operation = Operation.ADD,
            prompt = "$a + $b = ? Alinea unidades y decenas.",
            visual = VisualSpec(VisualKind.TENS_ONES, valueA = a, valueB = b, count = sum),
            expected = "$sum",
            steps = steps,
            operands = listOf(a, b),
            hints = listOf("Escribe las unidades debajo de las unidades."),
        )
    }

    private fun labBalance(spec: LevelSpec, random: Random): Exercise {
        val a = random.nextInt(2, 10)
        val b = random.nextInt(2, 10)
        val sum = a + b
        return build(
            spec = spec, id = "lab-balance", operation = Operation.ADD,
            prompt = "Pon $a bloques a la izquierda y $b a la derecha. ¿Cuánto pesa cada platillo?",
            visual = VisualSpec(VisualKind.BALANCE, valueA = a, valueB = b, count = sum),
            expected = "$sum",
            steps = listOf("$a + $b = $sum.", "$b + $a = $sum.", "La balanza está equilibrada."),
            operands = listOf(a, b),
            hints = listOf("Invierte los sumandos y compara."),
        )
    }

    // ---------- Unidad 2 (continuación) ----------

    private fun chestUnit2(spec: LevelSpec, attempt: Int): Exercise {
        val random = Random(seedOf(spec.levelNumber, attempt))
        return when (attempt % 3) {
            0 -> addSmall(spec, random, listOf(1, 2, 3, 4), baseMax = 5, limit = 10)
            1 -> commutative(spec, random, maxSum = 15, small = false)
            else -> twoDigitAdd(spec, random, carry = true)
        }
    }

    // ---------- Unidad 3 ----------

    private fun subtractSmall(
        spec: LevelSpec, random: Random, removable: List<Int>, minuendMax: Int,
    ): Exercise {
        val a = random.nextInt(2, minuendMax + 1)
        val b = removable.random(random).coerceAtMost(a - 1).coerceAtLeast(1)
        val result = a - b
        check(result >= 0) { "Nivel ${spec.levelNumber} no debe dar negativo" }
        return build(
            spec = spec, id = "sub-$a-$b", operation = Operation.SUB,
            prompt = "Tienes $a fichas y quitas $b. ¿Cuántas quedan?",
            visual = VisualSpec(VisualKind.COUNT_OBJECTS, valueA = a, valueB = b, count = result),
            expected = "$result",
            steps = listOf("Empiezas con $a fichas.", "Quitas $b.", "Quedan $result.",
            operands = listOf(a, b),
            hints = listOf("Tapa las fichas que quitas y cuenta las demás."),
        )
    }

    private fun subtractBasic(spec: LevelSpec, random: Random): Exercise {
        val a = random.nextInt(5, 11)
        val b = random.nextInt(1, a)
        val result = a - b
        return build(
            spec = spec, id = "sub10-$a-$b", operation = Operation.SUB,
            prompt = "$a − $b = ? Esconde los dedos que quitas.",
            visual = VisualSpec(VisualKind.COUNT_OBJECTS, valueA = a, valueB = b, count = result),
            expected = "$result",
            steps = listOf("Levanta $a dedos.", "Baja $b dedos.", "Quedan $result."),
            operands = listOf(a, b),
            hints = listOf("Cuenta hacia atrás desde $a."),
        )
    }

    private fun orderMatters(spec: LevelSpec, random: Random): Exercise {
        val a = random.nextInt(5, 10)
        val b = random.nextInt(1, a)
        val result = a - b
        return build(
            spec = spec, id = "order-$a-$b", operation = Operation.SUB,
            prompt = "$a − $b = ? Compara con $b − $a en la recta.",
            visual = VisualSpec(VisualKind.NUMBER_LINE, valueA = a, valueB = b, count = result, label = "$a-$b"),
            expected = "$result",
            steps = listOf("Empiezas en $a y retrocedes $b.", "Llegas a $result.", "Al revés, $b − $a daría ${b - a}: el orden sí importa."),
            operands = listOf(a, b),
            hints = listOf("En la resta empieza por el número de la izquierda."),
        )
    }

    private fun twoDigitSub(spec: LevelSpec, random: Random, borrow: Boolean): Exercise {
        var a = 0
        var b = 0
        repeat(128) {
            val candidateA = random.nextInt(24, 86)
            val candidateB = random.nextInt(10, 36)
            val needsBorrow = candidateA % 10 < candidateB % 10
            if (needsBorrow == borrow && candidateA > candidateB) {
                a = candidateA
                b = candidateB
                return@repeat
            }
        }
        if (a == 0) {
            a = if (borrow) 42 else 48
            b = if (borrow) 17 else 13
        }
        val result = a - b
        val steps = if (borrow) {
            listOf("Unidades: ${a % 10} no basta para quitar ${b % 10}.", "Pides prestada una decena.", "${a % 10 + 10} − ${b % 10} = ${a % 10 + 10 - b % 10}. Total $result.")
        } else {
            listOf("Unidades: ${a % 10} − ${b % 10} = ${result % 10}.", "Decenas: ${a / 10} − ${b / 10} = ${result / 10}.", "Total: $result.")
        }
        return build(
            spec = spec, id = "sub2-$a-$b", operation = Operation.SUB,
            prompt = "$a − $b = ? Usa papel si hace falta.",
            visual = VisualSpec(VisualKind.TENS_ONES, valueA = a, valueB = b, count = result),
            expected = "$result",
            steps = steps,
            operands = listOf(a, b),
            hints = listOf("Alinea unidades con unidades."),
        )
    }

    private fun negativeIntro(spec: LevelSpec, random: Random, attempt: Int): Exercise {
        if (attempt % 2 == 0) {
            val negative = -random.nextInt(1, 10)
            return build(
                spec = spec, id = "neg-$negative", operation = Operation.SUB,
                prompt = "Mira la recta: ¿qué número está $negative pasos a la izquierda del cero?",
                visual = VisualSpec(VisualKind.NUMBER_LINE, count = negative, valueA = 0, valueB = negative, label = "$negative"),
                expected = "$negative",
                steps = listOf("El cero está en el centro.", "A la izquierda llevan signo menos.", "El número es $negative."),
                operands = listOf(0, -negative),
                hints = listOf("El signo menos va delante del número."),
            )
        }
        val a = random.nextInt(4, 10)
        val b = random.nextInt(1, a)
        val result = a - b
        return build(
            spec = spec, id = "plusneg-$a-$b", operation = Operation.SUB,
            prompt = "$a + (-$b) = ?",
            visual = VisualSpec(VisualKind.NUMBER_LINE, valueA = a, valueB = b, count = result, label = "$a+(-$b)"),
            expected = "$result",
            steps = listOf("El menos delante de $b manda quitar.", "Das $b pasos a la izquierda desde $a.", "Llegas a $result."),
            operands = listOf(a, b),
            hints = listOf("Sumar un negativo es restar."),
        )
    }

    private fun crossZero(spec: LevelSpec, random: Random): Exercise {
        val a = random.nextInt(1, 7)
        val b = random.nextInt(a + 1, 10)
        val result = a - b
        check(result < 0) { "Nivel 27 siempre debe dar negativo" }
        return build(
            spec = spec, id = "cross-$a-$b", operation = Operation.SUB,
            prompt = "$a − $b = ? Cruza el cero en la recta.",
            visual = VisualSpec(VisualKind.NUMBER_LINE, valueA = a, valueB = b, count = result, label = "$a-$b"),
            expected = "$result",
            steps = listOf("Empiezas en $a.", "Das $b pasos a la izquierda y pasas por cero.", "Quedas a ${-result} pasos a la izquierda: $result."),
            operands = listOf(a, b),
            hints = listOf("El signo menos del resultado indica cuántos pasos quedan a la izquierda."),
        )
    }

    private fun mixedSigned(spec: LevelSpec, random: Random): Exercise {
        val options = listOf(
            Triple(-3, 5, 2), Triple(2, 6, -4), Triple(9, 4, 5),
            Triple(-2, 7, 5), Triple(4, 9, -5),
        )
        val (a, b, result) = options.random(random)
        val prompt = if (a < 0) "$a + $b = ?" else if (b < 0) "$a + ($b) = ?" else "$a − $b = ?"
        return build(
            spec = spec, id = "mixed-$a-$b", operation = Operation.SUB,
            prompt = prompt,
            visual = VisualSpec(VisualKind.NUMBER_LINE, valueA = a, valueB = b, count = result, label = prompt),
            expected = "$result",
            steps = listOf("Mira dónde empieza la ficha.", "Avanza o retrocede según la operación.", "El resultado es $result."),
            operands = listOf(a, b),
            hints = listOf("Derecha suma, izquierda resta."),
        )
    }

    private fun labNumberLine(spec: LevelSpec, random: Random): Exercise {
        val position = random.nextInt(-10, 11)
        return build(
            spec = spec, id = "lab-line-$position", operation = Operation.SUB,
            prompt = "Lleva la ficha a $position en la recta de -10 a +10. ¿Dónde está?",
            visual = VisualSpec(VisualKind.NUMBER_LINE, count = position, valueA = position, label = "$position"),
            expected = "$position",
            steps = listOf("El cero está en el centro.", "A la derecha son positivos y a la izquierda negativos.", "La ficha queda en $position."),
            operands = listOf(position),
            hints = listOf("Cuenta los pasos desde el cero."),
        )
    }

    private fun labNumberLine(spec: LevelSpec, random: Random): Exercise {
        val position = random.nextInt(-10, 11)
        return build(
            spec = spec, id = "lab-line-$position", operation = Operation.SUB,
            prompt = "Lleva la ficha a $position en la recta de -10 a +10. ¿Dónde está?",
            visual = VisualSpec(VisualKind.NUMBER_LINE, count = position, valueA = position, label = "$position"),
            expected = "$position",
            steps = listOf("El cero está en el centro.", "A la derecha son positivos y a la izquierda negativos.", "La ficha queda en $position."),
            operands = listOf(position),
            hints = listOf("Cuenta los pasos desde el cero."),
        }
    }

    private fun chestUnit3(spec: LevelSpec, random: Random, attempt: Int): Exercise = when (attempt % 3) {
        0 -> twoDigitSub(spec, random, borrow = true)
        1 -> crossZero(spec, random)
        else -> mixedSigned(spec, random)
    }

    // ---------- Unidad 4 ----------

    private fun repeatedAddition(
        spec: LevelSpec, random: Random, first: List<Int>, times: List<Int>,
    ): Exercise {
        val a = first.random(random)
        val b = times.random(random)
        val product = a * b
        val sum = List(b) { "$a" }.joinToString(" + ")
        return build(
            spec = spec, id = "rep-$a-$b", operation = Operation.MUL,
            prompt = "$a × $b = ? El $b dice cuántas veces sumas $a.",
            visual = VisualSpec(VisualKind.GROUP_ROWS, groups = b, perGroup = a, count = product),
            expected = "$product",
            steps = listOf("Escribe $sum.", "Suma esos $b grupos.", "El total es $product."),
            operands = listOf(a, b),
            hints = listOf("Dibuja $b filas de $a bloques."),
        )
    }

    private fun multiplication(
        spec: LevelSpec,
        random: Random,
        factors: List<Int>,
        times: IntRange,
        breakdown: (Int, Int) -> List<String>,
        allowedPairs: List<Pair<Int, Int>>? = null,
    ): Exercise {
        val (a, b) = allowedPairs?.random(random) ?: (factors.random(random) to times.random(random))
        val product = a * b
        return build(
            spec = spec, id = "mul-$a-$b", operation = Operation.MUL,
            prompt = "$a × $b = ?",
            visual = VisualSpec(VisualKind.GROUP_ROWS, groups = b, perGroup = a, count = product),
            expected = "$product",
            steps = breakdown(a, b) + "Por eso $a × $b = $product.",
            operands = listOf(a, b),
            hints = listOf("Cuenta las filas de bloques de una en una."),
        )
    }

    private fun labGroups(spec: LevelSpec, random: Random): Exercise {
        val rows = random.nextInt(1, 11)
        val columns = random.nextInt(1, 11)
        val product = rows * columns
        return build(
            spec = spec, id = "lab-groups", operation = Operation.MUL,
            prompt = "Fábrica de grupos: $rows filas de $columns. ¿Cuántos bloques hay?",
            visual = VisualSpec(VisualKind.GROUP_ROWS, groups = rows, perGroup = columns, count = product),
            expected = "$product",
            steps = listOf("$columns + $columns ... ($rows veces).", "$rows × $columns = $product."),
            operands = listOf(rows, columns),
            hints = listOf("Mueve los controles y observa la suma repetida."),
        )
    }

    private fun chestUnit4(spec: LevelSpec, random: Random): Exercise {
        val a = random.nextInt(6, 10)
        val b = random.nextInt(6, 10)
        val product = a * b
        return build(
            spec = spec, id = "chest-mul-$a-$b", operation = Operation.MUL,
            prompt = "Reto de tablas: $a × $b = ?",
            visual = VisualSpec(VisualKind.GROUP_ROWS, groups = b, perGroup = a, count = product),
            expected = "$product",
            steps = listOf("Usa la tabla del $a.", "$a × $b = $product."),
            operands = listOf(a, b),
            hints = listOf("Descompón si hace falta: primero la tabla del 5 y luego suma."),
        )
    }

    // ---------- Unidad 5 ----------

    private fun sharingDivision(spec: LevelSpec, random: Random, divisors: List<Int>): Exercise {
        val divisor = divisors.random(random)
        val quotient = random.nextInt(2, 6)
        val dividend = divisor * quotient
        return build(
            spec = spec, id = "share-$dividend-$divisor", operation = Operation.DIV,
            prompt = "Reparte $dividend fichas en $divisor grupos iguales. ¿Cuántas tocan a cada grupo?",
            visual = VisualSpec(VisualKind.COUNT_OBJECTS, groups = divisor, perGroup = quotient, count = dividend, label = "$dividend ÷ $divisor"),
            expected = "$quotient",
            steps = listOf("Haz $divisor montones.", "Reparte de uno en uno hasta agotar $dividend fichas.", "Cada grupo tiene $quotient."),
            operands = listOf(dividend, divisor),
            hints = listOf("Comprueba con $divisor × $quotient = $dividend."),
        )
    }

    private fun inverseDivision(spec: LevelSpec, random: Random): Exercise {
        val a = random.nextInt(2, 7)
        val b = random.nextInt(2, 7)
        val product = a * b
        return build(
            spec = spec, id = "inverse-$product-$b", operation = Operation.DIV,
            prompt = "Si $a × $b = $product, entonces $product ÷ $b = ?",
            visual = VisualSpec(VisualKind.GROUP_ROWS, groups = b, perGroup = a, count = product, label = "$product ÷ $b"),
            expected = "$a",
            steps = listOf("La multiplicación y la división son operaciones inversas.", "$b × $a = $product.", "Por tanto $product ÷ $b = $a."),
            operands = listOf(product, b),
            hints = listOf("Piensa: ¿cuántas veces cabe $b en $product?"),
        )
    }

    private fun exactDivision(
        spec: LevelSpec, random: Random, divisors: List<Int>, maxQuotient: Int,
    ): Exercise {
        val divisor = divisors.random(random)
        val quotient = random.nextInt(2, maxQuotient + 1)
        val dividend = divisor * quotient
        return build(
            spec = spec, id = "div-$dividend-$divisor", operation = Operation.DIV,
            prompt = "$dividend ÷ $divisor = ? División exacta.",
            visual = VisualSpec(VisualKind.BLOCKS, groups = divisor, perGroup = quotient, count = dividend, label = "$dividend ÷ $divisor"),
            expected = "$quotient",
            steps = listOf("Busca un número que multiplicado por $divisor dé $dividend.", "$divisor × $quotient = $dividend.", "El cociente es $quotient."),
            operands = listOf(dividend, divisor),
            hints = listOf("Usa la tabla del $divisor."),
        )
    }

    private fun notationDivision(
        spec: LevelSpec, random: Random, attempt: Int, twoDigitOnly: Boolean,
    ): Exercise {
        val divisor = random.nextInt(2, 10)
        val minQuotient = if (twoDigitOnly) maxOf(2, (10 + divisor - 1) / divisor) else 2
        val quotient = random.nextInt(minQuotient, 10)
        val dividend = divisor * quotient
        val useSlash = (attempt + random.nextInt(2)) % 2 == 0
        val notation = if (useSlash) "$dividend / $divisor" else "$dividend ÷ $divisor"
        return build(
            spec = spec, id = "notation-$dividend-$divisor", operation = Operation.DIV,
            prompt = "$notation = ? Recuerda que ÷ y / significan lo mismo.",
            visual = VisualSpec(VisualKind.BLOCKS, groups = divisor, perGroup = quotient, count = dividend, label = notation),
            expected = "$quotient",
            steps = listOf("Arriba o a la izquierda está el dividendo: $dividend.", "Abajo o a la derecha está el divisor: $divisor.", "$dividend entre $divisor es $quotient."),
            operands = listOf(dividend, divisor),
            hints = listOf("La raya horizontal también es una división.",
        )
    }

    private fun fractionIntro(spec: LevelSpec, random: Random): Exercise {
        val (numerator, denominator) = listOf(1 to 2, 1 to 3, 1 to 4, 3 to 4, 2 to 5).random(random)
        return build(
            spec = spec, id = "frac-$numerator-$denominator", operation = Operation.FRACTION,
            prompt = "El pastel tiene $denominator partes iguales y se toman $numerator. ¿Qué fracción es?",
            visual = VisualSpec(VisualKind.PIE, parts = denominator, selectedParts = numerator, label = "$numerator/$denominator"),
            expected = "$numerator/$denominator",
            steps = listOf("Abajo va el total de partes: $denominator.", "Arriba van las partes tomadas: $numerator.", "Se escribe $numerator/$denominator."),
            operands = listOf(numerator, denominator),
            hints = listOf("Primero cuenta en cuántas partes se cortó el pastel."),
        )
    }

    private fun fractionAsDivision(spec: LevelSpec, random: Random): Exercise {
        val option = listOf(4 to 2, 6 to 3, 2 to 4, 3 to 6, 8 to 4).random(random)
        val (numerator, denominator) = option
        val expected = if (numerator % denominator == 0) "${numerator / denominator}" else "1/2"
        return build(
            spec = spec, id = "fracdiv-$numerator-$denominator", operation = Operation.FRACTION,
            prompt = "$numerator/$denominator también es una división. ¿Cuánto vale?",
            visual = VisualSpec(VisualKind.PIE, parts = denominator, selectedParts = numerator, label = "$numerator/$denominator"),
            expected = expected,
            steps = listOf("$numerator/$denominator significa $numerator ÷ $denominator.", "Simplificando se obtiene $expected."),
            operands = listOf(numerator, denominator),
            hints = listOf("La raya de fracción es una división indicada."),
        )
    }

    private fun labFraction(spec: LevelSpec, random: Random): Exercise {
        val denominator = random.nextInt(2, 11)
        val numerator = random.nextInt(1, denominator + 1)
        return build(
            spec = spec, id = "lab-frac-$numerator-$denominator", operation = Operation.FRACTION,
            prompt = "Corta el pastel en $denominator partes y colorea $numerator. Escribe la fracción.",
            visual = VisualSpec(VisualKind.PIE, parts = denominator, selectedParts = numerator, label = "$numerator/$denominator"),
            expected = "$numerator/$denominator",
            steps = listOf("El denominador es $denominador.", "El numerador es $numerador.", "También es $numerador ÷ $denominador y su inverso $denominador × $numerador."),
            operands = listOf(numerator, denominator),
            hints = listOf("Dibuja la raya entre numerador y denominador."),
        )
    }

    private fun chestFinal(spec: LevelSpec, random: Random, attempt: Int): Exercise = when (attempt % 5) {
        0 -> twoDigit(spec, random, min = 10)
        1 -> commutative(spec, random, maxSum = 15, small = false)
        2 -> crossZero(spec, random)
        3 -> multiplication(spec, random, factors = listOf(7, 8, 9), times = 6..9,
            breakdown = { a, b -> listOf("Descompón $b.", "$a × $b = ${a * b}.") })
        else -> exactDivision(spec, random, divisors = listOf(2, 5, 7, 9), maxQuotient = 9)
    }
}