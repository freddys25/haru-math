package com.haru.math.presentation

import com.haru.math.domain.curriculum.LevelMission
import com.haru.math.domain.tutor.ConversationTurn
import com.haru.math.domain.tutor.LessonStage

/** Fases de la voz visibles en la clase conversacional. */
enum class ClassVoicePhase {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ;
}

/** Estado inmutable de una clase conversacional de los niveles iniciales. */
data class ConversationalClassUiState(
    val mission: LevelMission? = null,
    val levelId: String = "1.1",
    val stage: LessonStage = LessonStage.TEACHING,
    val history: List<ConversationTurn> = emptyList(),
    val boardCommand: String = "",
    val countedIndices: Set<Int> = emptySet(),
    val leftCount: Int = 0,
    val rightCount: Int = 0,
    val boardTheme: BoardTheme = BoardTheme.APPLES,
    val objectCount: Int = 0,
    val highlightIndices: Set<Int> = emptySet(),
    val instructionShort: String = "",
    val lastBoardEvent: String = "",
    val haruSubtitle: String = "",
    val avatarEmotion: String = "explicando",
    val voicePhase: ClassVoicePhase = ClassVoicePhase.IDLE,
    val statusMessage: String = "",
    val sessionToken: String? = null,
    val failedAttempts: Int = 0,
    val isSavingProgress: Boolean = false,
    val progressSaved: Boolean = false,
)

/** Temas visuales de los tableros reutilizables. */
enum class BoardTheme {
    APPLES,
    STARS,
    MANGOS,
    ;

    companion object {
        fun fromWire(value: String?): BoardTheme =
            entries.firstOrNull { it.name == value?.trim()?.uppercase() } ?: APPLES
    }
}
