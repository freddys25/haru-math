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

/** Alias retrocompatible con la denominacion anterior del enum. */
typealias BoardType = MissionBoardType

/**
 * Definicion de una mision por nivel. La descripcion es pedagogica y viaja al
 * prompt del tutor; nunca contiene la respuesta del ejercicio.
 */
data class LevelMission(
    val id: String,
    val boardType: MissionBoardType,
    val description: String,
) {
    init {
        require(id.isNotBlank()) { "El id de la mision no puede estar vacio" }
        require(description.isNotBlank()) { "La descripcion de la mision no puede estar vacia" }
    }

    companion object {
        /** Mision N1: conteo de objetos en la pizarra. */
        val N1 = LevelMission(
            id = "N1",
            boardType = MissionBoardType.OBJECTS_COUNT,
            description = "El nino cuenta objetos visuales en la pizarra para resolver el ejercicio.",
        )

        /** Mision N2: balanza comparativa para sumas y restas. */
        val N2 = LevelMission(
            id = "N2",
            boardType = MissionBoardType.BALANCE_SCALE,
            description = "El nino usa una balanza virtual para comparar cantidades y resolver operaciones.",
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
                in 1..8 -> N1
                in 11..18 -> N2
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
