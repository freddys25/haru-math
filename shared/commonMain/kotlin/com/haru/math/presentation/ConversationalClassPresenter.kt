package com.haru.math.presentation

import com.haru.math.domain.curriculum.LevelMission
import com.haru.math.domain.curriculum.MissionBoardType
import com.haru.math.domain.curriculum.MissionStep
import com.haru.math.domain.curriculum.MissionSuccessCondition
import com.haru.math.domain.math.NumberWords
import com.haru.math.domain.progress.ProgressRepository
import com.haru.math.domain.tutor.ConversationTurn
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.LessonStage
import com.haru.math.domain.tutor.TutorAvatarEmotion
import com.haru.math.domain.tutor.TutorClient
import com.haru.math.domain.tutor.TutorContext
import com.haru.math.domain.tutor.TutorReply
import com.haru.math.domain.tutor.TutorReplyGuard
import com.haru.math.domain.tutor.TutorResponseSocratic
import com.haru.math.domain.tutor.TutorUiAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Presentador portable de la clase conversacional de N1 y N2.
 *
 * El avance entre retos lo decide siempre la evaluacion local del tablero o de
 * la respuesta numerica del nino. El tutor remoto solo aporta una frase de
 * celebracion o una pista breve; nunca puede marcar MASTERED por palabras clave.
 */
