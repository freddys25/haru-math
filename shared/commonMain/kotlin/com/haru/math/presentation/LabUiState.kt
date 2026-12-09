package com.haru.math.presentation

/**
 * Estado observable del laboratorio de narracion.
 * Parte de la capa de presentacion compartida.
 */
data class LabUiState(
    val unit: Int = 1,
    val title: String = "",
    val description: String = "",
    val introSpeech: String = "",
    val stageActionPrompt: String = "",
    /** Espejo exacto de lo que Haru esta diciendo en este instante. */
    val haruBubbleText: String = "",
    val narration: String = "",
    val objectsTapped: Int = 0,
    val numberLinePosition: Int = 0,
    val groupRows: Int = 3,
    val groupPerRow: Int = 4,
    val groupsRotated: Boolean = false,
    val fractionParts: Int = 4,
    val fractionSelected: Int = 1,
    val fractionMode: String = "fraction",
    val fractionWord: String = "Un cuarto",
    val fractionPercent: Int = 25,
)