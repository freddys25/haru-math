package com.haru.math.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.haru.math.BuildConfig
import com.haru.math.data.voice.VoiceManager
import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.lab.LabEvent
import com.haru.math.domain.lab.LabNarrator
import com.haru.math.domain.tutor.AvatarController
import com.haru.math.domain.tutor.HaruEmotion
import androidx.lifecycle.viewModelScope
import com.haru.math.domain.tutor.HaruPromptBuilder
import com.haru.math.domain.tutor.VoiceOutput
import com.haru.math.presentation.DebugLog
import com.haru.math.presentation.LabPresenter
import com.haru.math.presentation.LabUiState
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * Wrapper Android ViewModel que delega al LabPresenter multiplataforma.
 */
class LabViewModel(
    private val curriculum: CurriculumRepository,
    private val narrator: LabNarrator,
    private val avatar: AvatarController,
    private val voice: VoiceOutput,
    private val prompts: HaruPromptBuilder = HaruPromptBuilder(),
) : ViewModel() {

    var state by mutableStateOf(LabUiState())
        private set

    private val presenter = LabPresenter(
        curriculum = curriculum,
        narrator = narrator,
        avatar = avatar,
        voice = voice,
        prompts = prompts,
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

    fun load(unit: Int) = presenter.load(unit)

    fun speakAndDisplay(text: String, emotion: HaruEmotion = HaruEmotion.EXPLICANDO) =
        presenter.speakAndDisplay(text, emotion)

    fun tapObject() = presenter.tapObject()

    fun addBlocks(tensDelta: Int, onesDelta: Int) = presenter.addBlocks(tensDelta, onesDelta)

    fun tapPlate(side: Int) = presenter.tapPlate(side)

    fun swapSumands() = presenter.swapSumands()

    fun moveNumberLine(position: Int) = presenter.moveNumberLine(position)

    fun stepNumberLine(delta: Int) = presenter.stepNumberLine(delta)

    fun setGroups(rows: Int, perRow: Int) = presenter.setGroups(rows, perRow)

    fun rotateGroups() = presenter.rotateGroups()

    fun setFractionParts(parts: Int) = presenter.setFractionParts(parts)

    fun tapFractionSlice(index: Int) = presenter.tapFractionSlice(index)

    fun setFractionMode(mode: String) = presenter.setFractionMode(mode)
}