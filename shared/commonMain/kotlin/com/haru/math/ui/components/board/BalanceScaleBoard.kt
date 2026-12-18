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
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruInk
import com.haru.math.ui.theme.HaruDimens
import com.haru.math.ui.theme.HaruType

/** Tablero reutilizable de balanza; sus botones solo mutan el estado local. */
@Composable
fun BalanceScaleBoard(
    leftCount: Int,
    rightCount: Int,
    instruction: String,
    onBalanceStep: (isLeft: Boolean, delta: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val left = leftCount.coerceIn(0, 20)
    val right = rightCount.coerceIn(0, 20)
    val stateText = when {
        left == right -> "equilibrada"
        left > right -> "baja del lado izquierdo"
        else -> "baja del lado derecho"
    }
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
                text = instruction.ifBlank { "Anade objetos a cada platillo" },
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = HaruInk,
            )
            Spacer(Modifier.height(HaruDimens.SpaceMd))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CountStepper(
                    label = "Izquierda",
                    count = left,
                    onStep = { onBalanceStep(true, it) },
                )
                CountStepper(
                    label = "Derecha",
                    count = right,
                    onStep = { onBalanceStep(false, it) },
                )
            }
            Spacer(Modifier.height(HaruDimens.SpaceMd))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .semantics { contentDescription = "Balanza $stateText" },
            ) {
                drawBalance(left, right)
            }
            Spacer(Modifier.height(HaruDimens.SpaceSm))
            Text(
                text = "Balanza $stateText",
                style = MaterialTheme.typography.labelMedium,
                color = HaruInk,
            )
        }
    }
}

@Composable
private fun CountStepper(
    label: String,
    count: Int,
    onStep: (Int) -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = HaruInk)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = { onStep(-1) },
                modifier = Modifier.defaultMinSize(
                    minWidth = HaruDimens.TouchTarget,
                    minHeight = HaruDimens.TouchTarget,
                ),
            ) {
                Text(text = "-", fontSize = HaruType.Key)
            }
            Text(
                text = "$count",
                style = MaterialTheme.typography.titleLarge,
                color = HaruInk,
                modifier = Modifier.padding(horizontal = HaruDimens.SpaceSm),
            )
            Button(
                onClick = { onStep(1) },
                modifier = Modifier.defaultMinSize(
                    minWidth = HaruDimens.TouchTarget,
                    minHeight = HaruDimens.TouchTarget,
                ),
            ) {
                Text(text = "+", fontSize = HaruType.Key)
            }
        }
    }
}

private fun DrawScope.drawBalance(left: Int, right: Int) {
    val centerX = size.width / 2
    val pivotY = size.height * 0.28f
    val tilt = ((right - left).coerceIn(-10, 10) / 10f) * size.height * 0.12f
    val beamY = pivotY + tilt
    val leftX = centerX - size.width * 0.30f
    val rightX = centerX + size.width * 0.30f

    drawLine(color = HaruInk, start = Offset(centerX, pivotY), end = Offset(centerX, size.height * 0.85f), strokeWidth = 10f)
    drawLine(color = HaruBlue, start = Offset(leftX, beamY), end = Offset(rightX, beamY), strokeWidth = 12f)
    drawCircle(color = HaruBlue, radius = 14f, center = Offset(centerX, pivotY))

    listOf(leftX to left, rightX to right).forEach { (x, count) ->
        val safe = count.coerceIn(0, 20)
        drawLine(color = HaruInk, start = Offset(x, beamY), end = Offset(x, beamY + 34f), strokeWidth = 5f)
        drawLine(color = HaruInk, start = Offset(x - 42f, beamY + 34f), end = Offset(x + 42f, beamY + 34f), strokeWidth = 6f)
        for (index in 0 until safe) {
            val column = index % 5
            val row = index / 5
            drawCircle(
                color = HaruBlue,
                radius = 10f,
                center = Offset(x - 28f + column * 14f, beamY + 26f - row * 14f),
            )
        }
    }
}
