package com.haru.math.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haru.math.domain.curriculum.CurriculumNode
import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.curriculum.CurriculumUnit
import com.haru.math.domain.curriculum.LevelAccessState
import com.haru.math.domain.progress.ProgressRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class MapUiState(
    val units: List<CurriculumUnit>,
    val completed: Set<String>,
    val qaUnlocked: Boolean = false,
)

class MapViewModel(
    private val curriculum: CurriculumRepository,
    private val progress: ProgressRepository,
    private val developerUnlock: StateFlow<Boolean> = MutableStateFlow(false),
) : ViewModel() {

    var state by mutableStateOf(
        MapUiState(
            units = curriculum.units(),
            completed = progress.completed(),
            qaUnlocked = developerUnlock.value,
        ),
    )
        private set

    init {
        viewModelScope.launch {
            developerUnlock.collect { enabled ->
                state = state.copy(qaUnlocked = enabled)
            }
        }
    }

    fun refresh() {
        state = state.copy(
            completed = progress.completed(),
            qaUnlocked = developerUnlock.value,
        )
    }

    fun globalNumber(nodeId: String): Int = curriculum.globalNumber(nodeId)

    fun isUnlocked(nodeId: String): Boolean =
        curriculum.getLevelState(globalNumber(nodeId)) != LevelAccessState.LOCKED

    fun nodeState(node: CurriculumNode): NodeVisualState =
        when (curriculum.getLevelState(globalNumber(node.id))) {
            LevelAccessState.LOCKED -> NodeVisualState.LOCKED
            LevelAccessState.AVAILABLE -> NodeVisualState.CURRENT
            LevelAccessState.COMPLETED -> NodeVisualState.COMPLETED
            LevelAccessState.AVAILABLE_QA -> NodeVisualState.AVAILABLE_QA
        }

    fun lessonIdFor(node: CurriculumNode): String? = when (node) {
        is CurriculumNode.Lesson -> node.lesson.levelId.raw
        else -> null
    }
}

enum class NodeVisualState { LOCKED, CURRENT, COMPLETED, AVAILABLE_QA }
