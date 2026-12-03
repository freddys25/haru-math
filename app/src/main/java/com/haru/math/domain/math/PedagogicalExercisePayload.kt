package com.haru.math.domain.math

/** Forma de entrada de la pizarra según el tipo de respuesta esperada. */
enum class CanvasInputMode {
    SINGLE_DIGIT,
    MULTI_DIGIT,
    SIGNED_NEGATIVE,
    FRACTION_SPLIT,
}

/**
 * Contrato de sincronización pedagógica: todo lo que Haru dice y todo lo que el
 * niño lee arriba sale de aquí. El dominio sigue usando [Exercise] para la evaluate
 * matemática; este payload viaja dentro del ejercicio sin alterar su respuesta.
 */
data class PedagogicalExercisePayload(
    val id: String,
    val levelNumber: Int,
    val unitId: Int,
    val exerciseIndex: Int,
    val nodeType: String,
    val scaffoldLevel: String,
    val visualAidType: String,
    val physicalToolHint: String,
    val expressionDisplay: String,
    val expectedAnswer: String,
    val inputMode: CanvasInputMode,
    val objectCountPrimary: Int = 0,
    val objectCountSecondary: Int = 0,
    val fractionNumerator: Int = 0,
    val fractionDenominator: Int = 1,
    val introSpeech: String,
    val haruBubbleText: String = introSpeech,
    val stageActionPrompt: String,
    val tapNarrationTemplates: List<String> = emptyList(),
    val strategicTipSpeech: String,
    val celebrationSpeech: String,
    val defaultEmotion: String = "EXPLICANDO",
) {
    companion object {
        /** Valor por defecto para ejercicios construidos a mano en tests unitarios. */
        val EMPTY = PedagogicalExercisePayload(
            id = "",
            levelNumber = 0,
            unitId = 0,
            exerciseIndex = 1,
            nodeType = "LESSON",
            scaffoldLevel = "FREE_DRAW",
            visualAidType = "NONE",
            physicalToolHint = "",
            expressionDisplay = "",
            expectedAnswer = "",
            inputMode = CanvasInputMode.SINGLE_DIGIT,
            introSpeech = "Mira la pizarra con calma.",
            stageActionPrompt = "Toca los objetos para contarlos.",
            strategicTipSpeech = "Cuenta despacio y traza con calma. Haru te acompaña.",
            celebrationSpeech = "¡Excelente! Lo has conseguido.",
        )
    }
}
