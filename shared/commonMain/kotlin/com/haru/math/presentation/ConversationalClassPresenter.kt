package com.haru.math.presentation

import com.haru.math.domain.curriculum.LevelMission
import com.haru.math.domain.curriculum.MissionBoardType
import com.haru.math.domain.progress.ProgressRepository
import com.haru.math.domain.tutor.BoardEvent
import com.haru.math.domain.tutor.ConversationTurn
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.LessonStage
import com.haru.math.domain.tutor.TutorAvatarEmotion
import com.haru.math.domain.tutor.TutorBoardCommand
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
 * El tablero se mueve solo con estado local. El tutor remoto se invoca
 * exclusivamente en los turnos pedagogicos (enseno inicial, voz del nino o
 * respuestas/confirmaciones), nunca en cada toque rapido de objeto ni en cada
 * pulsacion de + o -.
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
        val counting = mission.boardType == MissionBoardType.OBJECTS_COUNT
        _state.value = ConversationalClassUiState(
            mission = mission,
            levelId = levelId,
            boardTheme = if (counting) BoardTheme.APPLES else BoardTheme.STARS,
            objectCount = if (counting) 5 else 0,
            sessionToken = sessionToken,
            haruSubtitle = if (counting) {
                "Cuenta los objetos y dime cuantos hay."
            } else {
                "Usa la balanza para comparar los dos lados."
            },
            instructionShort = if (counting) {
                "Toca cada objeto para contar"
            } else {
                "Anade objetos a cada platillo"
            },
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
        if (index !in 0 until state.objectCount) return
        val counted = state.countedIndices + index
        val allCounted = counted.size >= state.objectCount
        val event = if (allCounted) {
            "all_counted:${state.objectCount}"
        } else {
            "tapped_count:${counted.size}"
        }
        _state.update {
            it.copy(
                countedIndices = counted,
                lastBoardEvent = event,
                boardCommand = "OBJECTS_COUNT",
                stage = if (allCounted) LessonStage.PRACTICING else LessonStage.EXPLORING,
            )
        }
    }

    fun onCountChanged(delta: Int) {
        val state = _state.value
        if (state.mission?.boardType != MissionBoardType.OBJECTS_COUNT) return
        val next = (state.objectCount + delta).coerceIn(0, 20)
        _state.update {
            it.copy(
                objectCount = next,
                countedIndices = emptySet(),
                boardCommand = "OBJECTS_COUNT",
            )
        }
    }

    fun onBalanceChanged(left: Int, right: Int) {
        val state = _state.value
        if (state.mission?.boardType != MissionBoardType.BALANCE_SCALE) return
        val safeLeft = left.coerceIn(0, 20)
        val safeRight = right.coerceIn(0, 20)
        val balanceState = when {
            safeLeft == safeRight -> "equal"
            safeLeft > safeRight -> "left_heavy"
            else -> "right_heavy"
        }
        _state.update {
            it.copy(
                leftCount = safeLeft,
                rightCount = safeRight,
                lastBoardEvent = "balance_left:$safeLeft" +
                    "_right:$safeRight" +
                    "_state:$balanceState",
                boardCommand = "BALANCE_SCALE",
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
     * Envía un turno del niño al tutor con el evento de tablero acumulado.
     * Ninguna de las funciones locales anteriores llama a la red.
     */
    suspend fun submitStudentTurn(text: String): TutorReply? {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return null
        val state = _state.value
        val mission = state.mission ?: return null
        val unit = state.levelId.substringBefore('.').toIntOrNull() ?: 1
        val event = parseBoardEvent(state.lastBoardEvent)
        val requestTurns = (state.history + ConversationTurn.student(trimmed)).takeLast(MAX_HISTORY)
        val context = TutorContext(
            unidad = unit,
            titulo_unidad = "Nivel ${state.levelId}",
            nivel = state.levelId,
            titulo_nivel = "Clase conversacional",
            operacion = mission.description,
            enunciado = mission.description,
            resultado_correcto_interno = "",
            respuesta_del_nino = trimmed.take(MAX_TEXT),
            diagnostico_error = "",
            pista_local = state.instructionShort,
            pregunta_o_duda_del_nino = trimmed.take(MAX_TEXT),
            respuesta_aceptada = false,
            andamiaje = "guiado",
            objetivo_pedagogico = mission.description,
            intentos_fallidos = state.failedAttempts,
            conversation_history = requestTurns,
            mission_id = mission.id,
            lesson_stage = state.stage,
            board_event = event,
        )
        _state.update { it.copy(voicePhase = ClassVoicePhase.THINKING) }
        val reply = try {
            tutor.ask(context)
        } catch (_: Exception) {
            val boardCmd = TutorBoardCommand(
                boardType = state.mission?.boardType ?: MissionBoardType.OBJECTS_COUNT,
                leftCount = state.leftCount,
                rightCount = state.rightCount,
                targetCount = state.objectCount,
                highlightIndices = state.highlightIndices.toList(),
                instructionShort = state.instructionShort,
            )
            TutorReply(
                emotion = HaruEmotion.EMPATIA_SUAVE,
                text = TutorReplyGuard.safeHint(context),
                socratic = TutorResponseSocratic(
                    emocionAvatar = TutorAvatarEmotion.ANIMANDO,
                    textoVoz = TutorReplyGuard.safeHint(context),
                    accionUi = TutorUiAction.NINGUNA,
                    nivelPista = 1,
                    etapaClase = state.stage,
                    comandoPizarra = boardCmd,
                ),
            )
        }
        applyReply(reply, trimmed)
        return reply
    }

    suspend fun registerVoiceTranscript(text: String): TutorReply? = submitStudentTurn(text)

    /** Turno inicial de ensenanza: siembra la conversacion y aplica la respuesta de Haru. */
    suspend fun sendTeachingTurn(prompt: String): TutorReply? {
        if (_state.value.history.isNotEmpty()) return null
        return submitStudentTurn(prompt)
    }

    /** Repeticion: se reenvia el ultimo texto de Haru para que vuelva a hablar. */
    suspend fun repeatHaru(): TutorReply? {
        val lastHaru = _state.value.history.lastOrNull { it.role == "HARU" }?.text
            ?: _state.value.haruSubtitle
        if (lastHaru.isBlank()) return null
        return submitStudentTurn("Repite, por favor")
    }

    suspend fun saveProgressIfMastered(): Boolean {
        val state = _state.value
        if (state.mission == null || state.progressSaved || state.isSavingProgress) return false
        val socraticStage = state.history.lastHaruStage()
        val mastered = state.stage == LessonStage.MASTERED || socraticStage == LessonStage.MASTERED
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
            pista_local = state.instructionShort,
            pregunta_o_duda_del_nino = "",
            respuesta_aceptada = false,
            andamiaje = "guiado",
            objetivo_pedagogico = mission.description,
            intentos_fallidos = state.failedAttempts,
            conversation_history = state.history.takeLast(MAX_HISTORY),
            mission_id = mission.id.takeIf { it != "NONE" },
            lesson_stage = state.stage,
            board_event = parseBoardEvent(state.lastBoardEvent),
        )
    }

    private fun applyReply(reply: TutorReply, studentText: String) {
        val socratic = reply.socratic
        val stage = socratic?.etapaClase ?: inferStage(studentText)
        val board = socratic?.comandoPizarra
        _state.update { state ->
            val withStudent = if (studentText.isBlank()) {
                state.history
            } else {
                state.history + ConversationTurn.student(studentText.take(MAX_TEXT))
            }
            val history = (withStudent + ConversationTurn.haru(reply.text)).takeLast(MAX_HISTORY)
            val newTheme = board?.theme?.let { BoardTheme.fromWire(it) }
            val toleratedStage = tolerateBackwardStage(state.stage, stage)
            val mastered = toleratedStage == LessonStage.MASTERED
            state.copy(
                history = history,
                haruSubtitle = reply.text,
                avatarEmotion = socratic?.emocionAvatar?.wire ?: reply.emotion.tag,
                stage = toleratedStage,
                statusMessage = if (mastered) "Nivel dominado" else state.statusMessage,
                boardTheme = newTheme ?: state.boardTheme,
                objectCount = board?.targetCount?.coerceIn(0, 20) ?: state.objectCount,
                leftCount = board?.leftCount?.coerceIn(0, 20) ?: state.leftCount,
                rightCount = board?.rightCount?.coerceIn(0, 20) ?: state.rightCount,
                highlightIndices = board?.highlightIndices?.filter { it in 0..19 }?.toSet()
                    ?: state.highlightIndices,
                instructionShort = board?.instructionShort ?: state.instructionShort,
                boardCommand = board?.boardType?.name ?: state.boardCommand,
                failedAttempts = if (stage == LessonStage.PRACTICING) state.failedAttempts + 1 else state.failedAttempts,
                voicePhase = ClassVoicePhase.SPEAKING,
            )
        }
    }

    private fun inferStage(studentText: String): LessonStage {
        val text = studentText.lowercase()
        return when {
            text.contains("domin") || text.contains("listo") || text.contains("termin") -> LessonStage.MASTERED
            text.contains("pract") || text.contains("otra vez") -> LessonStage.PRACTICING
            else -> LessonStage.EXPLORING
        }
    }

    private fun tolerateBackwardStage(current: LessonStage, incoming: LessonStage): LessonStage {
        val order = listOf(
            LessonStage.TEACHING,
            LessonStage.EXPLORING,
            LessonStage.PRACTICING,
            LessonStage.MASTERED,
        )
        return if (incoming.ordinal >= current.ordinal) incoming else current
    }

    private fun List<ConversationTurn>.lastHaruStage(): LessonStage? {
        val text = lastOrNull { it.role == "HARU" }?.text?.lowercase() ?: return null
        return when {
            text.contains("domin") || text.contains("excelente") -> LessonStage.MASTERED
            else -> null
        }
    }

    private fun parseBoardEvent(value: String): BoardEvent? = when {
        value.startsWith("all_counted:") -> BoardEvent.COUNT_COMPLETED
        value.startsWith("tapped_count:") -> BoardEvent.OBJECT_PLACED
        value.contains("_state:equal") -> BoardEvent.SCALE_BALANCED
        value.contains("_state:left_heavy") -> BoardEvent.SCALE_TIPPED_LEFT
        value.contains("_state:right_heavy") -> BoardEvent.SCALE_TIPPED_RIGHT
        else -> null
    }

    /** Escritura opcional al BFF reutilizando el token de sesion ya existente. */
    fun interface BffProgressWriter {
        suspend fun save(token: String)
    }

    private companion object {
        const val MAX_HISTORY = 8
        const val MAX_TEXT = 500
    }
}
