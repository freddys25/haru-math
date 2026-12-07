package com.haru.math.state

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.curriculum.LevelId
import com.haru.math.domain.curriculum.NodeType
import com.haru.math.domain.math.EvaluationResult
import com.haru.math.domain.math.Exercise
import com.haru.math.domain.math.MathEvaluationEngine
import com.haru.math.domain.math.VisualKind
import com.haru.math.BuildConfig
import com.haru.math.domain.progress.ProgressRepository
import com.haru.math.domain.tutor.AvatarController
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.HaruPromptBuilder
import com.haru.math.domain.tutor.TutorClient
import com.haru.math.domain.tutor.TutorContext
import com.haru.math.domain.tutor.TutorReply
import com.haru.math.domain.tutor.VoiceOutput
import com.haru.math.graphics.InkPoint
import com.haru.math.graphics.DigitRecognizer
import com.haru.math.graphics.InkRecognizer
import com.haru.math.graphics.InkSubmission
import com.haru.math.graphics.TemplateInkRecognizer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class ExerciseUiState(
    val exercise: Exercise? = null,
    val answer: String = "",
    val recognition: String? = null,
    val recognitionConfidence: Float = 0f,
    val result: EvaluationResult? = null,
    val tutorReply: TutorReply? = null,
    val busy: Boolean = false,
    val clearSignal: Int = 0,
    val attempt: Int = 0,
    val solvedInLesson: Int = 0,
    val lessonTotal: Int = 5,
    val lessonCompleted: Boolean = false,
    val levelTitle: String = "",
    val levelGoal: String = "",
    /** Frase exacta que Haru está diciendo ahora: la tarjeta superior la refleja. */
    val spokenText: String = "",
    /** Espejo pedagógico de [spokenText] usado por la tarjeta "Haru te dice". */
    val haruBubbleText: String = "",
    /** Instrucción táctil concreta de la pizarra, sin tecnicismos. */
    val stageActionPrompt: String = "",
    val numerator: String = "",
    val denominator: String = "",
    val signNegative: Boolean = false,
    val countedIndices: Set<Int> = emptySet(),
    val objetosContados: Int = 0,
    val backgroundColor: Int = 0xFFFFFFFF.toInt(),
)

