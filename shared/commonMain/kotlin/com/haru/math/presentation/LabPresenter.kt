package com.haru.math.presentation

import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.lab.LabEvent
import com.haru.math.domain.lab.LabNarrator
import com.haru.math.domain.tutor.AvatarController
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.HaruPromptBuilder
import com.haru.math.domain.tutor.VoiceOutput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Presentador compartido del laboratorio interactivo.
 * Desacoplado de Android ViewModel para soportar Kotlin Multiplatform.
 */
class LabPresenter(
    private val curriculum: CurriculumRepository,
    private val narrator: LabNarrator,
    private val avatar: AvatarController,
    private val voice: VoiceOutput,
    private val prompts: HaruPromptBuilder = HaruPromptBuilder(),
    private val isDebug: () -> Boolean = { false },
) {
    private val _uiState = MutableStateFlow(LabUiState())
    val uiState: StateFlow<LabUiState> = _uiState.asStateFlow()

    fun load(unit: Int) {
        val lab = curriculum.lab(unit)
        val intro = prompts.labIntro(unit)
        _uiState.update {
            it.copy(
                unit = unit,
                title = lab?.title.orEmpty(),
                description = lab?.description.orEmpty(),
                introSpeech = intro,
                stageActionPrompt = prompts.labStagePrompt(unit),
            )
        }
        speakAndDisplay(intro, HaruEmotion.ANIMO_CURIOSO)
    }

    fun speakAndDisplay(text: String, emotion: HaruEmotion = HaruEmotion.EXPLICANDO) {
        if (text.isBlank()) return
        _uiState.update { it.copy(haruBubbleText = text, narration = text) }
        avatar.setEmotion(emotion)
        if (isDebug()) {
            DebugLog.i("HARU_SPEAK voice=${voice::class.qualifiedName} emotion=${emotion.name} text=$text")
        }
        voice.speak(
            text = text,
            emotion = emotion,
            onAmplitude = { amplitude -> avatar.setMouthAmplitude(amplitude) },
        )
    }

    fun tapObject() {
        val tapped = _uiState.value.objectsTapped + 1
        val tens = tapped / 10
        val ones = tapped % 10
        _uiState.update { it.copy(objectsTapped = tapped) }
        say(LabEvent.ObjectsGrouped(tapped, tens, ones))
    }

    fun addBlocks(tensDelta: Int, onesDelta: Int) {
        val total = (_uiState.value.objectsTapped + tensDelta * 10 + onesDelta).coerceIn(0, 99)
        _uiState.update { it.copy(objectsTapped = total) }
        say(LabEvent.ObjectsGrouped(total, total / 10, total % 10))
    }

    fun tapPlate(side: Int) {
        val left = _uiState.value.groupRows
        val right = _uiState.value.groupPerRow
        _uiState.update {
            if (side == 1) {
                it.copy(groupRows = (left + 1).coerceAtMost(12))
            } else {
                it.copy(groupPerRow = (right + 1).coerceAtMost(12))
            }
        }
        val state = _uiState.value
        say(LabEvent.PlateTapped(state.groupRows, state.groupPerRow, side))
    }

    fun swapSumands() {
        val a = _uiState.value.groupRows
        val b = _uiState.value.groupPerRow
        _uiState.update { it.copy(groupRows = b, groupPerRow = a) }
        say(LabEvent.SumandsSwapped(a, b, a + b))
    }

    fun moveNumberLine(position: Int) {
        val previous = _uiState.value.numberLinePosition
        val target = position.coerceIn(-10, 10)
        if (target == previous) return
        _uiState.update { it.copy(numberLinePosition = target) }
        say(LabEvent.NumberLineMoved(previous, target, maxOf(0, -target)))
    }

    fun stepNumberLine(delta: Int) = moveNumberLine(_uiState.value.numberLinePosition + delta)

    fun setGroups(rows: Int, perRow: Int) {
        val safeRows = rows.coerceIn(1, 10)
        val safePerRow = perRow.coerceIn(1, 10)
        _uiState.update { it.copy(groupRows = safeRows, groupPerRow = safePerRow, groupsRotated = false) }
        say(LabEvent.GroupBuilt(safeRows, safePerRow, safeRows * safePerRow))
    }

    fun rotateGroups() {
        val rows = _uiState.value.groupPerRow
        val perRow = _uiState.value.groupRows
        _uiState.update { it.copy(groupRows = rows, groupPerRow = perRow, groupsRotated = !it.groupsRotated) }
        val state = _uiState.value
        say(LabEvent.GroupBuilt(rows, perRow, rows * perRow, rotated = state.groupsRotated))
    }

    fun setFractionParts(parts: Int) {
        val safeParts = parts.coerceIn(2, 10)
        val selected = _uiState.value.fractionSelected.coerceIn(0, safeParts)
        updateFraction(safeParts, selected)
        say(LabEvent.FractionCut(safeParts, selected, _uiState.value.fractionMode))
    }

    fun tapFractionSlice(index: Int) {
        val state = _uiState.value
        val selected = if (state.fractionSelected == index) 0 else index.coerceIn(0, state.fractionParts)
        updateFraction(state.fractionParts, selected)
        say(LabEvent.FractionCut(state.fractionParts, selected, state.fractionMode))
    }

    fun setFractionMode(mode: String) {
        _uiState.update { it.copy(fractionMode = mode) }
        val state = _uiState.value
        say(LabEvent.FractionCut(state.fractionParts, state.fractionSelected, mode))
    }

    private fun updateFraction(parts: Int, selected: Int) {
        _uiState.update {
            it.copy(
                fractionParts = parts,
                fractionSelected = selected,
                fractionWord = if (selected == 0) "Ninguna parte pintada" else narrator.fractionWord(selected, parts),
                fractionPercent = if (parts == 0) 0 else selected * 100 / parts,
            )
        }
    }

    private fun say(event: LabEvent) {
        speakAndDisplay(narrator.narrate(_uiState.value.unit, event))
    }
}
