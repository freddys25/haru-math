package com.haru.math.presentation

import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.tutor.TutorUiAction
import com.haru.math.domain.curriculum.LevelId
import com.haru.math.domain.curriculum.NodeType
import com.haru.math.domain.math.EvaluationResult
import com.haru.math.domain.math.Exercise
import com.haru.math.domain.math.MathEvaluationEngine
import com.haru.math.domain.math.VisualKind
import com.haru.math.domain.progress.ProgressRepository
import com.haru.math.domain.tutor.AvatarController
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.HaruPromptBuilder
import com.haru.math.domain.tutor.TutorClient
import com.haru.math.domain.tutor.TutorContext
import com.haru.math.domain.tutor.TutorReply
import com.haru.math.domain.tutor.VoiceOutput
import com.haru.math.graphics.DigitRecognizer
import com.haru.math.graphics.InkPoint
import com.haru.math.graphics.InkRecognizer
import com.haru.math.graphics.InkSubmission
import com.haru.math.graphics.TemplateInkRecognizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Presentador compartido del ejercicio y la pizarra.
 * Desacoplado de Android ViewModel para soportar Kotlin Multiplatform (Android + Web).
 */
class ExercisePresenter(
    private val curriculum: CurriculumRepository,
    private val math: MathEvaluationEngine,
    private val tutor: TutorClient,
    private val progress: ProgressRepository,
    private val avatar: AvatarController,
    private val voice: VoiceOutput,
    private val conversation: VoiceConversationPresenter,
    private val scope: CoroutineScope,
    private val recognizer: InkRecognizer = TemplateInkRecognizer(),
    private val promptBuilder: HaruPromptBuilder = HaruPromptBuilder(),
    private val isDebug: () -> Boolean = { false },
) {
    private val _uiState = MutableStateFlow(ExerciseUiState())
    val uiState: StateFlow<ExerciseUiState> = _uiState.asStateFlow()

    private var autoCheckJob: Job? = null
    private var advanceJob: Job? = null
    private var welcomeFallbackJob: Job? = null
    private var strategicTipJob: Job? = null
    private var tipShownFor: String? = null

    fun reiniciarConteo() {
        _uiState.update { it.copy(countedIndices = emptySet(), objetosContados = 0) }
    }

    private fun speak(text: String, emotion: HaruEmotion, onDone: () -> Unit = {}) {
        _uiState.update { it.copy(spokenText = text, haruBubbleText = text) }
        avatar.setEmotion(emotion)
        if (isDebug()) {
            DebugLog.i("HARU_SPEAK voice=${voice::class.qualifiedName} emotion=${emotion.name} text=$text")
        }
        voice.speak(
            text = text,
            emotion = emotion,
            onAmplitude = { amplitude -> avatar.setMouthAmplitude(amplitude) },
            onDone = onDone,
        )
    }

    private fun logQaState(event: String) {
        if (!isDebug()) return
        val state = _uiState.value
        val exercise = state.exercise ?: return
        val globalLevel = (exercise.levelId.unit - 1) * 10 + exercise.levelId.level
        DebugLog.i(
            "HARU_QA_STATE: level=$globalLevel ex=${state.attempt + 1} " +
                "expected=${exercise.expectedResult} recognized=${state.recognition.orEmpty()} " +
                "answer=${state.answer} solved=${state.solvedInLesson}/${state.lessonTotal} " +
                "completed=${state.lessonCompleted} scaffold=${exercise.scaffold.name} " +
                "recognizer=${recognizer.name} event=$event"
        )
    }

    fun speakWelcome(levelIdRaw: String) {
        val level = LevelId.from(levelIdRaw).level
        val welcome = promptBuilder.welcome(level)
        welcomeFallbackJob?.cancel()
        speak(welcome, HaruEmotion.ANIMO_CURIOSO) {
            welcomeFallbackJob?.cancel()
            speakExercisePrompt()
        }
        welcomeFallbackJob = scope.launch {
            delay(6_000)
            if (_uiState.value.spokenText == welcome) speakExercisePrompt()
        }
    }

    fun speakExercisePrompt() {
        val exercise = _uiState.value.exercise ?: return
        val pedagogy = exercise.pedagogy
        val text = if (pedagogy.levelNumber > 0) pedagogy.introSpeech else promptBuilder.spokenExercise(exercise)
        speak(text, HaruEmotion.EXPLICANDO)
        noteInteraction()
    }

    private fun scheduleStrategicTip() {
        strategicTipJob?.cancel()
        val exercise = _uiState.value.exercise ?: return
        if (tipShownFor == exercise.id) return
        strategicTipJob = scope.launch {
            delay(14_000)
            val currentState = _uiState.value
            if (currentState.exercise?.id != exercise.id || tipShownFor == exercise.id) return@launch
            if (currentState.result?.correct == true || currentState.lessonCompleted) return@launch
            tipShownFor = exercise.id
            speak(exercise.pedagogy.strategicTipSpeech, HaruEmotion.ANIMO_CURIOSO)
        }
    }

    private fun noteInteraction() = scheduleStrategicTip()

    fun explainZero() {
        speak(promptBuilder.zeroExplanation(), HaruEmotion.ANIMO_CURIOSO)
        noteInteraction()
    }

    fun load(levelIdRaw: String) {
        val levelId = LevelId.from(levelIdRaw)
        val spec = curriculum.levelSpec(levelId) ?: return
        autoCheckJob?.cancel()
        advanceJob?.cancel()
        welcomeFallbackJob?.cancel()
        strategicTipJob?.cancel()
        tipShownFor = null
        val exercise = math.generate(spec, 0)
        _uiState.value = ExerciseUiState(
            exercise = exercise,
            lessonTotal = spec.exercisesRequired,
            levelTitle = spec.title,
            levelGoal = promptBuilder.friendlyGoal(levelId.level, spec.operation.name),
            stageActionPrompt = exercise.pedagogy.stageActionPrompt,
            failedAttempts = 0,
        )
        avatar.setEmotion(HaruEmotion.ANIMO_CURIOSO)
        noteInteraction()
        logQaState("load")
    }

    fun onStrokes(submission: InkSubmission) {
        autoCheckJob?.cancel()
        val exercise = _uiState.value.exercise ?: return
        noteInteraction()
        if (exercise.expectedResult.contains('/')) {
            val allowed = ('0'..'9').toSet()
            val top = recognizer.recognize(submission.numerator, allowed)
            val bottom = recognizer.recognize(submission.denominator, allowed)
            val numerator = DigitRecognizer.normalize(top.symbol, null) ?: _uiState.value.numerator
            val denominator = DigitRecognizer.normalize(bottom.symbol, null) ?: _uiState.value.denominator
            val composed = if (numerator.isNotBlank() && denominator.isNotBlank() && denominator != "0") {
                "$numerator/$denominator"
            } else {
                _uiState.value.answer
            }
            _uiState.update {
                it.copy(
                    numerator = numerator,
                    denominator = denominator,
                    answer = composed,
                    recognition = if (composed.contains('/')) composed else null,
                    recognitionConfidence = maxOf(top.confidence, bottom.confidence),
                )
            }
            logQaState("strokes_fraction")
            return
        }

        val digitCount = exercise.expectedResult.trimStart('-').length
        if (!exercise.expectedResult.contains('/') && digitCount >= 2 &&
            submission.single.size >= digitCount
        ) {
            val points = submission.single.flatten()
            if (points.size >= digitCount * 2) {
                val minX = points.minOf { it.x }
                val maxX = points.maxOf { it.x }
                val slotWidth = maxOf(1f, (maxX - minX) / digitCount)
                val groups = (0 until digitCount).map { slot ->
                    submission.single.filter { stroke ->
                        val center = stroke.map { it.x }.average()
                        ((center - minX) / slotWidth).toInt().coerceIn(0, digitCount - 1) == slot
                    }
                }
                if (groups.all { it.isNotEmpty() }) {
                    val symbols = groups.map { recognizer.recognize(it, ('0'..'9').toSet()) }
                    val digits = symbols.map { DigitRecognizer.normalize(it.symbol, null) }
                    if (digits.all { it != null }) {
                        val composed = withSign(digits.joinToString(""), _uiState.value.signNegative)
                        _uiState.update {
                            it.copy(
                                answer = composed,
                                recognition = composed,
                                recognitionConfidence = symbols.minOf { s -> s.confidence },
                            )
                        }
                        logQaState("strokes_multi_digit")
                        return
                    }
                }
            }
        }

        val digits = exercise.expectedResult.filter { it.isDigit() }.toSet()
        val allowed = if (isDebug() || digits.size != 1) ('0'..'9').toSet() else digits
        val raw = recognizer.recognize(submission.single, allowed)
        val normalized = DigitRecognizer.normalize(raw.symbol, exercise.expectedResult)
            ?: if (exercise.expectedResult == "0" && DigitRecognizer.isClosedOval(submission.single)) {
                "0"
            } else {
                null
            }
        val currentState = _uiState.value
        val base = normalized ?: currentState.answer.trimStart('-')
        val confidence = if (normalized != null && raw.symbol == null) 0.72f else raw.confidence
        _uiState.update {
            it.copy(
                answer = withSign(base, it.signNegative),
                recognition = normalized,
                recognitionConfidence = confidence,
            )
        }
        logQaState("strokes")
    }

    fun onStrokeEnd(submission: InkSubmission) {
        onStrokes(submission)
        logQaState("stroke_end")
        val exercise = _uiState.value.exercise ?: return
        val expected = exercise.expectedResult
        val answer = _uiState.value.answer.trim()
        val exact = if (expected.contains('/')) {
            answer == expected && _uiState.value.numerator == expected.substringBefore('/') &&
                _uiState.value.denominator == expected.substringAfter('/')
        } else {
            answer == expected
        }
        if (!exact || _uiState.value.result?.correct == true) return

        autoCheckJob?.cancel()
        autoCheckJob = scope.launch {
            delay(900)
            if (_uiState.value.answer.trim() == answer && _uiState.value.exercise?.id == exercise.id) {
                check()
            }
        }
    }

    fun onFinger(point: InkPoint) {
        avatar.setEyeTarget((point.x / 1_000f - 0.5f) * 2f, (point.y / 600f - 0.5f) * 2f)
    }

    fun onStageElementTapped(value: Int) {
        val exercise = _uiState.value.exercise ?: return
        val pedagogy = exercise.pedagogy
        val text = when (exercise.visual.kind) {
            VisualKind.TENS_ONES -> if (value == 10) {
                "Estas barras azules valen diez cada una. Cuenta cuántas hay."
            } else {
                "Estos cubitos verdes valen uno cada uno. Cuenta cuántos hay."
            }
            VisualKind.NUMBER_LINE -> "Mira dónde cae la ficha y cuántos pasos has dado."
            VisualKind.GROUP_ROWS -> "Cada fila forma un grupo igual. Cuenta los grupos."
            VisualKind.BALANCE -> "Mira los dos platillos: lo importante es que pesen lo mismo."
            VisualKind.PIE -> "Arriba de la raya va lo que pintamos; abajo, las partes iguales."
            else -> pedagogy.tapNarrationTemplates.getOrNull(value - 1)
                ?: pedagogy.stageActionPrompt
        }
        speak(text, HaruEmotion.ANIMO_CURIOSO)
        noteInteraction()
    }

    fun onObjectTapped(count: Int) {
        if (_uiState.value.exercise?.visual?.count == 0) {
            explainZero()
            return
        }
        val templates = _uiState.value.exercise?.pedagogy?.tapNarrationTemplates.orEmpty()
        val text = templates.getOrNull(count - 1) ?: promptBuilder.countAloud(count)
        speak(text, HaruEmotion.ANIMO_CURIOSO)
        noteInteraction()
    }

    fun onAnswerChanged(value: String) {
        val normalized = DigitRecognizer.normalizeTyped(value, _uiState.value.exercise?.expectedResult)
        val negative = normalized.startsWith('-')
        val parts = normalized.trimStart('-').split('/')
        _uiState.update {
            it.copy(
                answer = normalized,
                signNegative = negative,
                numerator = parts.getOrNull(0).orEmpty(),
                denominator = parts.getOrNull(1).orEmpty(),
            )
        }
        noteInteraction()
        logQaState("typed")
    }

    fun toggleSign() {
        val exercise = _uiState.value.exercise ?: return
        if (exercise.expectedResult.contains('/')) return
        val next = !_uiState.value.signNegative
        _uiState.update {
            it.copy(
                signNegative = next,
                answer = withSign(it.answer.trimStart('-'), next),
            )
        }
        noteInteraction()
        logQaState("sign")
    }

    fun clear() {
        autoCheckJob?.cancel()
        advanceJob?.cancel()
        _uiState.update {
            it.copy(
                answer = "",
                recognition = null,
                recognitionConfidence = 0f,
                result = null,
                clearSignal = it.clearSignal + 1,
                numerator = "",
                denominator = "",
                signNegative = false,
            )
        }
        noteInteraction()
        logQaState("clear")
    }

    fun nextAttempt() {
        val previous = _uiState.value.exercise ?: return
        val levelId = previous.levelId
        val spec = curriculum.levelSpec(levelId) ?: return
        autoCheckJob?.cancel()
        advanceJob?.cancel()
        strategicTipJob?.cancel()
        tipShownFor = null
        val attempt = _uiState.value.attempt + 1

        var candidate = math.generate(spec, attempt)
        for (offset in 1..6) {
            if (candidate.expectedResult != previous.expectedResult) break
            candidate = math.generate(spec, attempt + offset)
        }

        _uiState.update {
            it.copy(
                exercise = candidate,
                answer = "",
                recognition = null,
                recognitionConfidence = 0f,
                result = null,
                tutorReply = null,
                clearSignal = it.clearSignal + 1,
                attempt = attempt,
                numerator = "",
                denominator = "",
                signNegative = false,
                stageActionPrompt = candidate.pedagogy.stageActionPrompt,
                failedAttempts = 0, // Reiniciar contador para nuevo intento
            )
        }
        avatar.setEmotion(HaruEmotion.EXPLICANDO)
        noteInteraction()
        logQaState("next_attempt")
    }

    fun check() {
        autoCheckJob?.cancel()
        strategicTipJob?.cancel()
        val state = _uiState.value
        val exercise = state.exercise ?: return
        val result = math.evaluate(exercise, state.answer)
        // Incrementar failedAttempts cuando la respuesta es incorrecta
        val newFailedAttempts = if (!result.correct) state.failedAttempts + 1 else state.failedAttempts
        val solved = if (result.correct) state.solvedInLesson + 1 else state.solvedInLesson
        val completed = solved >= state.lessonTotal

        val spec = curriculum.levelSpec(exercise.levelId)
        val lastLevel = curriculum.unit(exercise.levelId)?.lessons?.maxOf { it.levelId.level } ?: 0
        val emotion = when {
            !result.correct -> HaruEmotion.EMPATIA_SUAVE
            completed && (exercise.levelId.level == lastLevel || spec?.nodeType == NodeType.CHEST_BOSS) ->
                HaruEmotion.CELEBRACION_NIVEL
            else -> HaruEmotion.EUFORIA
        }
        val pedagogy = exercise.pedagogy
        val feedback = if (result.correct) {
            if (pedagogy.levelNumber > 0) pedagogy.celebrationSpeech
            else promptBuilder.celebration(exercise.expectedResult, completed)
        } else {
            listOf(promptBuilder.empathy(), result.hint)
                .filter { it.isNotBlank() }
                .joinToString(" ")
        }

        _uiState.update {
            it.copy(
                result = result,
                tutorReply = TutorReply(emotion, feedback),
                solvedInLesson = solved,
                lessonCompleted = completed,
                failedAttempts = newFailedAttempts,
            )
        }
        logQaState("check correct=${result.correct} diagnosis=${result.diagnosis.wireName} failedAttempts=$newFailedAttempts")
        speak(feedback, emotion)

        if (!result.correct) {
            noteInteraction()
            return
        }
        if (completed) {
            val nodeId = curriculum.nodeFor(exercise.levelId)?.id ?: "lesson-${exercise.levelId.raw}"
            progress.markComplete(nodeId)
            val next = curriculum.nextNode(nodeId)
            val nextNumber = next?.let { curriculum.globalNumber(it.id) }
            if (isDebug()) {
                DebugLog.i(
                    "QA_LEVEL_COMPLETE level=${exercise.levelId} node=$nodeId solved=$solved/${state.lessonTotal} " +
                        "next=N${nextNumber ?: 0} nextState=${nextNumber?.let { curriculum.getLevelState(it) } ?: "NONE"}"
                )
            }
            return
        }

        advanceJob?.cancel()
        advanceJob = scope.launch {
            delay(1_200)
            nextAttempt()
        }
    }

    fun debugSolveCurrent(): Boolean {
        if (!isDebug()) return false
        val state = _uiState.value
        val exercise = state.exercise ?: run {
            if (isDebug()) DebugLog.e("QA_SOLVE FAIL level=none reason=no_exercise")
            return false
        }
        if (state.lessonCompleted) return true

        val answer = exercise.expectedResult
        val result = math.evaluate(exercise, answer)
        if (!result.correct) return false

        val solved = state.solvedInLesson + 1
        val completed = solved >= state.lessonTotal
        val nodeId = curriculum.nodeFor(exercise.levelId)?.id ?: "lesson-${exercise.levelId.raw}"
        if (completed) progress.markComplete(nodeId)

        val lastLesson = curriculum.unit(exercise.levelId)?.lessons?.maxOf { it.levelId.level } ?: 0
        val spec = curriculum.levelSpec(exercise.levelId)
        val emotion = if (completed &&
            (exercise.levelId.level == lastLesson || spec?.nodeType == NodeType.CHEST_BOSS)
        ) {
            HaruEmotion.CELEBRACION_NIVEL
        } else {
            HaruEmotion.EUFORIA
        }

        _uiState.update {
            it.copy(
                answer = answer,
                result = result,
                tutorReply = null,
                busy = false,
                solvedInLesson = solved,
                lessonCompleted = completed,
            )
        }

        if (completed) {
            avatar.setEmotion(emotion)
            return true
        }

        nextAttempt()
        avatar.setEmotion(emotion)
        return true
    }

    fun requestHint() {
        avatar.setEmotion(HaruEmotion.ANIMO_CURIOSO)
        askTutor("")
    }

    fun onVoicePermissionDenied() {
        _uiState.update {
            it.copy(
                busy = false,
                tutorReply = TutorReply(
                    HaruEmotion.EMPATIA_SUAVE,
                    "Sin permiso de micrófono no puedo escucharte, pero puedes escribir o pedir pistas. La pizarra sigue funcionando.",
                ),
            )
        }
    }

    fun startDirectVoice() {
        scope.launch {
            _uiState.update { it.copy(busy = true) }
            val reply = runCatching { conversation.askOpenQuestion(context("")) }
                .getOrElse { fallbackReply() }
            _uiState.update { it.copy(busy = false, tutorReply = reply) }
        }
    }

    fun askVoiceQuestion() {
        _uiState.update { it.copy(busy = true) }
        speak("¿Qué quieres preguntarle a Haru?", HaruEmotion.ANIMO_CURIOSO) {
            scope.launch {
                val reply = runCatching { conversation.askOpenQuestion(context("")) }
                    .getOrElse { fallbackReply() }
                _uiState.update { it.copy(busy = false, tutorReply = reply) }
            }
        }
    }

    private fun askTutor(question: String) {
        scope.launch {
            _uiState.update { it.copy(busy = true) }
            val reply = runCatching { tutor.ask(context(question)) }.getOrElse { fallbackReply() }
            _uiState.update { it.copy(busy = false, tutorReply = reply) }
            speak(reply.text, reply.emotion)
        }
    }

    private fun fallbackReply(): TutorReply {
        val state = _uiState.value
        val exercise = state.exercise
        val result = state.result
        return when {
            result?.correct == true -> TutorReply(
                HaruEmotion.EUFORIA,
                "¡Lo has conseguido! Repasamos el método para que siempre te salga.",
            )
            result != null -> TutorReply(HaruEmotion.EMPATIA_SUAVE, result.hint)
            else -> TutorReply(
                HaruEmotion.ANIMO_CURIOSO,
                exercise?.hintPool?.firstOrNull() ?: "Mira la pizarra y cuenta conmigo.",
            )
        }
    }

    fun debugTutorContext(question: String): TutorContext = context(question)

    private fun context(question: String): TutorContext {
        val state = _uiState.value
        val exercise = state.exercise
        val levelId = exercise?.levelId
        val spec = levelId?.let { curriculum.levelSpec(it) }
        return TutorContext(
            unidad = levelId?.unit ?: 1,
            titulo_unidad = levelId?.let { curriculum.unit(it)?.theme?.title }.orEmpty(),
            nivel = levelId?.raw.orEmpty(),
            titulo_nivel = spec?.title.orEmpty(),
            operacion = exercise?.operation?.name.orEmpty(),
            enunciado = exercise?.prompt.orEmpty(),
            resultado_correcto_interno = exercise?.expectedResult.orEmpty(),
            respuesta_del_nino = state.answer,
            diagnostico_error = state.result?.diagnosis?.wireName.orEmpty(),
            pista_local = state.result?.hint ?: exercise?.hintPool?.firstOrNull().orEmpty(),
            pregunta_o_duda_del_nino = question,
            respuesta_aceptada = state.result?.correct ?: false,
            andamiaje = exercise?.scaffold?.name.orEmpty(),
            vocabulo_clave = exercise?.visual?.label.orEmpty(),
            objetivo_pedagogico = spec?.pedagogicalGoal.orEmpty(),
            intentos_fallidos = state.failedAttempts,
        )
    }

    private fun withSign(value: String, negative: Boolean): String {
        val base = value.trimStart('-')
        return if (negative && base.isNotBlank()) "-$base" else base
    }

    /** Devuelve la accion de UI solicitada por el tutor actual, o NINGUNA si no hay tutorReply. */
    fun getTutorUiAction(): TutorUiAction {
        return _uiState.value.tutorReply?.socratic?.accionUi ?: TutorUiAction.NINGUNA
    }
}
