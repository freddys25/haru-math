package com.haru.math.presentation

import com.haru.math.domain.curriculum.LevelMission
import com.haru.math.domain.curriculum.MissionBoardTheme
import com.haru.math.domain.curriculum.MissionStep
import com.haru.math.domain.tutor.ConversationTurn
import com.haru.math.domain.tutor.LessonStage

/** Alias retrocompatible: el tema canonico vive en el dominio y llega a la UI sin duplicarlo. */
typealias BoardTheme = MissionBoardTheme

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
    val lastHaruMessage: String = "",
    val avatarEmotion: String = "explicando",
    val voicePhase: ClassVoicePhase = ClassVoicePhase.IDLE,
    val statusMessage: String = "",
    val sessionToken: String? = null,
    val failedAttempts: Int = 0,
    val isSavingProgress: Boolean = false,
    val isLoading: Boolean = false,
    val progressSaved: Boolean = false,
    val currentStep: MissionStep? = null,
    val currentStepIndex: Int = 0,
    val totalSteps: Int = 0,
    val currentInstruction: String = "",
    val lastStepFeedback: String? = null,
    val isCompleted: Boolean = false,
    val nextLevelId: String? = null,
)
