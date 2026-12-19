package com.haru.math.domain.curriculum

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Tipo de tablero activo en una mision de nivel.
 *
 * OBJECTS_COUNT: el nino cuenta objetos visuales en la pizarra.
 * BALANCE_SCALE: el nino compara cantidades en una balanza.
 * NONE: leccion tradicional sin tablero interactivo.
 */
@Serializable
enum class MissionBoardType {
    @SerialName("NONE")
    NONE,

    @SerialName("OBJECTS_COUNT")
    OBJECTS_COUNT,

    @SerialName("BALANCE_SCALE")
    BALANCE_SCALE,
    ;

    val isMission: Boolean
        get() = this != NONE

    companion object {
        fun fromWire(value: String?): MissionBoardType =
            entries.firstOrNull { it.name == value?.trim()?.uppercase() } ?: NONE
    }
}

/** Temas visuales validos de la pizarra, alineados con `BoardTheme` de presentation. */
@Serializable
enum class MissionBoardTheme {
    @SerialName("APPLES")
    APPLES,

    @SerialName("STARS")
    STARS,

    @SerialName("MANGOS")
    MANGOS,
    ;

    companion object {
        fun fromWire(value: String?): MissionBoardTheme =
            entries.firstOrNull { it.name == value?.trim()?.uppercase() } ?: APPLES
    }
}

/** Condicion determinista de exito de un reto de balanza. */
@Serializable
enum class MissionSuccessCondition {
    @SerialName("NONE")
    NONE,

    @SerialName("EQUAL_TO_LEFT")
    EQUAL_TO_LEFT,

    @SerialName("MATCH_TARGET_LEFT_RIGHT")
    MATCH_TARGET_LEFT_RIGHT,
    ;
}

/**
 * Reto concreto y reproducible de una mision. La consigna es apta para primaria
 * y el estado inicial del tablero deriva solo del nivel y del indice del paso.
 */
@Serializable
data class MissionStep(
    val instruction: String,
    val theme: MissionBoardTheme,
    val targetCount: Int = 0,
    val initialLeftCount: Int = 0,
    val initialRightCount: Int = 0,
    val success: MissionSuccessCondition = MissionSuccessCondition.NONE,
) {
    init {
        require(instruction.isNotBlank()) { "La consigna del reto no puede estar vacia" }
        require(targetCount in 0..20) { "El objetivo del reto debe estar entre 0 y 20" }
        require(initialLeftCount in 0..20) { "El plato izquierdo debe estar entre 0 y 20" }
        require(initialRightCount in 0..20) { "El plato derecho debe estar entre 0 y 20" }
    }
}

/** Alias retrocompatible con la denominacion anterior del enum. */
typealias BoardType = MissionBoardType

/**
 * Definicion de una mision por nivel. La descripcion es pedagogica y viaja al
 * prompt del tutor; nunca contiene la respuesta del ejercicio.
 *
 * `steps` contiene exactamente tres retos deterministas para N1 y N2. El tutor
 * remoto no decide el avance: solo comenta el resultado que valida el dominio.
 */
