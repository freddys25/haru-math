package com.haru.math.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.curriculum.LevelId
import com.haru.math.domain.math.Exercise
import com.haru.math.domain.math.VisualKind
import com.haru.math.domain.progress.ProgressRepository
import com.haru.math.domain.tutor.AvatarController
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.HaruPromptBuilder
import com.haru.math.domain.tutor.TutorClient
import com.haru.math.domain.tutor.TutorContext
import com.haru.math.domain.tutor.TutorReply
import com.haru.math.domain.tutor.VoiceOutput
import com.haru.math.ui.screens.LessonScreenKt.countedIndices
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class LessonUiState(
    val exercise: Exercise? = null,
    val lessonTotal: Int = 50,
    val levelTitle: String = "",
    val levelGoal: String = "",
    val stageActionPrompt: String = "",
    val tapNarrationTemplates: List<String> = emptyList(),
    val objetosContados: Int = 0,
    /** Índices ya contados para evitar repeticiones en el conteo táctil. */
    val countedIndices: Set<Int> = emptySet(),
    /** UUID único para esta instancia del ejercicio (evita que LaunchedEffect se congele). */
    val exerciseUuid: String = "",
    /** La respuesta esperada del ejercicio actual (para comparación de no-repetición). */
    val previousExpectedAnswer: String = "",
)

/** Modelo ViewModel para la pantalla de lección principal. */
class LessonViewModel(
    private val curriculum: CurriculumRepository,
    private val avatar: AvatarController?,
    private val progress: ProgressRepository?,
) : ViewModel() {

    var state by mutableStateOf(LessonUiState())
        private set

    init {
        // Cargar estado guardado si existe
        progress?.loadLessonState().let { savedState ->
            if (savedState != null) {
                state = savedState
            }
        }
    }

    /** Cargar un nivel específico. */
    fun loadLevel(levelIdRaw: String) {
        val levelId = LevelId.from(levelIdRaw)
        val spec = curriculum.levelSpec(levelId) ?: return
        val exercise = curriculum.generateExercise(spec, 0)

        state = LessonUiState(
            exercise = exercise,
            levelTitle = spec.title,
            levelGoal = promptBuilder.friendlyGoal(levelId.level, spec.operation.name),
            stageActionPrompt = exercise.pedagogy.stageActionPrompt,
            tapNarrationTemplates = exercise.pedagogy.tapNarrationTemplates,
            objetosContados = 0,
            countedIndices = emptySet(),
            exerciseUuid = generateExerciseUuid(),
            previousExpectedAnswer = exercise.expectedResult,
        )

        avatar?.setEmotion(HaruEmotion.ANIMO_CURIOSO)
    }

    /** Marca un objeto como contado y actualiza el total. */
    fun marcarObjetoContado(index: Int) {
        var newIndices = state.countedIndices
        if (!newIndices.contains(index)) {
            newIndices = newIndices + index
            val newCount = newIndices.size
            state = state.copy(countedIndices = newIndices, objetosContados = newCount)
        }
    }

    /** Reinicia el conteo de objetos (borra todos los índices contados). */
    fun reiniciarConteo() {
        state = state.copy(countedIndices = emptySet(), objetosContados = 0)
    }

    /** Genera un UUID único para esta instancia del ejercicio. */
    private fun generateExerciseUuid(): String {
        import java.util.UUID
        return UUID.randomUUID().toString()
    }

    /** Obtiene el siguiente ejercicio asegurando que el expectedAnswer no sea igual al anterior. */
    fun proximoEjercicio(attempt: Int = 1) {
        val previous = state.exercise ?: return
        val levelId = previous.levelId
        val spec = curriculum.levelSpec(levelId) ?: return

        var candidate = curriculum.generateExercise(spec, attempt)

        // ShuffleBag-like: asegurar que expectedAnswer sea distinto al anterior
        for (offset in 1..6) {
            if (candidate.expectedResult != state.previousExpectedAnswer) break
            candidate = curriculum.generateExercise(spec, attempt + offset)
        }

        // Generar nuevo UUID para evitar congelamiento LaunchedEffect
        state = state.copy(
            exercise = candidate,
            objetosContados = 0,
            countedIndices = emptySet(),
            exerciseUuid = generateExerciseUuid(),
            previousExpectedAnswer = candidate.expectedResult,
        )

        avatar?.setEmotion(HaruEmotion.EXPLICANDO)
    }

    /** Procesa la respuesta del niño y evalúa. */
    fun checkAnswer(answer: String) {
        val exercise = state.exercise ?: return
        val result = math.evaluate(exercise, answer)
        val solved = if (result.correct) state.objetosContados + 1 else state.objetosContados
        val completed = solved >= state.lessonTotal

        val emotion = when {
            !result.correct -> HaruEmotion.EMPATIA_SUAVE
            completed && (exercise.levelId.level == 50 || /* es último nivel */ true) -> HaruEmotion.CELEBRACION_NIVEL
            else -> HaruEmotion.EUFORIA
        }

        val feedback = if (result.correct) {
            promptBuilder.celebration(exercise.expectedResult, completed)
        } else {
            listOf(promptBuilder.empathy(), result.hint)
                .filter { it.isNotBlank() }
                .joinToString(" ")
        }

        state = state.copy(
            result = result,
            tutorReply = TutorReply(emotion, feedback),
            objetosContados = solved,
        )

        // Hablar retroalimentación
        avatar?.setEmotion(emotion)
        // ... hablar feedback
    }

    /** Reinicia el lección completa. */
    fun reiniciarLeccion() {
        state = LessonUiState()
        avatar?.setEmotion(HaruEmotion.ANIMO_CURIOSO)
    }

    private fun withSign(value: String, negative: Boolean): String {
        val base = value.trimStart('-')
        return if (negative && base.isNotBlank()) "-$base" else base
    }

    private companion object {
        const val DEBUG_TAG = "LessonViewModel"
    }
}