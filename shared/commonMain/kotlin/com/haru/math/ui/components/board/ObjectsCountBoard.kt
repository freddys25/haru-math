package com.haru.math.ui.components.board

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haru.math.presentation.BoardTheme
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruGreen
import com.haru.math.ui.graphics.HaruInk
import com.haru.math.ui.graphics.HaruYellow
import com.haru.math.ui.theme.HaruDimens
import com.haru.math.ui.theme.HaruType

/** Tablero reutilizable de conteo: los toques solo cambian estado local. */
@Composable
fun ObjectsCountBoard(
    objectCount: Int,
    countedIndices: Set<Int>,
    theme: BoardTheme,
    highlightIndices: Set<Int>,
    instruction: String,
    onObjectTapped: (Int) -> Unit,
    onCountChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = theme.colors()
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(HaruDimens.CardRadius),
        colors = CardDefaults.cardColors(containerColor = Color.White),
    ) {
        Column(
            modifier = Modifier.padding(HaruDimens.SpaceLg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = instruction.ifBlank { "Toca cada objeto para contar" },
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = HaruInk,
            )
            Spacer(Modifier.height(HaruDimens.SpaceMd))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { onCountChanged(-1) },
                    modifier = Modifier
                        .defaultMinSize(minWidth = HaruDimens.TouchTarget, minHeight = HaruDimens.TouchTarget)
                        .semantics { contentDescription = "Quitar un objeto" },
                ) {
                    Text(text = "-", fontSize = HaruType.Key)
                }
                Text(
                    text = "$objectCount",
                    style = MaterialTheme.typography.headlineMedium,
                    color = HaruInk,
                    modifier = Modifier.padding(horizontal = HaruDimens.SpaceLg),
                )
                Button(
                    onClick = { onCountChanged(1) },
                    modifier = Modifier
                        .defaultMinSize(minWidth = HaruDimens.TouchTarget, minHeight = HaruDimens.TouchTarget)
                        .semantics { contentDescription = "Anadir un objeto" },
                ) {
                    Text(text = "+", fontSize = HaruType.Key)
                }
            }
            Spacer(Modifier.height(HaruDimens.SpaceMd))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .semantics { contentDescription = "Pizarra de conteo con $objectCount objetos" },
            ) {
                drawCountObjects(objectCount, countedIndices, highlightIndices, colors)
            }
            Spacer(Modifier.height(HaruDimens.SpaceSm))
            Text(
                text = "Contados: ${countedIndices.size} de $objectCount",
                style = MaterialTheme.typography.labelMedium,
                color = HaruInk,
            )
        }
    }
}

private data class BoardColors(val primary: Color, val accent: Color)

@Composable
private fun BoardTheme.colors(): BoardColors = when (this) {
    BoardTheme.APPLES -> BoardColors(HaruGreen, HaruYellow)
    BoardTheme.STARS -> BoardColors(HaruYellow, HaruBlue)
    BoardTheme.MANGOS -> BoardColors(HaruYellow, HaruGreen)
}

private fun DrawScope.drawCountObjects(
    count: Int,
    counted: Set<Int>,
    highlighted: Set<Int>,
    colors: BoardColors,
) {
    val safeCount = count.coerceIn(0, 20)
    if (safeCount == 0) return
    val columns = if (safeCount <= 5) 5 else 10
    val cell = size.width / columns
    val radius = minOf(cell, size.height / ((safeCount + columns - 1) / columns).coerceAtLeast(1)) * 0.32f
    for (index in 0 until safeCount) {
        val row = index / columns
        val column = index % columns
        val center = Offset(
            x = cell * (column + 0.5f),
            y = radius * 1.5f + row * radius * 2.6f,
        )
        val base = when {
            index in counted -> colors.primary
            index in highlighted -> colors.accent
            else -> Color(0xFFE5E5E5)
        }
        drawCircle(color = base, radius = radius, center = center)
        drawCircle(color = Color.White, radius = radius * 0.28f, center = center.copy(y = center.y - radius * 0.35f))
    }
}