class ExerciseViewModel(
    private val curriculum: CurriculumRepository,
    private val math: MathEvaluationEngine,
    private val tutor: TutorClient,
    private val progress: ProgressRepository,
    private val avatar: AvatarController,
    private val voice: VoiceOutput,
    private val conversation: VoiceConversationController,
    private val recognizer: InkRecognizer = TemplateInkRecognizer(),
    private val promptBuilder: HaruPromptBuilder = HaruPromptBuilder(),
) : ViewModel() {

    var state by mutableStateOf(ExerciseUiState())
        private set

    private var autoCheckJob: Job? = null
    private var advanceJob: Job? = null
    private var welcomeFallbackJob: Job? = null
    private var strategicTipJob: Job? = null
    private var tipShownFor: String? = null
    
    fun reiniciarConteo() {
        state = state.copy(countedIndices = emptySet(), objetosContados = 0)
    }

    /** Único punto de salida de voz: sincroniza siempre la tarjeta "Haru te dice". */
    private fun speak(text: String, emotion: HaruEmotion, onDone: () -> Unit = {}) {
        state = state.copy(spokenText = text, haruBubbleText = text)
        avatar.setEmotion(emotion)
        if (BuildConfig.DEBUG) {
            Log.i(
                DEBUG_TAG,
                "HARU_SPEAK voice=${voice::class.java.simpleName} emotion=${emotion.name} text=$text",
            )
        }
        voice.speak(
            text = text,
            emotion = emotion,
            onAmplitude = { amplitude -> avatar.setMouthAmplitude(amplitude) },
            onDone = onDone,
        )
    }

    /**
     * Estado observable por el bucle de QA físico: el orquestador lee la respuesta
     * esperada de aquí para dibujar sobre la pizarra con gestos reales. Es solo
     * diagnóstico de compilación DEBUG; nunca se muestra en la UI.
     */
    private fun logQaState(event: String) {
        if (!BuildConfig.DEBUG) return
        val exercise = state.exercise ?: return
        // El protocolo N1–N50 numeraba los niveles de forma global; LevelId
        // guarda unit y nivel dentro de la unidad (3.6 = N26).
        val globalLevel = (exercise.levelId.unit - 1) * 10 + exercise.levelId.level
        Log.i(
            DEBUG_TAG,
            "HARU_QA_STATE: level=$globalLevel ex=${state.attempt + 1} " +
                "expected=${exercise.expectedResult} recognized=${state.recognition.orEmpty()} " +
                "answer=${state.answer} solved=${state.solvedInLesson}/${state.lessonTotal} " +
                "completed=${state.lessonCompleted} scaffold=${exercise.scaffold.name} " +
                "recognizer=${recognizer.name} event=$event",
        )
    }

    /** Narra la bienvenida y, cuando termina, el enunciado del primer ejercicio. */
    fun speakWelcome(levelIdRaw: String) {
        val level = LevelId.from(levelIdRaw).level
        val welcome = promptBuilder.welcome(level)
        welcomeFallbackJob?.cancel()
        speak(welcome, HaruEmotion.ANIMO_CURIOSO) {
            welcomeFallbackJob?.cancel()
            speakExercisePrompt()
        }
        // Algunos dispositivos no avisan cuando termina el TTS nativo: la guía del
        // ejercicio debe aparecer igualmente en la tarjeta y en la narración.
        welcomeFallbackJob = viewModelScope.launch {
            delay(6_000)
            if (state.spokenText == welcome) speakExercisePrompt()
        }
    }

    /** Narra cada enunciado nuevo con la guía exacta del dígito o de la secuencia. */
    fun speakExercisePrompt() {
        val exercise = state.exercise ?: return
        val pedagogy = exercise.pedagogy
        val text = if (pedagogy.levelNumber > 0) pedagogy.introSpeech else promptBuilder.spokenExercise(exercise)
        speak(text, HaruEmotion.EXPLICANDO)
        noteInteraction()
    }

    /**
     * Consejo proactivo: si el niño lleva 14 segundos sin gestos ni acierto, Haru
     * ofrece una pista estratégica. Se dice una sola vez por ejercicio y nunca
     * incluye el resultado, que vive en el dominio y no en el texto.
     */
    private fun scheduleStrategicTip() {
        strategicTipJob?.cancel()
        val exercise = state.exercise ?: return
        if (tipShownFor == exercise.id) return
        strategicTipJob = viewModelScope.launch {
            delay(14_000)
            if (state.exercise?.id != exercise.id || tipShownFor == exercise.id) return@launch
            if (state.result?.correct == true || state.lessonCompleted) return@launch
            tipShownFor = exercise.id
            speak(exercise.pedagogy.strategicTipSpeech, HaruEmotion.ANIMO_CURIOSO)
        }
    }

    /** Cualquier gesto del niño reinicia la cuenta del consejo. */
    private fun noteInteraction() = scheduleStrategicTip()

    /** Explica el cero al entrar al ejercicio o al tocar la cesta vacía. */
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
        state = ExerciseUiState(
            exercise = exercise,
            lessonTotal = spec.exercisesRequired,
            levelTitle = spec.title,
            levelGoal = promptBuilder.friendlyGoal(levelId.level, spec.operation.name),
            stageActionPrompt = exercise.pedagogy.stageActionPrompt,
        )
        avatar.setEmotion(HaruEmotion.ANIMO_CURIOSO)
        noteInteraction()
        logQaState("load")
    }

    /** Los trazos llegan separados: número, numerador o denominador. */
    fun onStrokes(submission: InkSubmission) {
        autoCheckJob?.cancel()
        val exercise = state.exercise ?: return
        noteInteraction()
        if (exercise.expectedResult.contains('/')) {
            val allowed = ('0'..'9').toSet()
            val top = recognizer.recognize(submission.numerator, allowed)
            val bottom = recognizer.recognize(submission.denominator, allowed)
            val numerator = DigitRecognizer.normalize(top.symbol, null) ?: state.numerator
            val denominator = DigitRecognizer.normalize(bottom.symbol, null) ?: state.denominator
            val composed = if (numerator.isNotBlank() && denominator.isNotBlank() && denominator != "0") {
                "$numerator/$denominator"
            } else {
                state.answer
            }
            state = state.copy(
                numerator = numerator,
                denominator = denominator,
                answer = composed,
                recognition = if (composed.contains('/')) composed else null,
                recognitionConfidence = maxOf(top.confidence, bottom.confidence),
            )
            logQaState("strokes_fraction")
            return
        }

        // Números de varias cifras: el niño escribe cada cifra en su casilla.
        // Se reconocen por separado para que el trazo doble no se lea como una
        // única forma; el reparto en casillas es el mismo que muestran las guías.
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
                        val composed = withSign(digits.joinToString(""), state.signNegative)
                        state = state.copy(
                            answer = composed,
                            recognition = composed,
                            recognitionConfidence = symbols.minOf { it.confidence },
                        )
                        logQaState("strokes_multi_digit")
                        return
                    }
                }
            }
        }

        val digits = exercise.expectedResult.filter { it.isDigit() }.toSet()
        // En compilaciones de auditoría se reconoce cualquier dígito: el protocolo
        // de QA físico debe poder dibujar una respuesta equivocada y comprobar
        // que Haru la detecta. En release se mantiene la restricción pedagógica.
        val allowed = if (BuildConfig.DEBUG || digits.size != 1) ('0'..'9').toSet() else digits
        val raw = recognizer.recognize(submission.single, allowed)
        // Normaliza O/o→0, I/l→1, Z/z→2... y rescata el 0 ovalado cerrado.
        val normalized = DigitRecognizer.normalize(raw.symbol, exercise.expectedResult)
            ?: if (exercise.expectedResult == "0" && DigitRecognizer.isClosedOval(submission.single)) {
                "0"
            } else {
                null
            }
        val base = normalized ?: state.answer.trimStart('-')
        val confidence = if (normalized != null && raw.symbol == null) 0.72f else raw.confidence
        state = state.copy(
            answer = withSign(base, state.signNegative),
            recognition = normalized,
            recognitionConfidence = confidence,
        )
        logQaState("strokes")
    }

    /**
     * Se llama en el exacto instante en que el niño levanta el dedo. El
     * reconocedor (ML Kit Digital Ink si está activo, plantillas locales si no)
     * ya ha actualizado "Tu respuesta"; aquí solo se agenda la evaluación.
     */
    fun onStrokeEnd(submission: InkSubmission) {
        onStrokes(submission)
        logQaState("stroke_end")
        val exercise = state.exercise ?: return
        val expected = exercise.expectedResult
        val answer = state.answer.trim()
        val exact = if (expected.contains('/')) {
            answer == expected && state.numerator == expected.substringBefore('/') &&
                state.denominator == expected.substringAfter('/')
        } else {
            answer == expected
        }
        if (!exact || state.result?.correct == true) return

        autoCheckJob?.cancel()
        autoCheckJob = viewModelScope.launch {
            delay(900)
            if (state.answer.trim() == answer && state.exercise?.id == exercise.id) check()
        }
    }

    /** El dedo del niño mueve los ojos del avatar mientras dibuja. */
    fun onFinger(point: InkPoint) {
        avatar.setEyeTarget((point.x / 1_000f - 0.5f) * 2f, (point.y / 600f - 0.5f) * 2f)
    }

    /**
     * Narra los elementos no numerables de la escena (barras, cubitos, ficha de
     * la recta, filas o porciones). Nunca menciona la respuesta esperada: solo
     * describe lo que el niño ha tocado para que pueda contarlo por sí mismo.
     */
    fun onStageElementTapped(value: Int) {
        val exercise = state.exercise ?: return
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

    /** Cuenta en voz alta los objetos; con la cesta vacía explica qué significa el cero. */
    fun onObjectTapped(count: Int) {
        if (state.exercise?.visual?.count == 0) {
            explainZero()
            return
        }
        val templates = state.exercise?.pedagogy?.tapNarrationTemplates.orEmpty()
        val text = templates.getOrNull(count - 1) ?: promptBuilder.countAloud(count)
        speak(text, HaruEmotion.ANIMO_CURIOSO)
        noteInteraction()
    }

    fun onAnswerChanged(value: String) {
        val normalized = DigitRecognizer.normalizeTyped(value, state.exercise?.expectedResult)
        val negative = normalized.startsWith('-')
        val parts = normalized.trimStart('-').split('/')
        state = state.copy(
            answer = normalized,
            signNegative = negative,
            numerator = parts.getOrNull(0).orEmpty(),
            denominator = parts.getOrNull(1).orEmpty(),
        )
        noteInteraction()
        logQaState("typed")
    }

    /** Botón rápido ±: evita que un trazo horizontal corto arruine un resultado negativo. */
    fun toggleSign() {
        val exercise = state.exercise ?: return
        if (exercise.expectedResult.contains('/')) return
        val next = !state.signNegative
        state = state.copy(
            signNegative = next,
            answer = withSign(state.answer.trimStart('-'), next),
        )
        noteInteraction()
        logQaState("sign")
    }

    fun clear() {
        autoCheckJob?.cancel()
        advanceJob?.cancel()
        state = state.copy(
            answer = "",
            recognition = null,
            recognitionConfidence = 0f,
            result = null,
            clearSignal = state.clearSignal + 1,
            solvedInLesson = state.solvedInLesson,
            lessonTotal = state.lessonTotal,
            lessonCompleted = state.lessonCompleted,
            numerator = "",
            denominator = "",
            signNegative = false,
        )
        noteInteraction()
        logQaState("clear")
    }

    fun nextAttempt() {
        val previous = state.exercise ?: return
        val levelId = previous.levelId
        val spec = curriculum.levelSpec(levelId) ?: return
        autoCheckJob?.cancel()
        advanceJob?.cancel()
        strategicTipJob?.cancel()
        tipShownFor = null
        val attempt = state.attempt + 1

        // Varía el enunciado dentro del rango del nivel: N1 siempre rota entre 0, 1 y 2.
        var candidate = math.generate(spec, attempt)
        for (offset in 1..6) {
            if (candidate.expectedResult != previous.expectedResult) break
            candidate = math.generate(spec, attempt + offset)
        }

        state = state.copy(
            exercise = candidate,
            answer = "",
            recognition = null,
            recognitionConfidence = 0f,
            result = null,
            tutorReply = null,
            clearSignal = state.clearSignal + 1,
            attempt = attempt,
            numerator = "",
            denominator = "",
            signNegative = false,
            stageActionPrompt = candidate.pedagogy.stageActionPrompt,
        )
        avatar.setEmotion(HaruEmotion.EXPLICANDO)
        noteInteraction()
        logQaState("next_attempt")
    }

    fun check() {
        autoCheckJob?.cancel()
        strategicTipJob?.cancel()
        val exercise = state.exercise ?: return
        val result = math.evaluate(exercise, state.answer)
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
            // Diagnóstico socrático: señala el tipo de fallo y devuelve la pregunta,
            // nunca el resultado interno (los hints del motor no lo contienen).
            listOf(promptBuilder.empathy(), result.hint)
                .filter { it.isNotBlank() }
                .joinToString(" ")
        }

        state = state.copy(
            result = result,
            tutorReply = TutorReply(emotion, feedback),
            solvedInLesson = solved,
            lessonCompleted = completed,
        )
        logQaState("check correct=${result.correct} diagnosis=${result.diagnosis.wireName}")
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
            Log.i(
                DEBUG_TAG,
                "QA_LEVEL_COMPLETE level=${exercise.levelId} node=$nodeId solved=$solved/${state.lessonTotal} " +
                    "next=N${nextNumber ?: 0} nextState=${nextNumber?.let { curriculum.getLevelState(it) } ?: "NONE"}",
            )
            return
        }
        // Avance correlativo: limpia la pizarra y trae otro número del rango del nivel.
        advanceJob?.cancel()
        advanceJob = viewModelScope.launch {
            delay(1_200)
            nextAttempt()
        }
    }

    /**
     * Resolución QA determinista: usa el mismo MathEvaluationEngine y el mismo
     * camino de progreso que [check], pero sin llamar a Gemini para que el bucle
     * de 50 niveles sea rápido y reproducible. Solo se alcanza desde el receiver DEBUG.
     */
    fun debugSolveCurrent(): Boolean {
        if (!BuildConfig.DEBUG) return false
        val exercise = state.exercise ?: run {
            Log.e(DEBUG_TAG, "QA_SOLVE FAIL level=none reason=no_exercise")
            return false
        }
        if (state.lessonCompleted) {
            Log.i(DEBUG_TAG, "QA_SOLVE_SKIP level=${exercise.levelId} reason=already_completed")
            return true
        }

        val answer = exercise.expectedResult
        val result = math.evaluate(exercise, answer)
        if (!result.correct) {
            Log.e(
                DEBUG_TAG,
                "QA_SOLVE FAIL level=${exercise.levelId} expected=$answer " +
                    "diagnosis=${result.diagnosis.wireName}",
            )
            return false
        }

        val solved = state.solvedInLesson + 1
        val completed = solved >= state.lessonTotal
        val nodeId = curriculum.nodeFor(exercise.levelId)?.id
            ?: "lesson-${exercise.levelId.raw}"
        if (completed) progress.markComplete(nodeId)

        val lastLesson = curriculum.unit(exercise.levelId)?.lessons?.maxOf { it.levelId.level } ?: 0
        val spec = curriculum.levelSpec(exercise.levelId)
        val emotion = if (completed &&
            (exercise.levelId.level == lastLesson || spec?.nodeType == com.haru.math.domain.curriculum.NodeType.CHEST_BOSS)
        ) {
            HaruEmotion.CELEBRACION_NIVEL
        } else {
            HaruEmotion.EUFORIA
        }

        state = state.copy(
            answer = answer,
            result = result,
            tutorReply = null,
            busy = false,
            solvedInLesson = solved,
            lessonCompleted = completed,
        )
        Log.i(
            DEBUG_TAG,
            "QA_SOLVE level=${exercise.levelId} attempt=$solved/${state.lessonTotal} " +
                "correct=true completed=$completed scaffold=${exercise.scaffold.name} " +
                "expected=$answer emotion=${emotion.name}",
        )

        if (completed) {
            avatar.setEmotion(emotion)
            val next = curriculum.nextNode(nodeId)
            if (next == null) {
                Log.i(DEBUG_TAG, "QA_COMPLETE level=${exercise.levelId} node=$nodeId last=true")
            } else {
                val nextNumber = curriculum.globalNumber(next.id)
                val nextState = curriculum.getLevelState(nextNumber)
                Log.i(
                    DEBUG_TAG,
                    "QA_COMPLETE level=${exercise.levelId} node=$nodeId " +
                        "next=N$nextNumber nextState=$nextState emotion=${emotion.name}",
                )
                Log.i(DEBUG_TAG, "QA_UNLOCK next=N$nextNumber state=$nextState")
            }
            return true
        }

        nextAttempt()
        // nextAttempt cambia el scaffold; conservamos la emoción de acierto para la animación.
        avatar.setEmotion(emotion)
        Log.i(
            DEBUG_TAG,
            "QA_NEXT level=${exercise.levelId} attempt=${state.solvedInLesson}/${state.lessonTotal} " +
                "scaffold=${state.exercise?.scaffold?.name} emotion=${emotion.name}",
        )
        return true
    }

    fun requestHint() {
        avatar.setEmotion(HaruEmotion.ANIMO_CURIOSO)
        askTutor("")
    }

    /** Si se deniega el permiso, solo cae la entrada por voz; pizarra y pistas siguen vivas. */
    fun onVoicePermissionDenied() {
        state = state.copy(
            busy = false,
            tutorReply = TutorReply(
                HaruEmotion.EMPATIA_SUAVE,
                "Sin permiso de micrófono no puedo escucharte, pero puedes escribir o pedir pistas. La pizarra sigue funcionando.",
            ),
        )
    }

    /** Toque directo: abre el micrófono sin pregunta previa y usa el contexto del nivel. */
    fun startDirectVoice() {
        viewModelScope.launch {
            state = state.copy(busy = true)
            val reply = runCatching { conversation.askOpenQuestion(context("")) }
                .getOrElse { fallbackReply() }
            state = state.copy(busy = false, tutorReply = reply)
        }
    }

    /** Micrófono del menú radial: Haru pregunta primero y luego se abre la captura. */
    fun askVoiceQuestion() {
        state = state.copy(busy = true)
        speak("¿Qué quieres preguntarle a Haru?", HaruEmotion.ANIMO_CURIOSO) {
            viewModelScope.launch {
                val reply = runCatching { conversation.askOpenQuestion(context("")) }
                    .getOrElse { fallbackReply() }
                state = state.copy(busy = false, tutorReply = reply)
            }
        }
    }

    private fun askTutor(question: String) {
        viewModelScope.launch {
            state = state.copy(busy = true)
            val reply = runCatching { tutor.ask(context(question)) }.getOrElse { fallbackReply() }
            state = state.copy(busy = false, tutorReply = reply)
            speak(reply.text, reply.emotion)
        }
    }

    private fun fallbackReply(): TutorReply {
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

    /** Contexto real del ejercicio para la prueba QA de voz; no altera el estado. */
    fun debugTutorContext(question: String): TutorContext = context(question)

    private fun context(question: String): TutorContext {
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
        )
    }

    private fun withSign(value: String, negative: Boolean): String {
        val base = value.trimStart('-')
        return if (negative && base.isNotBlank()) "-$base" else base
    }

    private companion object {
        const val DEBUG_TAG = "HaruDebug"
    }
}
