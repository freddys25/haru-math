package com.haru.math.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haru.math.domain.curriculum.MissionBoardType
import com.haru.math.presentation.ClassVoicePhase
import com.haru.math.presentation.ConversationalClassPresenter
import com.haru.math.ui.components.board.BalanceScaleBoard
import com.haru.math.ui.components.board.ObjectsCountBoard
import com.haru.math.ui.theme.HaruDimens
import com.haru.math.ui.theme.HaruType

/**
 * Clase conversacional de tres zonas fijas para las misiones N1 y N2.
 *
 * La raiz es una Columna con insets seguros; no hay cajas flotantes ni widgets
 * superpuestos. El avatar real se inyecta desde Android en [haruAvatarSlot].
 */
@Composable
fun ConversationalClassScreen(
    presenter: ConversationalClassPresenter,
    onBack: () -> Unit,
    onSubmit: (String) -> Unit,
    onVoiceRequested: () -> Unit,
    onRepeatRequested: () -> Unit,
    haruAvatarSlot: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by presenter.state.collectAsState()
    var draft by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.displayCutout)
            .padding(horizontal = HaruDimens.ScreenHorizontal, vertical = HaruDimens.SpaceMd),
        verticalArrangement = Arrangement.spacedBy(HaruDimens.SpaceSm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(168.dp),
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
                    text = voiceLabel(state.voicePhase),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            haruAvatarSlot(Modifier.size(width = 132.dp, height = 156.dp))
        }

        Column(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(HaruDimens.SpaceSm),
        ) {
            when (state.mission?.boardType) {
                MissionBoardType.OBJECTS_COUNT -> ObjectsCountBoard(
                    objectCount = state.objectCount,
                    countedIndices = state.countedIndices,
                    theme = state.boardTheme,
                    highlightIndices = state.highlightIndices,
                    instruction = state.instructionShort,
                    onObjectTapped = presenter::onObjectTapped,
                    onCountChanged = presenter::onCountChanged,
                )

                MissionBoardType.BALANCE_SCALE -> BalanceScaleBoard(
                    leftCount = state.leftCount,
                    rightCount = state.rightCount,
                    instruction = state.instructionShort,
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

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(HaruDimens.SpaceSm),
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text("Responde a Haru") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onVoiceRequested,
                    modifier = Modifier.defaultMinSize(
                        minWidth = HaruDimens.TouchTarget,
                        minHeight = HaruDimens.TouchTarget,
                    ).weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(text = "Hablar", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onSubmit(draft)
                            draft = ""
                        }
                    },
                    modifier = Modifier.defaultMinSize(
                        minWidth = HaruDimens.TouchTarget,
                        minHeight = HaruDimens.TouchTarget,
                    ).weight(1f),
                    enabled = draft.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(text = "Enviar", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onRepeatRequested,
                    modifier = Modifier.defaultMinSize(
                        minWidth = HaruDimens.TouchTarget,
                        minHeight = HaruDimens.TouchTarget,
                    ).weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(text = "Repetir", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onBack,
                    modifier = Modifier.defaultMinSize(
                        minWidth = HaruDimens.TouchTarget,
                        minHeight = HaruDimens.TouchTarget,
                    ).weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(text = "Salir", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
            if (state.isSavingProgress) {
                Text(
                    text = "Guardando progreso...",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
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
