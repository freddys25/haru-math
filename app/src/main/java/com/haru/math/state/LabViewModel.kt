package com.haru.math.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.util.Log
import androidx.lifecycle.ViewModel
import com.haru.math.BuildConfig
import com.haru.math.data.voice.VoiceManager
import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.lab.LabEvent
import com.haru.math.domain.lab.LabNarrator
import com.haru.math.domain.tutor.AvatarController
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.HaruPromptBuilder

data class LabUiState(
    val unit: Int = 1,
    val title: String = "",
    val description: String = "",
    val introSpeech: String = "",
    val stageActionPrompt: String = "",
    /**Espejo exacto de lo que Haru está diciendo en este instante. */
    val haruBubbleText: String = "",
    val narration: String = "",
    val objectsTapped: Int = 0,
    val numberLinePosition: Int = 0,
    val groupRows: Int = 3,
    val groupPerRow: Int = 4,
    val groupsRotated: Boolean = false,
    val fractionParts: Int = 4,
    val fractionSelected: Int = 1,
    val fractionMode: String = "fraction",
    val fractionWord: String = "Un cuarto",
    val fractionPercent: Int = 25,
)

/**
 * Laboratorios contextuales: el único punto de salida de voz es [speakAndDisplay],
 * que sincroniza la tarjeta "Haru te dice", la emoción, el lip-sync y la voz femenina.
 */
class LabViewModel(
    private val curriculum: CurriculumRepository,
    private val narrator: LabNarrator,
    private val avatar: AvatarController,
    private val voice: VoiceManager,
    private val prompts: HaruPromptBuilder = HaruPromptBuilder(),
) : ViewModel() {

    var state by mutableStateOf(LabUiState())
        private set

    fun load(unit: Int) {
        val lab = curriculum.lab(unit)
        val intro = prompts.labIntro(unit)
        state = LabUiState(
            unit = unit,
            title = lab?.title.orEmpty(),
            description = lab?.description.orEmpty(),
            introSpeech = intro,
            stageActionPrompt = prompts.labStagePrompt(unit),
        )
        speakAndDisplay(intro, HaruEmotion.ANIMO_CURIOSO)
    }

    /** Voz y tarjeta se actualizan a la vez: ningún control puede cambiar una sin la otra. */
    fun speakAndDisplay(text: String, emotion: HaruEmotion = HaruEmotion.EXPLICANDO) {
        if (text.isBlank()) return
        state = state.copy(haruBubbleText = text, narration = text)
        avatar.setEmotion(emotion)
        if (BuildConfig.DEBUG) {
            Log.i(
                "HaruDebug",
                "HARU_SPEAK voice=${voice::class.java.simpleName} emotion=${emotion.name} text=$text",
            )
        }
        voice.speak(
            text = text,
            emotion = emotion,
            onAmplitude = { amplitude -> avatar.setMouthAmplitude(amplitude) },
        )
    }

    fun tapObject() {
        val tapped = state.objectsTapped + 1
        val tens = tapped / 10
        val ones = tapped % 10
        state = state.copy(objectsTapped = tapped)
        say(LabEvent.ObjectsGrouped(tapped, tens, ones))
    }

    /** Steppers +10 / -10 / +1 / -1 del laboratorio de cantidades. */
    fun addBlocks(tensDelta: Int, onesDelta: Int) {
        val total = (state.objectsTapped + tensDelta * 10 + onesDelta).coerceIn(0, 99)
        state = state.copy(objectsTapped = total)
        say(LabEvent.ObjectsGrouped(total, total / 10, total % 10))
    }

    fun tapPlate(side: Int) {
        val left = state.groupRows
        val right = state.groupPerRow
        state = if (side == 1) {
            state.copy(groupRows = (left + 1).coerceAtMost(12))
        } else {
            state.copy(groupPerRow = (right + 1).coerceAtMost(12))
        }
        say(LabEvent.PlateTapped(state.groupRows, state.groupPerRow, side))
    }

    fun swapSumands() {
        val a = state.groupRows
        val b = state.groupPerRow
        state = state.copy(groupRows = b, groupPerRow = a)
        say(LabEvent.SumandsSwapped(a, b, a + b))
    }

    fun moveNumberLine(position: Int) {
        val previous = state.numberLinePosition
        val target = position.coerceIn(-10, 10)
        if (target == previous) return
        state = state.copy(numberLinePosition = target)
        say(LabEvent.NumberLineMoved(previous, target, maxOf(0, -target)))
    }

    fun stepNumberLine(delta: Int) = moveNumberLine(state.numberLinePosition + delta)

    fun setGroups(rows: Int, perRow: Int) {
        val safeRows = rows.coerceIn(1, 10)
        val safePerRow = perRow.coerceIn(1, 10)
        state = state.copy(groupRows = safeRows, groupPerRow = safePerRow, groupsRotated = false)
        say(LabEvent.GroupBuilt(safeRows, safePerRow, safeRows * safePerRow))
    }

    /** Gira la cuadrícula para comprobar que A × B y B × A dan el mismo total. */
    fun rotateGroups() {
        val rows = state.groupPerRow
        val perRow = state.groupRows
        state = state.copy(groupRows = rows, groupPerRow = perRow, groupsRotated = !state.groupsRotated)
        say(LabEvent.GroupBuilt(rows, perRow, rows * perRow, rotated = true))
    }

    fun setFractionParts(parts: Int) {
        val safeParts = parts.coerceIn(2, 10)
        val selected = state.fractionSelected.coerceIn(0, safeParts)
        updateFraction(safeParts, selected)
        say(LabEvent.FractionCut(safeParts, selected, state.fractionMode))
    }

    /** Toca una porción para pintarla; si ya estaba pintada, se despinta. */
    fun tapFractionSlice(index: Int) {
        val selected = if (state.fractionSelected == index) 0 else index.coerceIn(0, state.fractionParts)
        updateFraction(state.fractionParts, selected)
        say(LabEvent.FractionCut(state.fractionParts, selected, state.fractionMode))
    }

    fun setFractionMode(mode: String) {
        state = state.copy(fractionMode = mode)
        say(LabEvent.FractionCut(state.fractionParts, state.fractionSelected, mode))
    }

    private fun updateFraction(parts: Int, selected: Int) {
        state = state.copy(
            fractionParts = parts,
            fractionSelected = selected,
            fractionWord = if (selected == 0) "Ninguna parte pintada" else narrator.fractionWord(selected, parts),
            fractionPercent = if (parts == 0) 0 else selected * 100 / parts,
        )
    }

    private fun say(event: LabEvent) {
        speakAndDisplay(narrator.narrate(state.unit, event))
    }
}
