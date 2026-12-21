package com.haru.math.presentation

import com.haru.math.domain.curriculum.CurriculumNode
import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.curriculum.CurriculumUnit
import com.haru.math.domain.curriculum.LevelAccessState
import com.haru.math.domain.progress.ProgressRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/**
 * Estado observable del mapa de niveles.
 * Parte de la capa de presentación compartida.
 */
data class MapUiState(
    val units: List<CurriculumUnit>,
    val completed: Set<String>,
    val qaUnlocked: Boolean = false,
)

/**
 * Presentador del mapa de niveles.
 * Usa StateFlow para ser multiplataforma sin depender de Android ViewModel.
 * El consumidor provee un CoroutineScope (Android: viewModelScope, Web: browser scope).
 */
class MapViewModel(
    private val curriculum: CurriculumRepository,
    private val progress: ProgressRepository,
    private val developerUnlock: StateFlow<Boolean> = MutableStateFlow(false),
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Default)
) {

    private val _state = MutableStateFlow(MapUiState(
        units = curriculum.units(),
        completed = progress.completed(),
        qaUnlocked = developerUnlock.value,
    ))
    val state: StateFlow<MapUiState> = _state

    init {
        // Observa cambios en el modo QA
        scope.launch {
            developerUnlock.collect { enabled ->
                _state.update { it.copy(qaUnlocked = enabled) }
            }
        }
    }

    fun refresh() {
        _state.update { it.copy(
            completed = progress.completed(),
            qaUnlocked = developerUnlock.value,
        ) }
    }

    /** Obtiene el número global del nodo (N1-N50). */
    fun globalNumber(nodeId: String): Int = curriculum.globalNumber(nodeId)

    /** Verifica si el nodo está desbloqueado. */
    fun isUnlocked(nodeId: String): Boolean =
        curriculum.getLevelState(globalNumber(nodeId)) != LevelAccessState.LOCKED

    /** Estado visual del nodo según el progreso. */
    fun nodeState(node: CurriculumNode): NodeVisualState =
        when (curriculum.getLevelState(globalNumber(node.id))) {
            LevelAccessState.LOCKED -> NodeVisualState.LOCKED
            LevelAccessState.AVAILABLE -> NodeVisualState.CURRENT
            LevelAccessState.COMPLETED -> NodeVisualState.COMPLETED
            LevelAccessState.AVAILABLE_QA -> NodeVisualState.AVAILABLE_QA
        }

    /** Extrae el levelId para pantallas de lección, lab o cofre. */
    fun lessonIdFor(node: CurriculumNode): String? = when (node) {
        is CurriculumNode.Lesson -> node.lesson.levelId.raw
        is CurriculumNode.Lab -> "${node.lab.unit}.${node.lab.levelNumber}"
        is CurriculumNode.Chest -> "${node.chest.unit}.${node.chest.levelNumber}"
    }
}

/** Estados visuales de los nodos del mapa. */
enum class NodeVisualState { LOCKED, CURRENT, COMPLETED, AVAILABLE_QA }