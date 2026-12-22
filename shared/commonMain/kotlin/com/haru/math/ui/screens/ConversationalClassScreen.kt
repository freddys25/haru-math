package com.haru.math.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haru.math.domain.curriculum.MissionBoardType
import com.haru.math.domain.tutor.LessonStage
import com.haru.math.presentation.ClassVoicePhase
import com.haru.math.presentation.ConversationalClassPresenter
import com.haru.math.ui.avatar.AvatarEmotion
import com.haru.math.ui.avatar.HaruAvatar25D
import com.haru.math.ui.avatar.rememberAvatarController
import com.haru.math.ui.avatar.rememberHaruAvatarAssets
import com.haru.math.ui.components.board.BalanceScaleBoard
import com.haru.math.ui.components.board.ObjectsCountBoard
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruGreen
import com.haru.math.ui.layout.HaruWindowSize
import com.haru.math.ui.layout.haruWindowSize
import com.haru.math.ui.theme.HaruDimens
import com.haru.math.ui.theme.HaruType

/**
 * Clase conversacional. COMPACT preserva el layout validado en Android.
 * EXPANDED/MEDIUM usan contenedor centrado y, en PC, dos columnas.
 */
@Composable
fun ConversationalClassScreen(
    presenter: ConversationalClassPresenter,
    onBack: () -> Unit,
    onCheckBoard: (String) -> Unit,
    onVoiceRequested: () -> Unit,
    onRepeatRequested: () -> Unit,
    onNextLevel: () -> Unit,
    modifier: Modifier = Modifier,
    avatarEmotion: AvatarEmotion = AvatarEmotion.ANIMANDO,
    speechRms: Float = 0f,
) {
    val state by presenter.state.collectAsState()
    var draft by remember { mutableStateOf("") }
    val completed = state.isCompleted || state.stage == LessonStage.MASTERED

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(horizontal = HaruDimens.ScreenHorizontal, vertical = HaruDimens.SpaceMd),
        contentAlignment = Alignment.TopCenter,
    ) {
        val sizeClass = haruWindowSize(maxWidth)
        val maxContent = when (sizeClass) {
            HaruWindowSize.EXPANDED -> 1140.dp
            HaruWindowSize.MEDIUM -> 720.dp
            HaruWindowSize.COMPACT -> maxWidth
        }

        if (sizeClass == HaruWindowSize.EXPANDED) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = maxContent)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(HaruDimens.SpaceLg),
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.38f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(HaruDimens.SpaceXs),
                ) {
                    ClassHeader(
                        state = state,
                        avatarEmotion = avatarEmotion,
                        speechRms = speechRms,
                        compactHeight = true,
                    )
                    InstructionCard(state = state)
                    VoiceAndHintCard(state = state)
                }
                Column(
                    modifier = Modifier.weight(0.62f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(HaruDimens.SpaceSm),
                ) {
                    BoardArea(state = state, presenter = presenter, modifier = Modifier.weight(1f), scrollable = true)
                    ActionArea(
                        state = state,
                        completed = completed,
                        draft = draft,
                        onDraftChange = { draft = it },
                        onCheckBoard = { onCheckBoard(draft); draft = "" },
                        onVoiceRequested = onVoiceRequested,
                        onRepeatRequested = onRepeatRequested,
                        onBack = onBack,
                        onNextLevel = onNextLevel,
                    )
                }
            }
        } else {
            val contentModifier = if (sizeClass == HaruWindowSize.MEDIUM) {
                Modifier.fillMaxWidth().widthIn(max = maxContent)
            } else {
                Modifier.fillMaxWidth()
            }
            Column(
                modifier = contentModifier,
                verticalArrangement = Arrangement.spacedBy(HaruDimens.SpaceSm),
            ) {
                ClassHeader(
                    state = state,
                    avatarEmotion = avatarEmotion,
                    speechRms = speechRms,
                )
                InstructionCard(state = state)
                BoardArea(state = state, presenter = presenter, modifier = Modifier.weight(1f))
                ActionArea(
                    state = state,
                    completed = completed,
                    draft = draft,
                    onDraftChange = { draft = it },
                    onCheckBoard = { onCheckBoard(draft); draft = "" },
                    onVoiceRequested = onVoiceRequested,
                    onRepeatRequested = onRepeatRequested,
                    onBack = onBack,
                    onNextLevel = onNextLevel,
                )
            }
        }
    }
}

