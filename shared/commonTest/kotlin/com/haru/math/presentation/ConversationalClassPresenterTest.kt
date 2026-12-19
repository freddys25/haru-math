package com.haru.math.presentation

import com.haru.math.domain.curriculum.MissionBoardType
import com.haru.math.domain.progress.ProgressRepository
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.LessonStage
import com.haru.math.domain.tutor.TutorAvatarEmotion
import com.haru.math.domain.tutor.TutorBoardCommand
import com.haru.math.domain.tutor.TutorClient
import com.haru.math.domain.tutor.TutorContext
import com.haru.math.domain.tutor.TutorReply
import com.haru.math.domain.tutor.TutorResponseSocratic
import com.haru.math.domain.tutor.TutorUiAction
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConversationalClassPresenterTest {

    @Test
    fun n1_start_uses_objects_board_and_local_taps_do_not_call_tutor() = runTest {
        val tutor = FakeTutor()
        val presenter = ConversationalClassPresenter(tutor, FakeProgress())

        presenter.start("1.1")
        assertEquals("N1", presenter.state.value.mission?.id)
        assertEquals(MissionBoardType.OBJECTS_COUNT, presenter.state.value.mission?.boardType)
        assertEquals(5, presenter.state.value.objectCount)

        presenter.onObjectTapped(0)
        presenter.onObjectTapped(2)

        assertEquals(0, tutor.calls)
        assertEquals("tapped_count:2", presenter.state.value.lastBoardEvent)
        assertEquals("OBJECTS_COUNT", presenter.state.value.boardCommand)
    }

    @Test
    fun n2_start_uses_balance_board_and_local_steps_do_not_call_tutor() = runTest {
        val tutor = FakeTutor()
        val presenter = ConversationalClassPresenter(tutor, FakeProgress())

        presenter.start("2.1")
        assertEquals("N2", presenter.state.value.mission?.id)
        assertEquals(MissionBoardType.BALANCE_SCALE, presenter.state.value.mission?.boardType)

        presenter.onBalanceStep(isLeft = true, delta = 3)
        presenter.onBalanceStep(isLeft = false, delta = 5)

        assertEquals(0, tutor.calls)
        assertEquals(3, presenter.state.value.leftCount)
        assertEquals(5, presenter.state.value.rightCount)
        assertEquals(
            "balance_left:3_right:5_state:right_heavy",
            presenter.state.value.lastBoardEvent,
        )
    }

    @Test
    fun tutor_request_carries_conversation_mission_stage_event_and_attempts() = runTest {
        val tutor = FakeTutor()
        val presenter = ConversationalClassPresenter(tutor, FakeProgress())
        presenter.start("1.1")
        presenter.onObjectTapped(0)
        presenter.onObjectTapped(1)

        presenter.submitStudentTurn("Hay tres manzanas")

        val context = tutor.lastContext
        assertEquals("N1", context?.mission_id)
        assertEquals(LessonStage.EXPLORING, context?.lesson_stage)
        assertEquals(1, context?.conversation_history?.size)
        assertEquals("STUDENT", context?.conversation_history?.first()?.role)
        assertEquals(0, context?.intentos_fallidos)
    }

    @Test
    fun history_is_a_rolling_window_of_eight_turns() = runTest {
        val tutor = FakeTutor()
        val presenter = ConversationalClassPresenter(tutor, FakeProgress())
        presenter.start("1.1")

        repeat(6) { index -> presenter.submitStudentTurn("Respuesta $index") }

        val history = presenter.state.value.history
        assertEquals(8, history.size)
        assertTrue(history.size <= 8)
        assertEquals("HARU", history.last().role)
        assertEquals("STUDENT", history[history.size - 2].role)
    }

    @Test
    fun board_command_from_tutor_is_applied_to_state() = runTest {
        val tutor = FakeTutor(
            reply = fakeReply(
                stage = LessonStage.EXPLORING,
                board = TutorBoardCommand(
                    boardType = MissionBoardType.OBJECTS_COUNT,
                    theme = "stars",
                    targetCount = 7,
                    highlightIndices = listOf(1, 3),
                    instructionShort = "Cuenta las estrellas",
                ),
            ),
        )
        val presenter = ConversationalClassPresenter(tutor, FakeProgress())
        presenter.start("1.1")

        presenter.submitStudentTurn("Muestra las estrellas")

        assertEquals(BoardTheme.STARS, presenter.state.value.boardTheme)
        assertEquals(7, presenter.state.value.objectCount)
        assertEquals(setOf(1, 3), presenter.state.value.highlightIndices)
        assertEquals("Cuenta las estrellas", presenter.state.value.instructionShort)
    }

    @Test
    fun mastered_reply_saves_progress_locally_and_through_bff() = runTest {
        val tutor = FakeTutor(reply = fakeReply(stage = LessonStage.MASTERED))
        val progress = FakeProgress()
        var savedTokens = 0
        val presenter = ConversationalClassPresenter(
            tutor = tutor,
            progress = progress,
            bff = ConversationalClassPresenter.BffProgressWriter { token ->
                assertEquals("token-1", token)
                savedTokens++
            },
        )
        presenter.start("1.1", sessionToken = "token-1")

        presenter.submitStudentTurn("Ya se contar")
        val saved = presenter.saveProgressIfMastered()

        assertTrue(saved)
        assertTrue("1.1" in progress.completed)
        assertEquals(1, savedTokens)
        assertTrue(presenter.state.value.progressSaved)
    }

    @Test
    fun network_error_preserves_board_state_and_keeps_history_bounded() = runTest {
        val tutor = FakeTutor(throwError = true)
        val presenter = ConversationalClassPresenter(tutor, FakeProgress())
        presenter.start("2.1")
        presenter.onBalanceChanged(4, 4)

        val reply = presenter.submitStudentTurn("Estan iguales")

        assertTrue(reply?.text?.isNotBlank() == true)
        assertEquals(4, presenter.state.value.leftCount)
        assertEquals(4, presenter.state.value.rightCount)
        assertEquals("balance_left:4_right:4_state:equal", presenter.state.value.lastBoardEvent)
        assertTrue(presenter.state.value.history.size <= 8)
        assertFalse(presenter.state.value.progressSaved)
    }

    private class FakeTutor(
        private val reply: TutorReply = fakeReply(),
        private val throwError: Boolean = false,
    ) : TutorClient {
        var calls: Int = 0
            private set
        var lastContext: TutorContext? = null
            private set

        override suspend fun ask(context: TutorContext): TutorReply {
            calls++
            lastContext = context
            if (throwError) error("network down")
            return reply
        }
    }

    private class FakeProgress : ProgressRepository {
        val completed = linkedSetOf<String>()

        override fun completed(): Set<String> = completed.toSet()
        override fun isComplete(nodeId: String): Boolean = nodeId in completed
        override fun markComplete(nodeId: String) {
            completed.add(nodeId)
        }
        override fun reset() {
            completed.clear()
        }
    }
}

private fun fakeReply(
    stage: LessonStage = LessonStage.EXPLORING,
    board: TutorBoardCommand? = null,
): TutorReply = TutorReply(
    emotion = HaruEmotion.EXPLICANDO,
    text = "Muy bien, sigamos.",
    socratic = TutorResponseSocratic(
        emocionAvatar = TutorAvatarEmotion.EXPLICANDO,
        textoVoz = "Muy bien, sigamos.",
        accionUi = TutorUiAction.NINGUNA,
        nivelPista = 1,
        etapaClase = stage,
        comandoPizarra = board,
    ),
)