data class LevelMission(
    val id: String,
    val boardType: MissionBoardType,
    val description: String,
    val steps: List<MissionStep> = emptyList(),
) {
    init {
        require(id.isNotBlank()) { "El id de la mision no puede estar vacio" }
        require(description.isNotBlank()) { "La descripcion de la mision no puede estar vacia" }
        require(boardType == MissionBoardType.NONE || steps.size == MISSION_STEP_COUNT) {
            "Las misiones interactivas deben tener exactamente $MISSION_STEP_COUNT retos"
        }
    }

    companion object {
        private const val MISSION_STEP_COUNT = 3

        private fun themeFor(level: Int, stepIndex: Int): MissionBoardTheme =
            MissionBoardTheme.entries[(level - 1 + stepIndex) % MissionBoardTheme.entries.size]

        private fun nounFor(theme: MissionBoardTheme): String = when (theme) {
            MissionBoardTheme.APPLES -> "manzanas"
            MissionBoardTheme.STARS -> "estrellas"
            MissionBoardTheme.MANGOS -> "mangos"
        }

        /** Retos N1: conteo progresivo de 3 a 12 objetos. */
        fun n1Steps(level: Int): List<MissionStep> {
            val safeLevel = level.coerceIn(1, 8)
            return (0 until MISSION_STEP_COUNT).map { stepIndex ->
                val target = safeLevel + 2 + stepIndex
                val theme = themeFor(safeLevel, stepIndex)
                MissionStep(
                    instruction = "Toca $target ${nounFor(theme)} y pulsa ¡Listo!",
                    theme = theme,
                    targetCount = target,
                )
            }
        }

        /** Retos N2: igualar una balanza con meta numerica explicita. */
        fun n2Steps(level: Int): List<MissionStep> {
            val safeLevel = level.coerceIn(1, 8)
            return (0 until MISSION_STEP_COUNT).map { stepIndex ->
                val target = safeLevel + 2 + stepIndex
                val theme = themeFor(safeLevel, stepIndex)
                if (safeLevel <= 4) {
                    val deficit = (safeLevel + stepIndex).coerceIn(1, 3)
                    val left = target
                    val right = target - deficit
                    MissionStep(
                        instruction = "Iguala la balanza: pon $deficit en el plato derecho y pulsa ¡Listo!",
                        theme = theme,
                        targetCount = target,
                        initialLeftCount = left,
                        initialRightCount = right,
                        success = MissionSuccessCondition.EQUAL_TO_LEFT,
                    )
                } else {
                    MissionStep(
                        instruction = "Pon $target en cada plato y pulsa ¡Listo!",
                        theme = theme,
                        targetCount = target,
                        initialLeftCount = 0,
                        initialRightCount = 0,
                        success = MissionSuccessCondition.MATCH_TARGET_LEFT_RIGHT,
                    )
                }
            }
        }

        /** Mision N1: conteo de objetos en la pizarra. */
        val N1 = LevelMission(
            id = "N1",
            boardType = MissionBoardType.OBJECTS_COUNT,
            description = "El nino cuenta objetos visuales en la pizarra para resolver el ejercicio.",
            steps = n1Steps(1),
        )

        /** Mision N2: balanza comparativa para sumas y restas. */
        val N2 = LevelMission(
            id = "N2",
            boardType = MissionBoardType.BALANCE_SCALE,
            description = "El nino usa una balanza virtual para comparar cantidades y resolver operaciones.",
            steps = n2Steps(1),
        )

        /** Mision neutra para niveles sin tablero interactivo. */
        val NONE = LevelMission(
            id = "NONE",
            boardType = MissionBoardType.NONE,
            description = "Ejercicio tradicional sin tablero interactivo.",
        )

        private val byId: Map<String, LevelMission> = listOf(N1, N2, NONE).associateBy { it.id }

        /**
         * Registro de los 50 niveles. Anadir una mision solo requiere ampliar
         * este mapa; el dominio y el prompt del tutor consumen la misma fuente.
         */
        private val byLevel: Map<Int, LevelMission> = (1..50).associateWith { level ->
            when (level) {
                in 1..8 -> N1.copy(steps = n1Steps(level))
                in 11..18 -> N2.copy(steps = n2Steps(level - 10))
                else -> NONE
            }
        }

        fun forId(id: String?): LevelMission = byId[id?.trim()?.uppercase()] ?: NONE

        fun forLevel(level: Int): LevelMission = byLevel[level] ?: NONE

        val all: List<LevelMission> = listOf(N1, N2, NONE)

        @Deprecated("Usar N1", ReplaceWith("N1"))
        val N1_OBJECTS_COUNT: LevelMission get() = N1

        @Deprecated("Usar N2", ReplaceWith("N2"))
        val N2_BALANCE_SCALE: LevelMission get() = N2
    }
}
