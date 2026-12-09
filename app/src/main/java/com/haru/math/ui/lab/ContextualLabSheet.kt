package com.haru.math.ui.lab

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haru.math.domain.math.VisualKind
import com.haru.math.domain.math.VisualSpec
import com.haru.math.graphics.ProceduralVisual
import com.haru.math.presentation.LabUiState
import com.haru.math.state.LabViewModel
import com.haru.math.ui.components.HaruButton

/** Panel contextual: nunca saca al niño del tema de la lección actual. */
@Composable
fun ContextualLabSheet(
    visible: Boolean,
    viewModel: LabViewModel,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val state = viewModel.state

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .matchParentSize()
                .background(Color(0x88000000))
                .clickable(onClick = onDismiss),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .background(Color.White)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
        ) {
            Text("Haru te dice", style = MaterialTheme.typography.h6, color = Color(0xFF1899D6))
            Spacer(Modifier.height(4.dp))
            Text(
                state.haruBubbleText.ifBlank { "Toca los objetos y Haru te contará qué pasa." },
                style = MaterialTheme.typography.body1,
                color = Color(0xFF334455),
            )
            Spacer(Modifier.height(12.dp))
            Text("Laboratorio · ${state.title}", style = MaterialTheme.typography.h6)
            Text(state.description, style = MaterialTheme.typography.body2, color = Color(0xFF666666))
            Text(state.stageActionPrompt, style = MaterialTheme.typography.body2, color = Color(0xFF46A302))
            Spacer(Modifier.height(14.dp))

            when (state.unit) {
                1 -> QuantityLab(viewModel, state)
                2 -> BalanceLab(viewModel, state)
                3 -> NumberLineLab(viewModel, state)
                4 -> GroupFactoryLab(viewModel, state)
                5 -> FractionLab(viewModel, state)
                else -> Text("Este tema todavía no tiene laboratorio.")
            }

            Spacer(Modifier.height(18.dp))
            HaruButton("Volver al ejercicio", onDismiss, Modifier.fillMaxWidth(), Color(0xFF58CC02))
        }
    }
}

@Composable
private fun QuantityLab(viewModel: LabViewModel, state: LabUiState) {
    val count = state.objectsTapped
    ProceduralVisual(
        VisualSpec(VisualKind.TENS_ONES, valueA = count / 10, valueB = count % 10),
        Modifier.fillMaxWidth().height(150.dp),
        onStageElementTapped = { value ->
            if (value == 10) viewModel.addBlocks(1, 0) else viewModel.addBlocks(0, 1)
        },
    )
    Row(Modifier.fillMaxWidth()) {
        StepButton("-10", Modifier.weight(1f)) { viewModel.addBlocks(-1, 0) }
        Spacer(Modifier.width(6.dp))
        StepButton("-1", Modifier.weight(1f)) { viewModel.addBlocks(0, -1) }
        Spacer(Modifier.width(6.dp))
        StepButton("+1", Modifier.weight(1f)) { viewModel.addBlocks(0, 1) }
        Spacer(Modifier.width(6.dp))
        StepButton("+10", Modifier.weight(1f)) { viewModel.addBlocks(1, 0) }
    }
    Text("Decenas: ${count / 10} · Unidades: ${count % 10}", fontWeight = FontWeight.Bold)
}

@Composable
private fun BalanceLab(viewModel: LabViewModel, state: LabUiState) {
    ProceduralVisual(
        VisualSpec(VisualKind.BALANCE, valueA = state.groupRows, valueB = state.groupPerRow),
        Modifier.fillMaxWidth().height(150.dp),
        onStageElementTapped = { viewModel.tapPlate(it) },
    )
    Text("${state.groupRows} + ${state.groupPerRow}  ↔  ${state.groupPerRow} + ${state.groupRows}", style = MaterialTheme.typography.h6)
    HaruButton(
        "Invertir sumandos",
        { viewModel.swapSumands() },
        Modifier.fillMaxWidth(),
        Color(0xFF1CB0F6),
        fontSize = 16,
        height = 52.dp,
    )
}

