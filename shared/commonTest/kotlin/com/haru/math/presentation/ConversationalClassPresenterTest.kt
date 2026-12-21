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
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ConversationalClassPresenterTest {

    @Test
    fun n1_start_uses_objects_board_and_local_taps_do_not_call_tutor() = runTest {
        val tutor = FakeTutor()
        val presenter = ConversationalClassPresenter(tutor, FakeProgress())

        presenter.start("1.1")
        assertEquals("N1", presenter.state.value.mission?.id)
        assertEquals(MissionBoardType.OBJECTS_COUNT, presenter.state.value.mission?.boardType)
        assertEquals(3, presenter.state.value.objectCount)
        assertEquals(0, presenter.state.value.currentStepIndex)
        assertEquals(3, presenter.state.value.totalSteps)
        assertTrue(presenter.state.value.currentInstruction.contains("3 manzanas"))

        presenter.onObjectTapped(0)
        presenter.onObjectTapped(2)

        assertEquals(0, tutor.calls)
        assertEquals(2, presenter.state.value.countedIndices.size)
        assertEquals("counted:2_of_3", presenter.state.value.lastBoardEvent)
        assertEquals("OBJECTS_COUNT", presenter.state.value.boardCommand)
    }

    @Test
    fun n2_start_uses_balance_board_with_preloaded_left_plate() = runTest {
        val tutor = FakeTutor()
        val presenter = ConversationalClassPresenter(tutor, FakeProgress())

        presenter.start("2.1")
        assertEquals("N2", presenter.state.value.mission?.id)
        assertEquals(MissionBoardType.BALANCE_SCALE, presenter.state.value.mission?.boardType)
        assertEquals(3, presenter.state.value.leftCount)
        assertEquals(2, presenter.state.value.rightCount)
        assertTrue(presenter.state.value.currentInstruction.contains("pon 1 en el plato derecho"))

        presenter.onBalanceStep(isLeft = false, delta = 1)

        assertEquals(0, tutor.calls)
        assertEquals(3, presenter.state.value.leftCount)
        assertEquals(3, presenter.state.value.rightCount)
        assertEquals("balance_l3_r3_goal3", presenter.state.value.lastBoardEvent)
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
        assertEquals(LessonStage.PRACTICING, context?.lesson_stage)
        assertTrue(context?.respuesta_aceptada == true)
        assertEquals("all_counted:3", context?.board_event)
        assertEquals("Toca 4 estrellas y pulsa ¡Listo!", context?.objetivo_pedagogico)
        assertEquals(1, context?.conversation_history?.size)
        assertEquals("STUDENT", context?.conversation_history?.first()?.role)
        assertEquals(0, context?.intentos_fallidos)
        assertEquals(1, presenter.state.value.currentStepIndex)
    }

    @Test
    fun history_is_a_rolling_window_of_eight_turns() = runTest {
        val tutor = FakeTutor()
        val presenter = ConversationalClassPresenter(tutor, FakeProgress())
        presenter.start("1.1")

        repeat(6) { index -> presenter.submitStudentTurn(('a' + index).toString()) }

        val history = presenter.state.value.history
        assertEquals(8, history.size)
        assertTrue(history.size <= 8)
        assertEquals("HARU", history.last().role)
        assertEquals("STUDENT", history[history.size - 2].role)
    }

    @Test
    fun board_command_does_not_overwrite_the_deterministic_step() = runTest {
        val tutor = FakeTutor(
            reply = fakeReply(
                stage = LessonStage.EXPLORING,
                board = TutorBoardCommand(
                    boardType = MissionBoardType.OBJECTS_COUNT,
                    theme = "stars",
                    targetCount = 7,
                    leftCount = 9,
                    rightCount = 9,
                    highlightIndices = listOf(1, 3),
                    instructionShort = "Cuenta las estrellas",
                ),
            ),
        )
        val presenter = ConversationalClassPresenter(tutor, FakeProgress())
        presenter.start("1.1")

        presenter.submitStudentTurn("Mira la pizarra")

        assertEquals(BoardTheme.APPLES, presenter.state.value.boardTheme)
        assertEquals(3, presenter.state.value.objectCount)
        assertEquals(0, presenter.state.value.leftCount)
        assertEquals(0, presenter.state.value.rightCount)
        assertTrue(presenter.state.value.currentInstruction.contains("3 manzanas"))
        assertEquals(setOf(1, 3), presenter.state.value.highlightIndices)
    }

    @Test
    fun n1_three_steps_reach_mastered_and_save_progress() = runTest {
        val tutor = FakeTutor()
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

        repeat(3) { stepIndex ->
            val target = presenter.state.value.currentStep?.targetCount
            assertNotNull(target)
            repeat(target) { index -> presenter.onObjectTapped(index) }
            presenter.submitBoardCheck()

            assertEquals(
                if (stepIndex == 2) LessonStage.MASTERED else LessonStage.PRACTICING,
                presenter.state.value.stage,
            )
        }

        assertTrue(presenter.state.value.isCompleted)
        assertEquals(2, presenter.state.value.currentStepIndex)
        assertEquals("1.2", presenter.state.value.nextLevelId)
        assertTrue(presenter.saveProgressIfMastered())
        assertTrue("1.1" in progress.completed)
        assertEquals(1, savedTokens)
        assertTrue(presenter.state.value.progressSaved)
    }

    @Test
    fun n1_incomplete_board_keeps_the_step() = runTest {
        val tutor = FakeTutor()
        val presenter = ConversationalClassPresenter(tutor, FakeProgress())
        presenter.start("1.1")
        presenter.onObjectTapped(0)

        presenter.submitBoardCheck()

        assertEquals(0, presenter.state.value.currentStepIndex)
        assertEquals(1, presenter.state.value.countedIndices.size)
        assertEquals(3, presenter.state.value.objectCount)
        assertEquals(1, presenter.state.value.failedAttempts)
        assertFalse(presenter.state.value.isCompleted)
        assertTrue(presenter.state.value.lastStepFeedback.orEmpty().contains("1 de 3"))
    }

    @Test
    fun n2_three_steps_reach_mastered_and_save_progress() = runTest {
        val tutor = FakeTutor()
        val progress = FakeProgress()
        val presenter = ConversationalClassPresenter(tutor, progress)
        presenter.start("2.1")

        repeat(3) {
            val step = presenter.state.value.currentStep
            assertNotNull(step)
            presenter.onBalanceChanged(step.initialLeftCount, step.initialRightCount)
            presenter.onBalanceChanged(step.targetCount, step.targetCount)
            presenter.submitBoardCheck()
        }

        assertEquals(LessonStage.MASTERED, presenter.state.value.stage)
        assertTrue(presenter.state.value.isCompleted)
        assertEquals(2, presenter.state.value.currentStepIndex)
        assertEquals("2.2", presenter.state.value.nextLevelId)
        assertTrue(presenter.saveProgressIfMastered())
        assertTrue("2.1" in progress.completed)
    }

    @Test
    fun n2_unbalanced_board_keeps_the_step() = runTest {
        val tutor = FakeTutor()
        val presenter = ConversationalClassPresenter(tutor, FakeProgress())
        presenter.start("2.1")
        presenter.onBalanceChanged(3, 1)

        presenter.submitBoardCheck()

        assertEquals(0, presenter.state.value.currentStepIndex)
        assertEquals(3, presenter.state.value.leftCount)
        assertEquals(1, presenter.state.value.rightCount)
        assertEquals(1, presenter.state.value.failedAttempts)
        assertFalse(presenter.state.value.isCompleted)
    }

    @Test
    fun repeat_haru_does_not_call_tutor_or_mutate_the_board() = runTest {
        val tutor = FakeTutor()
        val presenter = ConversationalClassPresenter(tutor, FakeProgress())
        presenter.start("1.1")
        presenter.onObjectTapped(0)
        presenter.submitStudentTurn("Hola")
        val callsAfterTurn = tutor.calls
        val historySize = presenter.state.value.history.size
        val lastMessage = presenter.state.value.lastHaruMessage

        val reply = presenter.repeatHaru()

        assertEquals(lastMessage, reply?.text)
        assertEquals(callsAfterTurn, tutor.calls)
        assertEquals(historySize, presenter.state.value.history.size)
        assertEquals(1, presenter.state.value.countedIndices.size)
        assertEquals(3, presenter.state.value.objectCount)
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
        assertEquals("balance_l4_r4_goal3", presenter.state.value.lastBoardEvent)
        assertTrue(presenter.state.value.history.size <= 8)
        assertFalse(presenter.state.value.progressSaved)
    }

    @Test
    fun qa_written_three_advances_before_a_practicing_reply_and_never_reverts() = runTest {
        val tutor = FakeTutor(reply = fakeReply(stage = LessonStage.PRACTICING))
        var presenterRef: ConversationalClassPresenter? = null
        var indexWhenTutorAsked = -1
        var instructionWhenTutorAsked = ""
        tutor.onAsk = {
            val current = checkNotNull(presenterRef)
            indexWhenTutorAsked = current.state.value.currentStepIndex
            instructionWhenTutorAsked = current.state.value.currentInstruction
        }
        val presenter = ConversationalClassPresenter(tutor, FakeProgress())
        presenterRef = presenter
        presenter.start("1.1")

        presenter.submitBoardCheck("3")

        assertEquals(1, indexWhenTutorAsked)
        assertEquals(1, presenter.state.value.currentStepIndex)
        assertEquals(4, presenter.state.value.objectCount)
        assertTrue(instructionWhenTutorAsked.contains("4 estrellas"))
        assertTrue(presenter.state.value.currentInstruction.contains("4 estrellas"))
        assertEquals(BoardTheme.STARS, presenter.state.value.boardTheme)
        assertEquals(0, presenter.state.value.countedIndices.size)
        assertEquals(LessonStage.PRACTICING, presenter.state.value.stage)
        assertFalse(presenter.state.value.isCompleted)
    }

    @Test
    fun qa_n1_three_steps_advance_without_reverting_and_save_progress() = runTest {
        val tutor = FakeTutor(reply = fakeReply(stage = LessonStage.PRACTICING))
        val progress = FakeProgress()
        val presenter = ConversationalClassPresenter(tutor, progress)
        presenter.start("1.1")

        repeat(3) { index -> presenter.onObjectTapped(index) }
        presenter.submitBoardCheck()
        assertEquals(1, presenter.state.value.currentStepIndex)
        assertEquals(4, presenter.state.value.objectCount)
        assertTrue(presenter.state.value.currentInstruction.contains("4 estrellas"))

        presenter.submitBoardCheck("4")
        assertEquals(2, presenter.state.value.currentStepIndex)
        assertEquals(5, presenter.state.value.objectCount)
        assertTrue(presenter.state.value.currentInstruction.contains("5 mangos"))

        repeat(5) { index -> presenter.onObjectTapped(index) }
        presenter.submitBoardCheck()

        assertEquals(2, presenter.state.value.currentStepIndex)
        assertEquals(LessonStage.MASTERED, presenter.state.value.stage)
        assertTrue(presenter.state.value.isCompleted)
        assertTrue(presenter.state.value.lastStepFeedback.orEmpty().contains("Nivel dominado"))
        assertTrue(presenter.saveProgressIfMastered())
        assertTrue("1.1" in progress.completed)
    }

    @Test
    fun qa_incomplete_count_gives_a_hint_and_keeps_listo_actionable() = runTest {
        val tutor = FakeTutor(reply = fakeReply(stage = LessonStage.EXPLORING))
        val presenter = ConversationalClassPresenter(tutor, FakeProgress())
        presenter.start("1.1")
        presenter.onObjectTapped(0)

        val reply = presenter.submitBoardCheck()

        assertNotNull(reply)
        assertEquals(0, presenter.state.value.currentStepIndex)
        assertEquals(1, presenter.state.value.countedIndices.size)
        assertEquals(3, presenter.state.value.objectCount)
        assertTrue(presenter.state.value.lastStepFeedback.orEmpty().contains("1 de 3"))
        assertFalse(tutor.lastContext?.respuesta_aceptada == true)
        assertFalse(presenter.state.value.isLoading)
    }

    @Test
    fun web_blank_listo_advances_first_step_in_n1_and_n2_when_tutor_fails() = runTest {
        val presenter = ConversationalClassPresenter(FakeTutor(throwError = true), FakeProgress())

        presenter.start("1.1")
        repeat(3) { index -> presenter.onObjectTapped(index) }
        presenter.submitBoardCheck("")

        assertEquals(1, presenter.state.value.currentStepIndex)
        assertEquals(4, presenter.state.value.objectCount)
        assertFalse(presenter.state.value.isLoading)
        assertFalse(presenter.state.value.isCompleted)

        presenter.start("2.1")
        val target = checkNotNull(presenter.state.value.currentStep?.targetCount)
        presenter.onBalanceChanged(target, target)
        presenter.submitBoardCheck("")

        assertEquals(1, presenter.state.value.currentStepIndex)
        val nextStep = checkNotNull(presenter.state.value.currentStep)
        assertEquals(nextStep.initialLeftCount, presenter.state.value.leftCount)
        assertEquals(nextStep.initialRightCount, presenter.state.value.rightCount)
        assertFalse(presenter.state.value.isLoading)
    }

    @Test
    fun web_blank_listo_completes_n1_and_n2_without_network() = runTest {
        val progress = FakeProgress()
        val presenter = ConversationalClassPresenter(FakeTutor(throwError = true), progress)

        presenter.start("1.1")
        repeat(3) {
            val target = checkNotNull(presenter.state.value.currentStep?.targetCount)
            repeat(target) { index -> presenter.onObjectTapped(index) }
            presenter.submitBoardCheck("")
        }
        assertTrue(presenter.state.value.isCompleted)
        assertEquals("1.2", presenter.state.value.nextLevelId)

        presenter.start("2.1")
        repeat(3) {
            val target = checkNotNull(presenter.state.value.currentStep?.targetCount)
            presenter.onBalanceChanged(target, target)
            presenter.submitBoardCheck("")
        }
        assertTrue(presenter.state.value.isCompleted)
        assertEquals("2.2", presenter.state.value.nextLevelId)
        assertTrue(presenter.saveProgressIfMastered())
        assertTrue("2.1" in progress.completed)
    }

    private class FakeTutor(
        private val reply: TutorReply = fakeReply(),
        private val throwError: Boolean = false,
        var onAsk: (() -> Unit)? = null,
    ) : TutorClient {
        var calls: Int = 0
            private set
        var lastContext: TutorContext? = null
            private set

        override suspend fun ask(context: TutorContext): TutorReply {
            calls++
            lastContext = context
            onAsk?.invoke()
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
    text: String = "Muy bien, sigamos.",
    board: TutorBoardCommand? = null,
): TutorReply = TutorReply(
    emotion = HaruEmotion.EXPLICANDO,
    text = text,
    socratic = TutorResponseSocratic(
        emocionAvatar = TutorAvatarEmotion.EXPLICANDO,
        textoVoz = text,
        accionUi = TutorUiAction.NINGUNA,
        nivelPista = 1,
        etapaClase = stage,
        comandoPizarra = board,
    ),
)
