package com.haru.math.domain.lab

import com.haru.math.domain.math.NumberWords

/** Eventos que el laboratorio emite cuando el niño manipula objetos. */
sealed class LabEvent {
    data class ObjectsGrouped(val total: Int, val tens: Int, val ones: Int) : LabEvent()
    data class PlateTapped(val left: Int, val right: Int, val side: Int) : LabEvent()
    data class SumandsSwapped(val a: Int, val b: Int, val total: Int) : LabEvent()
    data class NumberLineMoved(val from: Int, val to: Int, val negativeSteps: Int) : LabEvent()
    data class GroupBuilt(val rows: Int, val perRow: Int, val total: Int, val rotated: Boolean = false) : LabEvent()
    data class FractionCut(val parts: Int, val selected: Int, val mode: String) : LabEvent()
}

/**
 * Narración local del laboratorio: Haru comenta lo que ocurre sin red y sin spoilers
 * de los ejercicios pendientes. Todos los números se leen en palabras.
 */
class LabNarrator {

    fun narrate(unit: Int, event: LabEvent): String = when (event) {
        is LabEvent.ObjectsGrouped -> objectsGrouped(event)

        is LabEvent.PlateTapped -> {
            val plate = if (event.side == 1) "izquierdo" else "derecho"
            "En el platillo $plate hay ${NumberWords.word(if (event.side == 1) event.left else event.right)} bloques. " +
                "Toca el otro platillo para comparar."
        }

        is LabEvent.SumandsSwapped ->
            "${NumberWords.word(event.a)} más ${NumberWords.word(event.b)} y " +
                "${NumberWords.word(event.b)} más ${NumberWords.word(event.a)} pesan lo mismo. " +
                "Mira la balanza: sigue en equilibrio. En la suma, el orden no cambia el resultado."

        is LabEvent.NumberLineMoved -> when {
            event.negativeSteps > 0 -> {
                val position = if (event.to < 0) "menos ${NumberWords.word(-event.to)}" else NumberWords.word(event.to)
                "¡Cruzaste el cero hacia los negativos: ahora estás en $position!"
            }
            event.to > event.from ->
                "Has caminado ${NumberWords.word(event.to - event.from)} pasos hacia la derecha: los números crecen."
            else ->
                "Has dado ${NumberWords.word(event.from - event.to)} pasos hacia la izquierda: los números bajan."
        }

        is LabEvent.GroupBuilt -> if (event.rotated) {
            "${NumberWords.word(event.perRow)} por ${NumberWords.word(event.rows)} también da " +
                "${NumberWords.word(event.total)} bloques. Al girar la cuadrícula el total no cambia."
        } else {
            "${NumberWords.word(event.rows)} filas de ${NumberWords.word(event.perRow)} bloques. " +
                "Cuenta de ${NumberWords.word(event.perRow)} en ${NumberWords.word(event.perRow)} " +
                "hasta llegar a ${NumberWords.word(event.total)}."
        }

        is LabEvent.FractionCut -> if (event.selected == 0 && event.mode == "fraction") {
            "No hay ninguna parte pintada: arriba 0, abajo ${event.parts}. " +
                "Pinta una porción del pastel para formar tu fracción."
        } else when (event.mode) {
            "division" ->
                "${NumberWords.word(event.selected)} dividido entre ${NumberWords.word(event.parts)}: " +
                    "repartes ${NumberWords.word(event.selected)} entre ${NumberWords.word(event.parts)} partes iguales."
            "multiplication" ->
                "${NumberWords.word(event.parts)} por ${NumberWords.word(event.selected)} bloques comprueban el reparto."
            else ->
                "${NumberWords.fraction(event.selected, event.parts)}: arriba ${event.selected}, abajo ${event.parts}. " +
                    "El de abajo cuenta las partes iguales y el de arriba las que pintaste. " +
                    "También es ${event.selected} dividido entre ${event.parts}."
        }
    }

    fun fractionWord(selected: Int, parts: Int): String = NumberWords.fraction(selected, parts)

    private fun objectsGrouped(event: LabEvent.ObjectsGrouped): String = if (event.tens == 0) {
        "Tienes ${NumberWords.word(event.total)} unidades sueltas. Todavía no llegan a una decena."
    } else {
        val decenas = if (event.tens == 1) "decena" else "decenas"
        val sueltas = if (event.ones == 1) "unidad suelta" else "unidades sueltas"
        "¡Has formado ${NumberWords.word(event.total)}: ${NumberWords.word(event.tens)} $decenas " +
            "y ${NumberWords.word(event.ones)} $sueltas!"
    }
}
