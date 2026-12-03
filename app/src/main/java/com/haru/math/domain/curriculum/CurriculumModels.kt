package com.haru.math.domain.curriculum

/**
 * Modelos del árbol curricular. Son datos puros: no conocen Compose, Android ni Gemini.
 */
enum class Operation {
    COUNT,
    PLACE_VALUE,
    ADD,
    SUB,
    MUL,
    DIV,
    FRACTION;

    val symbol: String
        get() = when (this) {
            COUNT -> "?"
            PLACE_VALUE -> "D/U"
            ADD -> "+"
            SUB -> "−"
            MUL -> "×"
            DIV -> "÷"
            FRACTION -> "/"
        }
}

/** Andamiaje visual de la pizarra, de más ayuda a más autonomía. */
enum class ScaffoldLevel {
    FULL_TRACE,
    FAINT_HINT,
    FREE_DRAW;

    fun next(): ScaffoldLevel = when (this) {
        FULL_TRACE -> FAINT_HINT
        FAINT_HINT -> FREE_DRAW
        FREE_DRAW -> FREE_DRAW
    }
}

/** Tipo de nodo dentro de cada unidad de diez niveles. */
enum class NodeType { LESSON, LAB, CHEST_BOSS }

/** Estado de acceso de un nivel. AVAILABLE_QA solo existe mientras dura el modo prueba. */
enum class LevelAccessState { LOCKED, AVAILABLE, COMPLETED, AVAILABLE_QA }

/** Ayuda visual que debe dibujar la pizarra para este nivel. */
enum class VisualAidType {
    COUNTING_OBJECTS,
    PLACE_VALUE_BLOCKS,
    BALANCE_SCALE,
    NUMBER_LINE,
    ARRAY_GRID,
    FRACTION_PIE,
    NONE,
}

/** Herramienta física recomendada por el currículo. */
enum class PhysicalToolHint {
    USE_FINGERS,
    USE_PAPER_AND_PENCIL,
    MENTAL_VISUAL,
}

/**
 * Contrato estricto de un nivel. Los nueve primeros campos son obligatorios y se
 * instancian explícitamente en CurriculumRepository; `operation` es auxiliar del
 * generador de ejercicios.
 */
data class LevelSpec(
    val levelNumber: Int,
    val unitId: Int,
    val nodeType: NodeType,
    val title: String,
    val pedagogicalGoal: String,
    val scaffoldLevel: ScaffoldLevel,
    val exercisesRequired: Int,
    val visualAidType: VisualAidType,
    val physicalToolHint: PhysicalToolHint,
    val operation: Operation,
) {
    init {
        require(levelNumber in 1..50) { "levelNumber debe estar entre 1 y 50" }
        require(unitId in 1..5) { "unitId debe estar entre 1 y 5" }
        require(title.isNotBlank()) { "El título del nivel no puede estar vacío" }
        require(pedagogicalGoal.isNotBlank()) { "La meta pedagógica no puede estar vacía" }
        val expectedCount = when (nodeType) {
            NodeType.LESSON -> 5
            NodeType.LAB -> 1
            NodeType.CHEST_BOSS -> 8
        }
        require(exercisesRequired == expectedCount) {
            "Nivel $levelNumber: $nodeType requiere $expectedCount ejercicios"
        }
        require(unitId == (levelNumber - 1) / 10 + 1) {
            "Nivel $levelNumber no pertenece a la unidad $unitId"
        }
    }

    /** Nivel local dentro de la unidad (1..10). */
    val localLevel: Int get() = (levelNumber - 1) % 10 + 1

    val levelId: LevelId get() = LevelId(unitId, localLevel)
}

data class LevelId(val unit: Int, val level: Int) {
    val raw: String get() = "$unit.$level"
    override fun toString(): String = raw

    companion object {
        fun from(raw: String): LevelId {
            val parts = raw.split(".")
            require(parts.size == 2) { "LevelId inválido: $raw" }
            return LevelId(parts[0].toInt(), parts[1].toInt())
        }
    }
}

data class LessonSpec(
    val id: String,
    val levelId: LevelId,
    val title: String,
    val operation: Operation,
    val scaffold: ScaffoldLevel,
    val objective: String,
    val exerciseCount: Int = 5,
) {
    init {
        require(exerciseCount in 5..8) { " exerciseCount debe estar entre 5 y 8" }
    }
}

data class LabSpec(
    val id: String,
    val unit: Int,
    val levelNumber: Int,
    val title: String,
    val operation: Operation,
    val description: String,
) {
    init {
        require(levelNumber == 9) { "El laboratorio es siempre el nivel 9 de la unidad" }
    }
}

data class ChestSpec(
    val id: String,
    val unit: Int,
    val levelNumber: Int,
    val title: String,
    val afterLevelId: LevelId,
) {
    init {
        require(levelNumber == 10) { "El cofre es siempre el nivel 10 de la unidad" }
    }
}

sealed class CurriculumNode(open val id: String, open val kind: NodeType) {
    data class Lesson(val lesson: LessonSpec) : CurriculumNode(lesson.id, NodeType.LESSON)
    data class Lab(val lab: LabSpec) : CurriculumNode(lab.id, NodeType.LAB)
    data class Chest(val chest: ChestSpec) : CurriculumNode(chest.id, NodeType.CHEST_BOSS)
}

data class UnitTheme(
    val index: Int,
    val title: String,
    val subtitle: String,
    val bannerArgb: Long,
    val description: String,
)

data class CurriculumUnit(
    val theme: UnitTheme,
    val lessons: List<LessonSpec>,
    val lab: LabSpec,
    val chest: ChestSpec,
) {
    val nodes: List<CurriculumNode>
        get() = buildList {
            lessons.forEach { add(CurriculumNode.Lesson(it)) }
            add(CurriculumNode.Lab(lab))
            add(CurriculumNode.Chest(chest))
        }
}
