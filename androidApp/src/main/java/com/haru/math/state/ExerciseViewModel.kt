package com.haru.math.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haru.math.BuildConfig
import com.haru.math.domain.tutor.SpeechInput
import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.tutor.AvatarController
import com.haru.math.domain.tutor.VoiceOutput
import com.haru.math.graphics.InkPoint
import com.haru.math.graphics.InkSubmission
import com.haru.math.presentation.DebugLog
import com.haru.math.presentation.ExercisePresenter
import com.haru.math.presentation.ExerciseUiState
import com.haru.math.presentation.VoiceConversationPresenter
import kotlinx.coroutines.launch

/**
 * Wrapper Android ViewModel que delega toda la logica al presenter multiplataforma.
 * Mantiene compatibilidad con el flujo de QA y el ViewModel original.
 */
class ExerciseViewModel(
    private val curriculum: CurriculumRepository,
    private val math: com.haru.math.domain.math.MathEvaluationEngine,
    private val tutor: com.haru.math.domain.tutor.TutorClient,
    private val progress: com.haru.math.domain.progress.ProgressRepository,
    private val avatar: AvatarController,
    private val voice: VoiceOutput,
    private val speechInput: SpeechInput,
    private val recognizerProvider: () -> com.haru.math.graphics.InkRecognizer = {
        com.haru.math.graphics.TemplateInkRecognizer()
    },
    private val promptBuilder: com.haru.math.domain.tutor.HaruPromptBuilder = com.haru.math.domain.tutor.HaruPromptBuilder(),
) : ViewModel() {

    var state by mutableStateOf(ExerciseUiState())
        private set

    /**
     * Presentador multiplataforma compartido. Se expone para que la UI comun de
     * `:shared` (por ejemplo `LessonScreen`) consuma la misma instancia sin
     * duplicar estado ni logica entre Android y Web.
     */
    val presenter = ExercisePresenter(
        curriculum = curriculum,
        math = math,
        tutor = tutor,
        progress = progress,
        avatar = avatar,
        voice = voice,
        conversation = VoiceConversationPresenter(
            speechInput = speechInput,
            voiceOutput = voice,
            avatar = avatar,
            tutor = tutor,
        ),
        scope = viewModelScope,
        recognizer = recognizerProvider(),
        promptBuilder = promptBuilder,
        isDebug = { BuildConfig.DEBUG },
    )

    init {
        presenter.uiState.value.let { state = it }
        observeState()
    }

    private fun observeState() {
        viewModelScope.launch {
            presenter.uiState.collect { newState ->
                state = newState
            }
        }
    }

    // Delegacion de metodos al presenter

    fun reiniciarConteo() = presenter.reiniciarConteo()

    fun speakWelcome(levelIdRaw: String) = presenter.speakWelcome(levelIdRaw)

    fun speakExercisePrompt() = presenter.speakExercisePrompt()

    fun explainZero() = presenter.explainZero()

    fun load(levelIdRaw: String) = presenter.load(levelIdRaw)

    fun onStrokes(submission: InkSubmission) = presenter.onStrokes(submission)

    fun onStrokeEnd(submission: InkSubmission) = presenter.onStrokeEnd(submission)

    fun onFinger(point: InkPoint) = presenter.onFinger(point)

    fun onStageElementTapped(value: Int) = presenter.onStageElementTapped(value)

    fun onObjectTapped(count: Int) = presenter.onObjectTapped(count)

    fun onAnswerChanged(value: String) = presenter.onAnswerChanged(value)

    fun toggleSign() = presenter.toggleSign()

    fun clear() = presenter.clear()

    fun nextAttempt() = presenter.nextAttempt()

    fun check() = presenter.check()

    fun debugSolveCurrent(): Boolean = presenter.debugSolveCurrent()

    fun requestHint() = presenter.requestHint()

    fun onVoicePermissionDenied() = presenter.onVoicePermissionDenied()

    fun startDirectVoice() = presenter.startDirectVoice()

    fun askVoiceQuestion() = presenter.askVoiceQuestion()

    fun debugTutorContext(question: String): com.haru.math.domain.tutor.TutorContext =
        presenter.debugTutorContext(question)
}