@Composable
private fun NumberLineLab(viewModel: LabViewModel, state: LabUiState) {
    ProceduralVisual(
        VisualSpec(VisualKind.NUMBER_LINE, count = state.numberLinePosition),
        Modifier.fillMaxWidth().height(150.dp),
        onStageElementTapped = { viewModel.moveNumberLine(it) },
    )
    Text("Ficha en: ${state.numberLinePosition}", style = MaterialTheme.typography.h6)
    Row(Modifier.fillMaxWidth()) {
        StepButton("-5", Modifier.weight(1f)) { viewModel.stepNumberLine(-5) }
        Spacer(Modifier.width(6.dp))
        StepButton("-1", Modifier.weight(1f)) { viewModel.stepNumberLine(-1) }
        Spacer(Modifier.width(6.dp))
        StepButton("+1", Modifier.weight(1f)) { viewModel.stepNumberLine(1) }
        Spacer(Modifier.width(6.dp))
        StepButton("+5", Modifier.weight(1f)) { viewModel.stepNumberLine(5) }
    }
}

@Composable
private fun GroupFactoryLab(viewModel: LabViewModel, state: LabUiState) {
    ProceduralVisual(
        VisualSpec(VisualKind.GROUP_ROWS, groups = state.groupRows, perGroup = state.groupPerRow),
        Modifier.fillMaxWidth().height(180.dp),
        onStageElementTapped = { viewModel.setGroups(it, state.groupPerRow) },
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Filas: ${state.groupRows}")
        StepButton("−", Modifier.weight(1f)) { viewModel.setGroups(state.groupRows - 1, state.groupPerRow) }
        Spacer(Modifier.width(6.dp))
        StepButton("+", Modifier.weight(1f)) { viewModel.setGroups(state.groupRows + 1, state.groupPerRow) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Por fila: ${state.groupPerRow}")
        StepButton("−", Modifier.weight(1f)) { viewModel.setGroups(state.groupRows, state.groupPerRow - 1) }
        Spacer(Modifier.width(6.dp))
        StepButton("+", Modifier.weight(1f)) { viewModel.setGroups(state.groupRows, state.groupPerRow + 1) }
    }
    HaruButton(
        "Girar cuadrícula",
        { viewModel.rotateGroups() },
        Modifier.fillMaxWidth(),
        Color(0xFFCE82FF),
        fontSize = 16,
        height = 52.dp,
    )
    Text("${state.groupRows} × ${state.groupPerRow} = ${state.groupRows * state.groupPerRow}", style = MaterialTheme.typography.h6)
}

@Composable
private fun FractionLab(viewModel: LabViewModel, state: LabUiState) {
    ProceduralVisual(
        VisualSpec(VisualKind.PIE, parts = state.fractionParts, selectedParts = state.fractionSelected),
        Modifier.fillMaxWidth().height(180.dp),
        onStageElementTapped = { viewModel.tapFractionSlice(it) },
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Partes: ${state.fractionParts}")
        StepButton("−", Modifier.weight(1f)) { viewModel.setFractionParts(state.fractionParts - 1) }
        Spacer(Modifier.width(6.dp))
        StepButton("+", Modifier.weight(1f)) { viewModel.setFractionParts(state.fractionParts + 1) }
    }
    Text(state.fractionWord, style = MaterialTheme.typography.h6, color = Color(0xFF2B70C9))
    Text("${state.fractionSelected} ÷ ${state.fractionParts} = ${state.fractionPercent}% del pastel")
    Row(Modifier.fillMaxWidth()) {
        StepButton("a/b", Modifier.weight(1f)) { viewModel.setFractionMode("fraction") }
        Spacer(Modifier.width(6.dp))
        StepButton("a ÷ b", Modifier.weight(1f)) { viewModel.setFractionMode("division") }
        Spacer(Modifier.width(6.dp))
        StepButton("b × a", Modifier.weight(1f)) { viewModel.setFractionMode("multiplication") }
    }
}

@Composable
private fun StepButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    HaruButton(
        text,
        onClick,
        modifier,
        Color(0xFFFFC800),
        fontSize = 16,
        height = 48.dp,
    )
}