@Composable
private fun ClassHeader(
    state: com.haru.math.presentation.ConversationalClassUiState,
    avatarEmotion: AvatarEmotion,
    speechRms: Float,
    compactHeight: Boolean = false,
) {
    // La emoción explicita de la pantalla tiene prioridad; si no se especifica,
    // se deriva del estado del aula para reaccionar en vivo.
    val effectiveEmotion = when {
        avatarEmotion != AvatarEmotion.ANIMANDO -> avatarEmotion
        state.isCompleted || state.stage == LessonStage.MASTERED -> AvatarEmotion.CELEBRANDO
        state.voicePhase == ClassVoicePhase.SPEAKING -> AvatarEmotion.EXPLICANDO
        state.voicePhase == ClassVoicePhase.THINKING || state.voicePhase == ClassVoicePhase.LISTENING -> AvatarEmotion.PENSANDO
        else -> AvatarEmotion.ANIMANDO
    }
    Row(
        modifier = Modifier.fillMaxWidth().height(if (compactHeight) 148.dp else 168.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HaruDimens.SpaceMd),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Clase con Haru",
                style = MaterialTheme.typography.titleLarge,
                fontSize = HaruType.Title,
            )
            Text(
                text = state.haruSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Start,
            )
            Spacer(Modifier.height(HaruDimens.SpaceXs))
            Text(
                text = "Reto ${state.currentStepIndex + 1} de ${state.totalSteps}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(HaruDimens.SpaceXs))
            StepDots(current = state.currentStepIndex, total = state.totalSteps)
            Text(
                text = voiceLabel(state.voicePhase),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        HaruAvatar25D(
            controller = rememberAvatarController(),
            assets = rememberHaruAvatarAssets(),
            modifier = Modifier.size(
                width = if (compactHeight) 116.dp else 132.dp,
                height = if (compactHeight) 136.dp else 156.dp,
            ),
            emotion = effectiveEmotion,
            speechRms = speechRms,
        )
    }
}

@Composable
private fun InstructionCard(state: com.haru.math.presentation.ConversationalClassUiState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF4D6)),
    ) {
        Column(modifier = Modifier.padding(HaruDimens.SpaceMd)) {
            Text(
                text = state.currentInstruction.ifBlank { state.instructionShort },
                style = MaterialTheme.typography.titleMedium,
                fontSize = HaruType.Subtitle,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            val feedback = state.lastStepFeedback?.takeIf { it.isNotBlank() }
            if (feedback != null) {
                Text(
                    text = feedback,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun VoiceAndHintCard(state: com.haru.math.presentation.ConversationalClassUiState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
    ) {
        Column(modifier = Modifier.padding(HaruDimens.SpaceMd), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text = "Guia de voz", style = MaterialTheme.typography.labelLarge)
            Text(text = voiceLabel(state.voicePhase), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            Text(text = "Puedes hablar, repetir o responder con texto.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun BoardArea(
    state: com.haru.math.presentation.ConversationalClassUiState,
    presenter: ConversationalClassPresenter,
    modifier: Modifier = Modifier,
    scrollable: Boolean = false,
) {
    Column(
        modifier = if (scrollable) {
            modifier.fillMaxWidth().verticalScroll(rememberScrollState())
        } else {
            modifier.fillMaxWidth()
        },
        verticalArrangement = Arrangement.spacedBy(HaruDimens.SpaceSm),
    ) {
        when (state.mission?.boardType) {
            MissionBoardType.OBJECTS_COUNT -> ObjectsCountBoard(
                objectCount = state.objectCount,
                countedIndices = state.countedIndices,
                theme = state.boardTheme,
                highlightIndices = state.highlightIndices,
                instruction = state.currentInstruction,
                onObjectTapped = presenter::onObjectTapped,
            )

            MissionBoardType.BALANCE_SCALE -> BalanceScaleBoard(
                leftCount = state.leftCount,
                rightCount = state.rightCount,
                instruction = state.currentInstruction,
                onBalanceStep = presenter::onBalanceStep,
            )

            else -> Unit
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White),
        ) {
            Column(modifier = Modifier.padding(HaruDimens.SpaceMd)) {
                Text(
                    text = "Conversacion",
                    style = MaterialTheme.typography.labelLarge,
                )
                val recent = state.history.takeLast(4)
                recent.forEach { turn ->
                    Text(
                        text = "${turn.role}: ${turn.text}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (state.statusMessage.isNotBlank()) {
                    Text(
                        text = state.statusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionArea(
    state: com.haru.math.presentation.ConversationalClassUiState,
    completed: Boolean,
    draft: String,
    onDraftChange: (String) -> Unit,
    onCheckBoard: () -> Unit,
    onVoiceRequested: () -> Unit,
    onRepeatRequested: () -> Unit,
    onBack: () -> Unit,
    onNextLevel: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(HaruDimens.SpaceSm),
    ) {
        if (completed) {
            CompletionCard(
                message = state.lastHaruMessage.ifBlank { state.haruSubtitle },
                canContinue = state.nextLevelId != null,
                onNextLevel = onNextLevel,
                onBackToMap = onBack,
            )
        } else {
            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                label = { Text("Responde a Haru (opcional)") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onCheckBoard,
                    modifier = Modifier
                        .defaultMinSize(
                            minWidth = HaruDimens.TouchTarget,
                            minHeight = HaruDimens.TouchTarget,
                        )
                        .weight(1f),
                    enabled = !state.isLoading && !state.isSavingProgress,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(text = "\u00A1Listo!", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onVoiceRequested,
                    modifier = Modifier
                        .defaultMinSize(
                            minWidth = HaruDimens.TouchTarget,
                            minHeight = HaruDimens.TouchTarget,
                        )
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(text = "Hablar", maxLines = 1)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onRepeatRequested,
                    modifier = Modifier
                        .defaultMinSize(
                            minWidth = HaruDimens.TouchTarget,
                            minHeight = HaruDimens.TouchTarget,
                        )
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(text = "Repetir", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier
                        .defaultMinSize(
                            minWidth = HaruDimens.TouchTarget,
                            minHeight = HaruDimens.TouchTarget,
                        )
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(text = "Salir", maxLines = 1)
                }
            }
        }
        if (state.isSavingProgress && !completed) {
            Text(
                text = "Guardando progreso...",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun StepDots(current: Int, total: Int) {
    if (total <= 0) return
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(total) { index ->
            val color = when {
                index < current -> HaruGreen
                index == current -> HaruBlue
                else -> Color(0xFFE5E5E5)
            }
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(color, CircleShape),
            )
        }
    }
}

@Composable
private fun CompletionCard(
    message: String,
    canContinue: Boolean,
    onNextLevel: () -> Unit,
    onBackToMap: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F7D6)),
    ) {
        Column(
            modifier = Modifier.padding(HaruDimens.SpaceMd),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(HaruDimens.SpaceSm),
        ) {
            Text(
                text = "Nivel completado!",
                style = MaterialTheme.typography.titleLarge,
                fontSize = HaruType.Title,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            if (canContinue) {
                Button(
                    onClick = onNextLevel,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = "Siguiente nivel", maxLines = 1)
                }
            }
            Button(
                onClick = onBackToMap,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = "Volver al mapa", maxLines = 1)
            }
        }
    }
}

private fun voiceLabel(phase: ClassVoicePhase): String = when (phase) {
    ClassVoicePhase.IDLE -> "Haru esta listo"
    ClassVoicePhase.LISTENING -> "Haru te escucha"
    ClassVoicePhase.THINKING -> "Haru esta pensando"
    ClassVoicePhase.SPEAKING -> "Haru esta hablando"
}

