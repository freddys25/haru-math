package com.haru.math.domain.curriculum

import com.haru.math.domain.progress.ProgressRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Árbol curricular completo de Haru Math: 5 unidades × 10 niveles = 50 niveles.
 *
 * Los 50 niveles están instanciados uno por uno con el contrato completo [LevelSpec].
 * El repositorio es inmutable y determinista; la generación concreta del ejercicio
 * vive en ExerciseGenerator y la evaluación en MathEvaluationEngine.
 */
class CurriculumRepository(
    private val progress: ProgressRepository? = null,
    private val developerUnlock: StateFlow<Boolean> = MutableStateFlow(false),
) {

    private val themes: List<UnitTheme> = listOf(
        UnitTheme(
            index = 1,
            title = "El Mundo Mágico de los Números",
            subtitle = "Niveles 1–10 · Verde esmeralda",
            bannerArgb = 0xFF58CC02,
            description = "Del 0 al 99 con objetos tocables, trazo guiado y decenas.",
        ),
        UnitTheme(
            index = 2,
            title = "La Suma y el Superpoder del Orden",
            subtitle = "Niveles 11–20 · Azul cielo",
            bannerArgb = 0xFF1CB0F6,
            description = "Juntar cantidades, contar con los dedos y descubrir que el orden no importa.",
        ),
        UnitTheme(
            index = 3,
            title = "La Resta, el Orden Importa y Números Negativos",
            subtitle = "Niveles 21–30 · Naranja solar",
            bannerArgb = 0xFFFF9600,
            description = "Quitar, comparar órdenes y cruzar el cero con la recta numérica.",
        ),
        UnitTheme(
            index = 4,
            title = "La Multiplicación por Complejidad Numérica",
            subtitle = "Niveles 31–40 · Púrpura mágico",
            bannerArgb = 0xFFCE82FF,
            description = "Grupos iguales, suma repetida y tablas de dificultad creciente.",
        ),
        UnitTheme(
            index = 5,
            title = "La División y su Puente hacia las Fracciones",
            subtitle = "Niveles 41–50 · Azul profundo",
            bannerArgb = 0xFF2B70C9,
            description = "Reparto equitativo, doble notación y fracciones como partes y como división.",
        ),
    )

    /** Los 50 niveles, escritos explícitamente y en orden correlativo. */
    private val levels: List<LevelSpec> = listOf(
        // UNIDAD 1 · El mundo mágico de los números
        level(1, 1, NodeType.LESSON, "Cero, uno y dos",
            "Cuenta 0, 1 o 2 objetos procedurales y traza el símbolo sobre la silueta punteada.",
            ScaffoldLevel.FULL_TRACE, 5, VisualAidType.COUNTING_OBJECTS, PhysicalToolHint.USE_FINGERS, Operation.COUNT),
        level(2, 1, NodeType.LESSON, "Tres, cuatro y cinco",
            "Cuenta tocando 3, 4 o 5 objetos y traza el número con guía completa.",
            ScaffoldLevel.FULL_TRACE, 5, VisualAidType.COUNTING_OBJECTS, PhysicalToolHint.USE_FINGERS, Operation.COUNT),
        level(3, 1, NodeType.LESSON, "Repaso del 0 al 5",
            "Identifica la cantidad de 0 a 5 objetos y escribe el símbolo correspondiente.",
            ScaffoldLevel.FULL_TRACE, 5, VisualAidType.COUNTING_OBJECTS, PhysicalToolHint.USE_FINGERS, Operation.COUNT),
        level(4, 1, NodeType.LESSON, "Seis y siete: cinco más uno y cinco más dos",
            "Agrupa 5 + 1 y 5 + 2 objetos para reconocer el 6 y el 7 con trazo guiado.",
            ScaffoldLevel.FULL_TRACE, 5, VisualAidType.COUNTING_OBJECTS, PhysicalToolHint.USE_FINGERS, Operation.COUNT),
        level(5, 1, NodeType.LESSON, "Ocho y nueve",
            "Traza guiados los dígitos más curvos, 8 y 9, contando grupos de objetos.",
            ScaffoldLevel.FULL_TRACE, 5, VisualAidType.COUNTING_OBJECTS, PhysicalToolHint.USE_FINGERS, Operation.COUNT),
        level(6, 1, NodeType.LESSON, "Conteo inverso y secuencias 0–9",
            "Completa el número que falta en secuencias del 0 al 9 y cuenta hacia atrás con guía tenue.",
            ScaffoldLevel.FAINT_HINT, 5, VisualAidType.COUNTING_OBJECTS, PhysicalToolHint.USE_FINGERS, Operation.COUNT),
        level(7, 1, NodeType.LESSON, "El diez y las decenas exactas",
            "Representa 10, 20, 30 hasta 90 con barras de diez bloques y cajas tenues de decena y unidad.",
            ScaffoldLevel.FAINT_HINT, 5, VisualAidType.PLACE_VALUE_BLOCKS, PhysicalToolHint.MENTAL_VISUAL, Operation.PLACE_VALUE),
        level(8, 1, NodeType.LESSON, "Números de dos cifras 11–99",
            "Diferencia la decena a la izquierda y la unidad a la derecha en números de 11 a 99.",
            ScaffoldLevel.FAINT_HINT, 5, VisualAidType.PLACE_VALUE_BLOCKS, PhysicalToolHint.MENTAL_VISUAL, Operation.PLACE_VALUE),
        level(9, 1, NodeType.LAB, "Laboratorio 1: Taller de Cantidades",
            "Dibuja cualquier número del 1 al 99 o añade y quita barras de 10 y cubos de 1 para explorar su valor posicional.",
            ScaffoldLevel.FREE_DRAW, 1, VisualAidType.PLACE_VALUE_BLOCKS, PhysicalToolHint.MENTAL_VISUAL, Operation.PLACE_VALUE),
        level(10, 1, NodeType.CHEST_BOSS, "Cofre Unidad 1: Desafío del Explorador Numérico",
            "Resuelve ocho retos mixtos de conteo 0–9, secuencias y decenas/unidades 10–99 sin silueta de ayuda.",
            ScaffoldLevel.FREE_DRAW, 8, VisualAidType.COUNTING_OBJECTS, PhysicalToolHint.MENTAL_VISUAL, Operation.COUNT),

        // UNIDAD 2 · La suma y el superpoder del orden
        level(11, 2, NodeType.LESSON, "Sumar uno y dos con los dedos",
            "Suma +1 y +2 a números del 1 al 5 con resultado hasta 7, contando con los dedos.",
            ScaffoldLevel.FULL_TRACE, 5, VisualAidType.COUNTING_OBJECTS, PhysicalToolHint.USE_FINGERS, Operation.ADD),
        level(12, 2, NodeType.LESSON, "Sumas amigables hasta 8",
            "Suma 1, 2 y 3 con resultados hasta 8 apoyándote en objetos y dedos.",
            ScaffoldLevel.FULL_TRACE, 5, VisualAidType.COUNTING_OBJECTS, PhysicalToolHint.USE_FINGERS, Operation.ADD),
        level(13, 2, NodeType.LESSON, "Cinco dedos más: sumas hasta 10",
            "Suma 4 y 5 hasta 10 usando las dos manos: cinco dedos más los que hagan falta.",
            ScaffoldLevel.FULL_TRACE, 5, VisualAidType.COUNTING_OBJECTS, PhysicalToolHint.USE_FINGERS, Operation.ADD),
        level(14, 2, NodeType.LESSON, "Amigos del 10",
            "Encuentra parejas que suman exactamente 10: 1+9, 2+8, 3+7, 4+6 y 5+5.",
            ScaffoldLevel.FAINT_HINT, 5, VisualAidType.COUNTING_OBJECTS, PhysicalToolHint.USE_FINGERS, Operation.ADD),
        level(15, 2, NodeType.LESSON, "Conmutativa, parte 1: el orden no cambia",
            "Compara pares consecutivos invertidos con números pequeños, como 2+5 y 5+2, en la balanza.",
            ScaffoldLevel.FAINT_HINT, 5, VisualAidType.BALANCE_SCALE, PhysicalToolHint.MENTAL_VISUAL, Operation.ADD),
        level(16, 2, NodeType.LESSON, "Conmutativa, parte 2: empieza por el mayor",
            "Invierte pares hasta 15, como 4+9 y 9+4, y descubre que conviene empezar por el número más grande.",
            ScaffoldLevel.FAINT_HINT, 5, VisualAidType.BALANCE_SCALE, PhysicalToolHint.MENTAL_VISUAL, Operation.ADD),
        level(17, 2, NodeType.LESSON, "Sumas de dos cifras sin llevada",
            "Suma 12+15 o 23+14 alineando unidades y decenas con lápiz y papel.",
            ScaffoldLevel.FREE_DRAW, 5, VisualAidType.PLACE_VALUE_BLOCKS, PhysicalToolHint.USE_PAPER_AND_PENCIL, Operation.ADD),
        level(18, 2, NodeType.LESSON, "Sumas con acarreo",
            "Suma 18+7 o 26+15 llevando la decena, con la pizarra completamente libre.",
            ScaffoldLevel.FREE_DRAW, 5, VisualAidType.PLACE_VALUE_BLOCKS, PhysicalToolHint.USE_PAPER_AND_PENCIL, Operation.ADD),
        level(19, 2, NodeType.LAB, "Laboratorio 2: Balanza de Sumas",
            "Coloca bloques en ambos platillos, A+B frente a B+A, y comprueba que la balanza queda equilibrada.",
            ScaffoldLevel.FREE_DRAW, 1, VisualAidType.BALANCE_SCALE, PhysicalToolHint.MENTAL_VISUAL, Operation.ADD),
        level(20, 2, NodeType.CHEST_BOSS, "Cofre Unidad 2: Maestro de la Suma",
            "Resuelve ocho retos que mezclan sumas rápidas hasta 10, conmutativa y sumas llevando.",
            ScaffoldLevel.FREE_DRAW, 8, VisualAidType.NONE, PhysicalToolHint.USE_PAPER_AND_PENCIL, Operation.ADD),

        // UNIDAD 3 · La resta, el orden importa y números negativos
        level(21, 3, NodeType.LESSON, "Quitar uno y dos",
            "Resta -1 y -2 como acción física de quitar objetos, con minuendo hasta 8 y resultado nunca negativo.",
            ScaffoldLevel.FULL_TRACE, 5, VisualAidType.COUNTING_OBJECTS, PhysicalToolHint.USE_FINGERS, Operation.SUB),
        level(22, 3, NodeType.LESSON, "Restas básicas hasta 10",
            "Resuelve 9-4 u 8-5 escondiendo dedos de la mano, sin pasar del 10.",
            ScaffoldLevel.FULL_TRACE, 5, VisualAidType.COUNTING_OBJECTS, PhysicalToolHint.USE_FINGERS, Operation.SUB),
        level(23, 3, NodeType.LESSON, "El orden sí importa, parte 1",
            "Compara A-B con B-A en la recta numérica y comprueba que, a diferencia de la suma, el orden cambia el resultado.",
            ScaffoldLevel.FAINT_HINT, 5, VisualAidType.NUMBER_LINE, PhysicalToolHint.MENTAL_VISUAL, Operation.SUB),
        level(24, 3, NodeType.LESSON, "Restas de dos cifras sin llevada",
            "Resta 28-13 o 45-21 con guía tenue, decenas con decenas y unidades con unidades.",
            ScaffoldLevel.FAINT_HINT, 5, VisualAidType.PLACE_VALUE_BLOCKS, PhysicalToolHint.USE_PAPER_AND_PENCIL, Operation.SUB),
        level(25, 3, NodeType.LESSON, "Restas con llevada",
            "Resta 32-15 o 41-18 pidiendo prestada una decena, con recomendación de cuaderno.",
            ScaffoldLevel.FAINT_HINT, 5, VisualAidType.PLACE_VALUE_BLOCKS, PhysicalToolHint.USE_PAPER_AND_PENCIL, Operation.SUB),
        level(26, 3, NodeType.LESSON, "El signo negativo a la izquierda",
            "Identifica -1 a -9 bajo cero en la recta y resuelve 6+(-2)=4 u 8+(-5)=3.",
            ScaffoldLevel.FREE_DRAW, 5, VisualAidType.NUMBER_LINE, PhysicalToolHint.MENTAL_VISUAL, Operation.SUB),
        level(27, 3, NodeType.LESSON, "Restas que cruzan el cero",
            "Resuelve 3-5=-2 o 4-7=-3; el signo menos indica cuántos pasos a la izquierda del cero quedó.",
            ScaffoldLevel.FREE_DRAW, 5, VisualAidType.NUMBER_LINE, PhysicalToolHint.MENTAL_VISUAL, Operation.SUB),
        level(28, 3, NodeType.LESSON, "Mixtos positivos y negativos",
            "Combina -3+5=2, 2-6=-4 y 9+(-4)=5 moviéndote por la recta numérica.",
            ScaffoldLevel.FREE_DRAW, 5, VisualAidType.NUMBER_LINE, PhysicalToolHint.MENTAL_VISUAL, Operation.SUB),
        level(29, 3, NodeType.LAB, "Laboratorio 3: Explorador Positivo y Negativo",
            "Mueve una ficha de -10 a +10 en la recta: derecha para sumar, izquierda para restar.",
            ScaffoldLevel.FREE_DRAW, 1, VisualAidType.NUMBER_LINE, PhysicalToolHint.MENTAL_VISUAL, Operation.SUB),
        level(30, 3, NodeType.CHEST_BOSS, "Cofre Unidad 3: Guardián del Signo Menos",
            "Resuelve ocho retos mixtos de restas con llevada y operaciones con números negativos.",
            ScaffoldLevel.FREE_DRAW, 8, VisualAidType.NONE, PhysicalToolHint.USE_PAPER_AND_PENCIL, Operation.SUB),

        // UNIDAD 4 · La multiplicación por complejidad numérica
        level(31, 4, NodeType.LESSON, "Anatomía de A × B",
            "Explica con filas y columnas que en 5×3 el 3 de la derecha indica cuántas veces se suma el 5.",
            ScaffoldLevel.FAINT_HINT, 5, VisualAidType.ARRAY_GRID, PhysicalToolHint.MENTAL_VISUAL, Operation.MUL),
        level(32, 4, NodeType.LESSON, "Suma repetida y multiplicación",
            "Convierte 4+4+4 en 4×3=12 y reconoce la equivalencia entre suma repetida y multiplicación.",
            ScaffoldLevel.FAINT_HINT, 5, VisualAidType.ARRAY_GRID, PhysicalToolHint.MENTAL_VISUAL, Operation.MUL),
        level(33, 4, NodeType.LESSON, "Tablas amigables: el 2 y el 4",
            "Usa la duplicación para resolver la tabla del 2 y el 4 como el doble del doble.",
            ScaffoldLevel.FREE_DRAW, 5, VisualAidType.ARRAY_GRID, PhysicalToolHint.MENTAL_VISUAL, Operation.MUL),
        level(34, 4, NodeType.LESSON, "El 8 como doble del 4",
            "Resuelve 8×2 a 8×6 duplicando sucesivamente a partir de la tabla del 4.",
            ScaffoldLevel.FREE_DRAW, 5, VisualAidType.ARRAY_GRID, PhysicalToolHint.MENTAL_VISUAL, Operation.MUL),
        level(35, 4, NodeType.LESSON, "Tablas redondeables: el 5 y el 10",
            "Reconoce patrones terminados en 0 o 5 en las tablas del 5 y del 10.",
            ScaffoldLevel.FREE_DRAW, 5, VisualAidType.NONE, PhysicalToolHint.MENTAL_VISUAL, Operation.MUL),
        level(36, 4, NodeType.LESSON, "Tablas intermedias: el 3 y el 6",
            "Multiplica por 3 y por 6 viendo que 6×N es el doble de 3×N, con lápiz y papel.",
            ScaffoldLevel.FREE_DRAW, 5, VisualAidType.ARRAY_GRID, PhysicalToolHint.USE_PAPER_AND_PENCIL, Operation.MUL),
        level(37, 4, NodeType.LESSON, "Números difíciles 1: tablas del 7 y del 8",
            "Resuelve 7×6, 7×7, 7×8, 8×6 y 8×8 descomponiendo, con lápiz y papel.",
            ScaffoldLevel.FREE_DRAW, 5, VisualAidType.NONE, PhysicalToolHint.USE_PAPER_AND_PENCIL, Operation.MUL),
        level(38, 4, NodeType.LESSON, "Números difíciles 2: tabla del 9",
            "Resuelve 9×6, 9×7, 9×8, 9×9 y 8×9 usando el truco 10×N - N.",
            ScaffoldLevel.FREE_DRAW, 5, VisualAidType.NONE, PhysicalToolHint.USE_PAPER_AND_PENCIL, Operation.MUL),
        level(39, 4, NodeType.LAB, "Laboratorio 4: Fábrica de Grupos",
            "Elige filas y columnas del 1 al 10 y observa en vivo los bloques agrupados y su suma repetida.",
            ScaffoldLevel.FREE_DRAW, 1, VisualAidType.ARRAY_GRID, PhysicalToolHint.MENTAL_VISUAL, Operation.MUL),
        level(40, 4, NodeType.CHEST_BOSS, "Cofre Unidad 4: Campeón de las Tablas",
            "Resuelve ocho multiplicaciones de las tablas intermedias y difíciles 6, 7, 8 y 9.",
            ScaffoldLevel.FREE_DRAW, 8, VisualAidType.NONE, PhysicalToolHint.USE_PAPER_AND_PENCIL, Operation.MUL),

        // UNIDAD 5 · La división y su puente hacia las fracciones
        level(41, 5, NodeType.LESSON, "¿Qué es dividir?",
            "Reparte 6÷2, 9÷3 u 8÷4 en grupos iguales y comprueba que dividir deshace la multiplicación.",
            ScaffoldLevel.FAINT_HINT, 5, VisualAidType.COUNTING_OBJECTS, PhysicalToolHint.MENTAL_VISUAL, Operation.DIV),
        level(42, 5, NodeType.LESSON, "La división como operación inversa",
            "Relaciona 4×3=12 con 12÷3=4 y explica la división como operación inversa.",
            ScaffoldLevel.FAINT_HINT, 5, VisualAidType.ARRAY_GRID, PhysicalToolHint.MENTAL_VISUAL, Operation.DIV),
        level(43, 5, NodeType.LESSON, "Divisiones exactas ÷2 y ÷5",
            "Resuelve divisiones exactas hasta 20÷2 y 50÷5 usando divisor 2 o 5.",
            ScaffoldLevel.FREE_DRAW, 5, VisualAidType.NONE, PhysicalToolHint.MENTAL_VISUAL, Operation.DIV),
        level(44, 5, NodeType.LESSON, "Divisiones exactas con divisores 3, 4, 6, 7, 8 y 9",
            "Resuelve 42÷7, 56÷8 o 63÷9 apoyándote en las tablas de la Unidad 4 y en papel.",
            ScaffoldLevel.FREE_DRAW, 5, VisualAidType.NONE, PhysicalToolHint.USE_PAPER_AND_PENCIL, Operation.DIV),
        level(45, 5, NodeType.LESSON, "Notaciones ÷ y /",
            "Lee 15÷3 y 15/3 como la misma división, identificando arriba/izquierda el dividendo y abajo/derecha el divisor.",
            ScaffoldLevel.FREE_DRAW, 5, VisualAidType.NONE, PhysicalToolHint.MENTAL_VISUAL, Operation.DIV),
        level(46, 5, NodeType.LESSON, "Práctica mixta de ambas notaciones",
            "Resuelve divisiones exactas de dos cifras presentadas al azar como a÷b o como a/b.",
            ScaffoldLevel.FREE_DRAW, 5, VisualAidType.NONE, PhysicalToolHint.USE_PAPER_AND_PENCIL, Operation.DIV),
        level(47, 5, NodeType.LESSON, "Introducción a las fracciones",
            "Identifica numerador y denominador en 1/2, 1/3, 1/4, 3/4 y 2/5 usando pasteles y barras.",
            ScaffoldLevel.FREE_DRAW, 5, VisualAidType.FRACTION_PIE, PhysicalToolHint.MENTAL_VISUAL, Operation.FRACTION),
        level(48, 5, NodeType.LESSON, "Fracciones como división indicada",
            "Explica 4/2=2, 6/3=2 y 2/4=1/2 como divisiones y equivalencias.",
            ScaffoldLevel.FREE_DRAW, 5, VisualAidType.FRACTION_PIE, PhysicalToolHint.MENTAL_VISUAL, Operation.FRACTION),
        level(49, 5, NodeType.LAB, "Laboratorio 5: Cortador de Fracciones y Reparto",
            "Parte un pastel o barra en 2 a 10 porciones, colorea partes y observa a/b, a÷b y su multiplicación inversa.",
            ScaffoldLevel.FREE_DRAW, 1, VisualAidType.FRACTION_PIE, PhysicalToolHint.MENTAL_VISUAL, Operation.FRACTION),
        level(50, 5, NodeType.CHEST_BOSS, "Cofre Final: Gran Graduación Matemática con Haru",
            "Integra valor posicional, suma conmutativa y acarreo, resta con negativos, multiplicación difícil y división/fracciones en ocho retos finales.",
            ScaffoldLevel.FREE_DRAW, 8, VisualAidType.NONE, PhysicalToolHint.USE_PAPER_AND_PENCIL, Operation.COUNT),
    )

    private val units: List<CurriculumUnit> = themes.map { theme ->
        val own = levels.filter { it.unitId == theme.index }
        CurriculumUnit(
            theme = theme,
            lessons = own.filter { it.nodeType == NodeType.LESSON }.map { it.asLessonSpec() },
            lab = own.first { it.nodeType == NodeType.LAB }.asLabSpec(),
            chest = own.first { it.nodeType == NodeType.CHEST_BOSS }.asChestSpec(),
        )
    }

    /** Contrato completo de los 50 niveles, en orden del 1 al 50. */
    fun getAllLevels(): List<LevelSpec> = levels.toList()

    fun levelSpec(levelNumber: Int): LevelSpec? = levels.getOrNull(levelNumber - 1)

    fun levelSpec(levelId: LevelId): LevelSpec? = levels.firstOrNull { it.levelId == levelId }

    fun units(): List<CurriculumUnit> = units

    fun allNodes(): List<CurriculumNode> = units.flatMap { it.nodes }

    fun node(id: String): CurriculumNode? = allNodes().firstOrNull { it.id == id }

    fun nodeFor(levelId: LevelId): CurriculumNode? = allNodes().firstOrNull {
        when (it) {
            is CurriculumNode.Lesson -> it.lesson.levelId == levelId
            is CurriculumNode.Lab -> it.lab.unit == levelId.unit && levelId.level == 9
            is CurriculumNode.Chest -> it.chest.unit == levelId.unit && levelId.level == 10
        }
    }

    /**
     * Estado de acceso del nivel global 1..50. El desbloqueo QA es temporal y solo
     * cambia el valor devuelto: nunca escribe en [progress].
     */
    fun getLevelState(levelNumber: Int): LevelAccessState {
        if (developerUnlock.value) return LevelAccessState.AVAILABLE_QA
        val spec = levelSpec(levelNumber) ?: return LevelAccessState.LOCKED
        val node = nodeFor(spec.levelId) ?: return LevelAccessState.LOCKED
        if (progress?.isComplete(node.id) == true) return LevelAccessState.COMPLETED
        val previous = previousNode(node.id)
        val unlocked = previous == null ||
            previous.kind != NodeType.LESSON ||
            progress?.isComplete(previous.id) == true
        return if (unlocked) LevelAccessState.AVAILABLE else LevelAccessState.LOCKED
    }

    fun lesson(levelId: LevelId): LessonSpec? =
        units.firstNotNullOfOrNull { unit -> unit.lessons.firstOrNull { it.levelId == levelId } }

    fun lab(unitIndex: Int): LabSpec? = units.firstOrNull { it.theme.index == unitIndex }?.lab

    fun labFor(levelId: LevelId): LabSpec? = lab(levelId.unit)

    fun unit(levelId: LevelId): CurriculumUnit? = units.firstOrNull { it.theme.index == levelId.unit }

    /** Número global del nodo (1–50) para mostrarlo en el mapa. */
    fun globalNumber(nodeId: String): Int = allNodes().indexOfFirst { it.id == nodeId } + 1

    fun nextNode(id: String): CurriculumNode? {
        val nodes = allNodes()
        val index = nodes.indexOfFirst { it.id == id }
        return nodes.getOrNull(index + 1)
    }

    fun previousNode(id: String): CurriculumNode? {
        val nodes = allNodes()
        val index = nodes.indexOfFirst { it.id == id }
        return nodes.getOrNull(index - 1)
    }

    /** Devuelve el primer nodo del árbol, entrada natural del mapa. */
    fun firstNode(): CurriculumNode = allNodes().first()

    private fun level(
        levelNumber: Int,
        unitId: Int,
        nodeType: NodeType,
        title: String,
        pedagogicalGoal: String,
        scaffoldLevel: ScaffoldLevel,
        exercisesRequired: Int,
        visualAidType: VisualAidType,
        physicalToolHint: PhysicalToolHint,
        operation: Operation,
    ) = LevelSpec(
        levelNumber = levelNumber,
        unitId = unitId,
        nodeType = nodeType,
        title = title,
        pedagogicalGoal = pedagogicalGoal,
        scaffoldLevel = scaffoldLevel,
        exercisesRequired = exercisesRequired,
        visualAidType = visualAidType,
        physicalToolHint = physicalToolHint,
        operation = operation,
    )

    private fun LevelSpec.asLessonSpec() = LessonSpec(
        id = "lesson-${levelId.raw}",
        levelId = levelId,
        title = title,
        operation = operation,
        scaffold = scaffoldLevel,
        objective = pedagogicalGoal,
        exerciseCount = exercisesRequired,
    )

    private fun LevelSpec.asLabSpec() = LabSpec(
        id = "lab-$unitId",
        unit = unitId,
        levelNumber = 9,
        title = title,
        operation = operation,
        description = pedagogicalGoal,
    )

    private fun LevelSpec.asChestSpec() = ChestSpec(
        id = "chest-$unitId",
        unit = unitId,
        levelNumber = 10,
        title = title,
        afterLevelId = LevelId(unitId, 9),
    )
}