class ConversationalClassPresenter(
    private val tutor: TutorClient,
    private val progress: ProgressRepository,
    private val bff: BffProgressWriter? = null,
) {
    private val _state = MutableStateFlow(ConversationalClassUiState())
    val state: StateFlow<ConversationalClassUiState> = _state.asStateFlow()

    fun start(levelId: String, sessionToken: String? = null) {
        val parts = levelId.split(".")
        val unit = parts.getOrNull(0)?.toIntOrNull() ?: 1
        val localLevel = parts.getOrNull(1)?.toIntOrNull() ?: 1
        val level = (unit - 1) * 10 + localLevel
        val mission = LevelMission.forLevel(level)
        val firstStep = mission.steps.firstOrNull()
        val counting = mission.boardType == MissionBoardType.OBJECTS_COUNT
        val instruction = firstStep?.instruction ?: if (counting) {
            "Toca cada objeto y pulsa ¡Listo!"
        } else {
            "Iguala la balanza y pulsa ¡Listo!"
        }
        _state.value = ConversationalClassUiState(
            mission = mission,
            levelId = levelId,
            boardTheme = firstStep?.theme ?: BoardTheme.APPLES,
            objectCount = if (counting) firstStep?.targetCount ?: 3 else 0,
            leftCount = if (counting) 0 else firstStep?.initialLeftCount ?: 0,
            rightCount = if (counting) 0 else firstStep?.initialRightCount ?: 0,
            sessionToken = sessionToken,
            haruSubtitle = instruction,
            lastHaruMessage = instruction,
            instructionShort = instruction,
            currentInstruction = instruction,
            currentStep = firstStep,
            currentStepIndex = 0,
            totalSteps = mission.steps.size,
            boardCommand = mission.boardType.name,
            isLoading = false,
            nextLevelId = computeNextLevelId(levelId),
        )
    }

    fun setVoicePhase(phase: ClassVoicePhase) {
        _state.update { it.copy(voicePhase = phase) }
    }

    /** Mensaje amable visible en la pantalla, por ejemplo al denegar el microfono. */
    fun setStatusMessage(message: String) {
        _state.update { it.copy(statusMessage = message) }
    }

    fun onObjectTapped(index: Int) {
        val state = _state.value
        if (state.mission?.boardType != MissionBoardType.OBJECTS_COUNT) return
        val target = state.currentStep?.targetCount ?: state.objectCount
        if (index !in 0 until target) return
        if (index in state.countedIndices) return
        val counted = state.countedIndices + index
        val allCounted = counted.size >= target
        val event = if (allCounted) {
            "all_counted:$target"
        } else {
            "counted:${counted.size}_of_$target"
        }
        _state.update {
            it.copy(
                countedIndices = counted,
                lastBoardEvent = event,
                boardCommand = MissionBoardType.OBJECTS_COUNT.name,
                stage = if (allCounted) LessonStage.PRACTICING else LessonStage.EXPLORING,
            )
        }
    }

    fun onCountChanged(delta: Int) {
        val state = _state.value
        if (state.mission?.boardType != MissionBoardType.OBJECTS_COUNT) return
        val target = state.currentStep?.targetCount ?: state.objectCount
        val next = (target + delta).coerceIn(0, 20)
        _state.update {
            it.copy(
                objectCount = next,
                countedIndices = emptySet(),
                boardCommand = MissionBoardType.OBJECTS_COUNT.name,
                lastBoardEvent = "counted:0_of_$next",
                stage = LessonStage.EXPLORING,
            )
        }
    }

    fun onBalanceChanged(left: Int, right: Int) {
        val state = _state.value
        if (state.mission?.boardType != MissionBoardType.BALANCE_SCALE) return
        val safeLeft = left.coerceIn(0, 20)
        val safeRight = right.coerceIn(0, 20)
        val target = state.currentStep?.targetCount ?: safeLeft
        val balanceState = when {
            safeLeft == safeRight -> "equal"
            safeLeft > safeRight -> "left_heavy"
            else -> "right_heavy"
        }
        _state.update {
            it.copy(
                leftCount = safeLeft,
                rightCount = safeRight,
                lastBoardEvent = "balance_l${safeLeft}_r${safeRight}_goal$target",
                boardCommand = MissionBoardType.BALANCE_SCALE.name,
                stage = LessonStage.EXPLORING,
            )
        }
    }

    fun onBalanceStep(isLeft: Boolean, delta: Int) {
        val state = _state.value
        val left = if (isLeft) state.leftCount + delta else state.leftCount
        val right = if (isLeft) state.rightCount else state.rightCount + delta
        onBalanceChanged(left, right)
    }

    /**
     * Boton ¡Listo!: evalua el tablero actual. El borrador de texto es opcional;
     * si existe se usa como respuesta del nino, si no se envia "Listo".
     */
    suspend fun submitBoardCheck(draft: String? = null): TutorReply? {
        val text = draft?.trim()?.takeIf { it.isNotBlank() } ?: "Listo"
        return submitWithEvaluation(text)
    }

    /** Turno de texto del nino. Tambien evalua el tablero y la respuesta numerica. */
    suspend fun submitStudentTurn(text: String): TutorReply? {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return null
        return submitWithEvaluation(trimmed)
    }

    suspend fun registerVoiceTranscript(text: String): TutorReply? = submitStudentTurn(text)

    /**
     * Repeticion local: devuelve el ultimo mensaje de Haru sin red y sin mutar
     * el tablero ni el historial.
     */
    fun repeatHaru(): TutorReply? {
        val state = _state.value
        val text = state.lastHaruMessage.ifBlank { state.haruSubtitle }
        if (text.isBlank()) return null
        return TutorReply(
            emotion = HaruEmotion.fromTag(state.avatarEmotion),
            text = text,
        )
    }

    /** Turno inicial de ensenanza: siembra la conversacion sin contar como fallo. */
    suspend fun sendTeachingTurn(prompt: String): TutorReply? {
        if (_state.value.history.isNotEmpty()) return null
        val state = _state.value
        return sendTurn(
            studentText = prompt,
            accepted = false,
            eventText = null,
            objective = state.currentInstruction,
            lessonStage = state.stage,
            feedback = null,
        )
    }

    suspend fun saveProgressIfMastered(): Boolean {
        val state = _state.value
        if (state.mission == null || state.progressSaved || state.isSavingProgress) return false
        val mastered = state.isCompleted || state.stage == LessonStage.MASTERED
        if (!mastered) return false
        _state.update { it.copy(isSavingProgress = true) }
        progress.markComplete(state.levelId)
        val token = state.sessionToken
        if (token != null && bff != null) {
            bff.save(token)
        }
        _state.update { it.copy(isSavingProgress = false, progressSaved = true) }
        return true
    }

    fun nextLevelId(): String? = _state.value.nextLevelId

    fun currentContext(): TutorContext {
        val state = _state.value
        val mission = state.mission ?: LevelMission.NONE
        val unit = state.levelId.substringBefore('.').toIntOrNull() ?: 1
        return TutorContext(
            unidad = unit,
            titulo_unidad = "Nivel ${state.levelId}",
            nivel = state.levelId,
            titulo_nivel = "Clase conversacional",
            operacion = mission.description,
            enunciado = mission.description,
            respuesta_del_nino = "",
            diagnostico_error = "",
            pista_local = state.currentInstruction,
            pregunta_o_duda_del_nino = "",
            respuesta_aceptada = false,
            andamiaje = "guiado",
            objetivo_pedagogico = state.currentInstruction,
            intentos_fallidos = state.failedAttempts,
            conversation_history = state.history.takeLast(MAX_HISTORY),
            mission_id = mission.id.takeIf { it != "NONE" },
            lesson_stage = state.stage,
            board_event = state.lastBoardEvent.take(MAX_EVENT_TEXT).takeIf { it.isNotBlank() },
        )
    }

    private suspend fun submitWithEvaluation(text: String): TutorReply? {
        val state = _state.value
        val step = state.currentStep ?: return null
        val evaluation = evaluateCurrentStep(state, step, text)
        val accepted = evaluation.accepted
        val isLastStep = state.currentStepIndex >= state.totalSteps - 1
        val nextStep = if (accepted && !isLastStep) {
            state.mission?.steps?.getOrNull(state.currentStepIndex + 1)
        } else {
            null
        }
        val objective = when {
            accepted && isLastStep -> step.instruction
            accepted -> nextStep?.instruction ?: step.instruction
            else -> step.instruction
        }
        val lessonStage = when {
            accepted && isLastStep -> LessonStage.MASTERED
            accepted -> LessonStage.PRACTICING
            else -> state.stage
        }
        val feedback = when {
            accepted && isLastStep -> "¡Nivel dominado! Haru te felicita."
            accepted -> "¡Muy bien! Vamos al Reto ${state.currentStepIndex + 2}"
            else -> evaluation.feedback
        }

        // Avance determinista ANTES de la red: la UI nunca espera al tutor.
        _state.update { current ->
            applyDeterministicStep(current, accepted, isLastStep, nextStep, evaluation, feedback)
        }

        return sendTurn(
            studentText = text.take(MAX_TEXT),
            accepted = accepted,
            eventText = evaluation.eventText,
            objective = objective,
            lessonStage = lessonStage,
            feedback = feedback,
        )
    }

    /**
     * Unica fuente de verdad del avance. Se ejecuta antes de `tutor.ask`, de modo
     * que `applyReply` no pueda revertir el paso con una respuesta tardia.
     */
    private fun applyDeterministicStep(
        state: ConversationalClassUiState,
        accepted: Boolean,
        isLastStep: Boolean,
        nextStep: MissionStep?,
        evaluation: StepEvaluation,
        feedback: String,
    ): ConversationalClassUiState {
        val counting = state.mission?.boardType == MissionBoardType.OBJECTS_COUNT
        val advanced = accepted && nextStep != null
        val counted = when {
            advanced && counting -> emptySet()
            accepted && evaluation.markAllCounted && counting -> (0 until state.objectCount).toSet()
            else -> state.countedIndices
        }
        return state.copy(
            currentStepIndex = if (advanced) state.currentStepIndex + 1 else state.currentStepIndex,
            currentStep = nextStep ?: state.currentStep,
            currentInstruction = nextStep?.instruction ?: state.currentInstruction,
            instructionShort = nextStep?.instruction ?: state.instructionShort,
            objectCount = if (advanced && counting) nextStep.targetCount else state.objectCount,
            leftCount = if (advanced && !counting) nextStep.initialLeftCount else state.leftCount,
            rightCount = if (advanced && !counting) nextStep.initialRightCount else state.rightCount,
            boardTheme = nextStep?.theme ?: state.boardTheme,
            countedIndices = counted,
            highlightIndices = if (advanced) emptySet() else state.highlightIndices,
            lastBoardEvent = if (advanced) "" else state.lastBoardEvent,
            stage = when {
                accepted && isLastStep -> LessonStage.MASTERED
                accepted -> LessonStage.PRACTICING
                else -> state.stage
            },
            isCompleted = if (accepted && isLastStep) true else state.isCompleted,
            statusMessage = if (accepted && isLastStep) "Nivel dominado" else state.statusMessage,
            lastStepFeedback = feedback,
            failedAttempts = if (!accepted) state.failedAttempts + 1 else state.failedAttempts,
            isLoading = true,
            voicePhase = ClassVoicePhase.THINKING,
        )
    }

    private suspend fun sendTurn(
        studentText: String,
        accepted: Boolean,
        eventText: String?,
        objective: String,
        lessonStage: LessonStage,
        feedback: String?,
    ): TutorReply? {
        val state = _state.value
        val unit = state.levelId.substringBefore('.').toIntOrNull() ?: 1
        val requestTurns = (state.history + ConversationTurn.student(studentText.take(MAX_TEXT)))
            .takeLast(MAX_HISTORY)
        val context = TutorContext(
            unidad = unit,
            titulo_unidad = "Nivel ${state.levelId}",
            nivel = state.levelId,
            titulo_nivel = "Clase conversacional",
            operacion = state.mission?.description.orEmpty(),
            enunciado = state.currentInstruction,
            resultado_correcto_interno = "",
            respuesta_del_nino = studentText.take(MAX_TEXT),
            diagnostico_error = "",
            pista_local = state.currentInstruction,
            pregunta_o_duda_del_nino = studentText.take(MAX_TEXT),
            respuesta_aceptada = accepted,
            andamiaje = "guiado",
            objetivo_pedagogico = objective.take(MAX_OBJECTIVE_TEXT),
            intentos_fallidos = state.failedAttempts,
            conversation_history = requestTurns,
            mission_id = state.mission?.id?.takeIf { it != "NONE" },
            lesson_stage = lessonStage,
            board_event = eventText?.take(MAX_EVENT_TEXT),
        )
        _state.update {
            it.copy(
                isLoading = true,
                voicePhase = ClassVoicePhase.THINKING,
                lastStepFeedback = feedback ?: it.lastStepFeedback,
            )
        }
        val reply = try {
            tutor.ask(context)
        } catch (_: Exception) {
            localReply(context, lessonStage)
        }
        applyReply(reply = reply, studentText = studentText)
        return reply
    }

    private fun localReply(context: TutorContext, stage: LessonStage): TutorReply {
        val text = TutorReplyGuard.safeHint(context)
        return TutorReply(
            emotion = HaruEmotion.EMPATIA_SUAVE,
            text = text,
            socratic = TutorResponseSocratic(
                emocionAvatar = TutorAvatarEmotion.ANIMANDO,
                textoVoz = text,
                accionUi = TutorUiAction.NINGUNA,
                nivelPista = 1,
                etapaClase = stage,
            ),
        )
    }

    /**
     * El tutor solo aporta texto, emocion e historial. El paso, el tablero y el
     * estado de completado ya fueron decididos por [applyDeterministicStep]
     * antes de la llamada HTTP, por lo que aqui no se pueden revertir.
     */
    private fun applyReply(reply: TutorReply, studentText: String) {
        val socratic = reply.socratic
        _state.update { state ->
            val withStudent = ConversationTurn.student(studentText.take(MAX_TEXT))
            val history = (state.history + withStudent + ConversationTurn.haru(reply.text))
                .takeLast(MAX_HISTORY)
            val highlight = socratic?.comandoPizarra?.highlightIndices
                ?.filter { it >= 0 }
                ?.toSet()
                ?: state.highlightIndices
            state.copy(
                history = history,
                haruSubtitle = reply.text,
                lastHaruMessage = reply.text,
                avatarEmotion = socratic?.emocionAvatar?.wire ?: reply.emotion.tag,
                highlightIndices = highlight,
                voicePhase = ClassVoicePhase.SPEAKING,
                isLoading = false,
            )
        }
    }

    private fun evaluateCurrentStep(
        state: ConversationalClassUiState,
        step: MissionStep,
        text: String,
    ): StepEvaluation = when (state.mission?.boardType) {
        MissionBoardType.OBJECTS_COUNT -> {
            val target = step.targetCount
            val counted = state.countedIndices.size
            val spoken = parseStudentNumber(text)
            val accepted = counted == target || spoken == target
            StepEvaluation(
                accepted = accepted,
                feedback = if (accepted) {
                    "Contaste $target objetos. Muy bien."
                } else {
                    "Contaste $counted de $target. Toca los que faltan."
                },
                eventText = if (accepted) "all_counted:$target" else "counted:${counted}_of_$target",
                markAllCounted = spoken == target && counted != target,
            )
        }

        MissionBoardType.BALANCE_SCALE -> {
            val left = state.leftCount
            val right = state.rightCount
            val target = step.targetCount
            val accepted = when (step.success) {
                MissionSuccessCondition.EQUAL_TO_LEFT -> left == right && left == target
                MissionSuccessCondition.MATCH_TARGET_LEFT_RIGHT -> left == target && right == target
                MissionSuccessCondition.NONE -> false
            }
            StepEvaluation(
                accepted = accepted,
                feedback = if (accepted) {
                    "Balanza igualada en $target. Muy bien."
                } else {
                    "Pon $target en cada plato para igualar la balanza."
                },
                eventText = "balance_l${left}_r${right}_goal$target",
                markAllCounted = false,
            )
        }

        else -> StepEvaluation(false, "Sigue con la leccion.", null, false)
    }

    private fun parseStudentNumber(text: String): Int? {
        val clean = normalizeText(text)
        Regex("""\d+""").find(clean)?.value?.toIntOrNull()?.takeIf { it in 0..20 }?.let { return it }
        for (value in 0..20) {
            val word = normalizeText(NumberWords.word(value))
            if (Regex("\\b$word\\b").containsMatchIn(clean)) return value
        }
        return null
    }

    private fun normalizeText(value: String): String = value
        .lowercase()
        .replace('á', 'a')
        .replace('é', 'e')
        .replace('í', 'i')
        .replace('ó', 'o')
        .replace('ú', 'u')
        .trim()

    private fun computeNextLevelId(levelId: String): String? {
        val parts = levelId.split(".")
        val unit = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val local = parts.getOrNull(1)?.toIntOrNull() ?: return null
        return when {
            local < 10 -> "$unit.${local + 1}"
            unit < 5 -> "${unit + 1}.1"
            else -> null
        }
    }

    private data class StepEvaluation(
        val accepted: Boolean,
        val feedback: String,
        val eventText: String?,
        val markAllCounted: Boolean,
    )

    /** Escritura opcional al BFF reutilizando el token de sesion ya existente. */
    fun interface BffProgressWriter {
        suspend fun save(token: String)
    }

    private companion object {
        const val MAX_HISTORY = 8
        const val MAX_TEXT = 500
        const val MAX_OBJECTIVE_TEXT = 100
        const val MAX_EVENT_TEXT = 30
    }
}
