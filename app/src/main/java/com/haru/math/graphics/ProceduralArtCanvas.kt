package com.haru.math.graphics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.pointer.pointerInput
import com.haru.math.domain.math.VisualKind
import com.haru.math.domain.math.VisualSpec
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

val HaruGreen = Color(0xFF58CC02)
val HaruGreenShadow = Color(0xFF46A302)
val HaruBlue = Color(0xFF1CB0F6)
val HaruBlueShadow = Color(0xFF1899D6)
val HaruOrange = Color(0xFFFF9600)
val HaruOrangeShadow = Color(0xFFCC7800)
val HaruYellow = Color(0xFFFFC800)
val HaruYellowShadow = Color(0xFFE5B400)
val HaruCoral = Color(0xFFFF4B4B)
val HaruCoralShadow = Color(0xFFEA2B2B)
val HaruPurple = Color(0xFFCE82FF)
val HaruPurpleShadow = Color(0xFFA568CC)
val HaruDeepBlue = Color(0xFF2B70C9)
val HaruBackground = Color(0xFFF7F9FA)
val HaruCard = Color(0xFFFFFFFF)
val HaruInk = Color(0xFF4B4B4B)
val HaruMuted = Color(0xFFE5E5E5)

fun DrawScope.drawApple(center: Offset, radius: Float, color: Color = HaruCoral) {
    drawCircle(color, radius, center.copy(y = center.y + radius * 0.12f))
    drawCircle(
        color = color.copy(alpha = 0.75f),
        radius = radius * 0.42f,
        center = center.copy(x = center.x - radius * 0.35f, y = center.y - radius * 0.28f),
    )
    val stem = Path().apply {
        moveTo(center.x, center.y - radius * 0.85f)
        quadraticBezierTo(center.x + radius * 0.1f, center.y - radius * 1.3f, center.x + radius * 0.35f, center.y - radius * 1.35f)
    }
    drawPath(stem, Color(0xFF7B4B2A), style = androidx.compose.ui.graphics.drawscope.Stroke(radius * 0.16f))
    val leaf = Path().apply {
        moveTo(center.x + radius * 0.05f, center.y - radius * 1.1f)
        quadraticBezierTo(center.x + radius * 0.5f, center.y - radius * 1.6f, center.x + radius * 0.75f, center.y - radius * 1.05f)
        quadraticBezierTo(center.x + radius * 0.4f, center.y - radius * 0.95f, center.x + radius * 0.05f, center.y - radius * 1.1f)
    }
    drawPath(leaf, HaruGreen)
}

fun DrawScope.drawStar(center: Offset, radius: Float, color: Color = HaruYellow) {
    val path = Path()
    for (index in 0 until 10) {
        val angle = -Math.PI.toFloat() / 2f + index * Math.PI.toFloat() / 5f
        val r = if (index % 2 == 0) radius else radius * 0.45f
        val point = Offset(center.x + r * cos(angle), center.y + r * sin(angle))
        if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
    }
    path.close()
    drawPath(path, color)
}

fun DrawScope.drawBlock(topLeft: Offset, size: Float, color: Color = HaruBlue) {
    val rect = androidx.compose.ui.geometry.Rect(topLeft, Size(size, size))
    drawRoundRect(color, topLeft, Size(size, size), androidx.compose.ui.geometry.CornerRadius(size * 0.2f))
    drawRoundRect(
        color = color.copy(alpha = 0.55f),
        topLeft = Offset(rect.left + size * 0.15f, rect.top + size * 0.15f),
        size = Size(size * 0.7f, size * 0.14f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(size * 0.07f),
    )
}

fun DrawScope.drawChest(center: Offset, width: Float, height: Float) {
    val left = center.x - width / 2f
    val top = center.y - height / 2f
    drawRoundRect(
        color = Color(0xFF9B5A2E),
        topLeft = Offset(left, top + height * 0.35f),
        size = Size(width, height * 0.65f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(height * 0.12f),
    )
    drawRoundRect(
        color = HaruOrange,
        topLeft = Offset(left, top),
        size = Size(width, height * 0.42f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(height * 0.2f),
    )
    drawRoundRect(
        color = HaruYellow,
        topLeft = Offset(center.x - width * 0.08f, center.y - height * 0.05f),
        size = Size(width * 0.16f, height * 0.28f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(width * 0.04f),
    )
}

fun DrawScope.drawMedal(center: Offset, radius: Float) {
    drawCircle(HaruBlue, radius, center.copy(y = center.y - radius * 0.5f))
    drawCircle(HaruYellow, radius * 0.85f, center)
    drawStar(center, radius * 0.55f, Color(0xFFFFFFFF))
}

/** Corona de los nodos completados. */
fun DrawScope.drawCrown(center: Offset, radius: Float, color: Color = HaruYellow) {
    val path = Path().apply {
        moveTo(center.x - radius, center.y + radius * 0.5f)
        lineTo(center.x - radius * 0.8f, center.y - radius * 0.6f)
        lineTo(center.x - radius * 0.3f, center.y)
        lineTo(center.x, center.y - radius * 0.8f)
        lineTo(center.x + radius * 0.3f, center.y)
        lineTo(center.x + radius * 0.8f, center.y - radius * 0.6f)
        lineTo(center.x + radius, center.y + radius * 0.5f)
        close()
    }
    drawPath(path, color)
    repeat(3) { index ->
        val x = center.x + (index - 1) * radius * 0.8f
        drawCircle(Color.White, radius * 0.12f, Offset(x, center.y - radius * 0.72f))
    }
}

/** Llama naranja de la barra de racha. */
fun DrawScope.drawFlame(center: Offset, radius: Float) {
    val outer = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticBezierTo(center.x + radius * 0.85f, center.y - radius * 0.1f, center.x + radius * 0.45f, center.y + radius * 0.75f)
        quadraticBezierTo(center.x, center.y + radius, center.x - radius * 0.45f, center.y + radius * 0.75f)
        quadraticBezierTo(center.x - radius * 0.85f, center.y - radius * 0.1f, center.x, center.y - radius)
        close()
    }
    drawPath(outer, HaruOrange)
    val inner = Path().apply {
        moveTo(center.x, center.y - radius * 0.35f)
        quadraticBezierTo(center.x + radius * 0.4f, center.y + radius * 0.1f, center.x, center.y + radius * 0.6f)
        quadraticBezierTo(center.x - radius * 0.4f, center.y + radius * 0.1f, center.x, center.y - radius * 0.35f)
        close()
    }
    drawPath(inner, HaruYellow)
}

/** Matraz para los nodos de laboratorio. */
fun DrawScope.drawFlask(center: Offset, radius: Float, color: Color = HaruBlue) {
    val neckWidth = radius * 0.36f
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - neckWidth / 2f, center.y - radius),
        size = Size(neckWidth, radius * 0.9f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius * 0.1f),
    )
    val body = Path().apply {
        moveTo(center.x - neckWidth / 2f, center.y - radius * 0.1f)
        lineTo(center.x - radius * 0.8f, center.y + radius * 0.75f)
        quadraticBezierTo(center.x, center.y + radius * 1.05f, center.x + radius * 0.8f, center.y + radius * 0.75f)
        lineTo(center.x + neckWidth / 2f, center.y - radius * 0.1f)
        close()
    }
    drawPath(body, color.copy(alpha = 0.85f))
    drawCircle(Color.White, radius * 0.16f, center.copy(x = center.x + radius * 0.28f, y = center.y + radius * 0.28f))
}

/** Partículas de confeti deterministas para celebrar un acierto. */
fun DrawScope.drawConfetti(origin: Offset, count: Int = 18) {
    val colors = listOf(HaruGreen, HaruBlue, HaruOrange, HaruYellow, HaruCoral, HaruPurple)
    repeat(count.coerceIn(1, 40)) { index ->
        val angle = -Math.PI.toFloat() / 2f + index * (Math.PI.toFloat() * 1.4f / count)
        val distance = 18f + (index % 4) * 9f
        val center = Offset(
            origin.x + cos(angle) * distance * 2.4f,
            origin.y - sin(angle) * distance,
        )
        drawCircle(colors[index % colors.size], 3.5f + (index % 3), center)
    }
}

/** Fondo procedural con burbujas suaves; se dibuja detrás del mapa. */
@Composable
fun ProceduralBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        drawRect(HaruBackground)
        val bubbles = listOf(
            Offset(size.width * 0.12f, size.height * 0.08f) to size.minDimension * 0.12f,
            Offset(size.width * 0.88f, size.height * 0.22f) to size.minDimension * 0.08f,
            Offset(size.width * 0.20f, size.height * 0.55f) to size.minDimension * 0.06f,
            Offset(size.width * 0.78f, size.height * 0.78f) to size.minDimension * 0.14f,
        )
        bubbles.forEach { (center, radius) ->
            drawCircle(Color(0xFFEAF7D6), radius, center)
        }
    }
}

/**
 * Dibuja el reto visual del nivel. Todo sale de un VisualSpec del dominio.
 */
@Composable
fun ProceduralVisual(
    visual: VisualSpec,
    modifier: Modifier = Modifier,
    onObjectTapped: (Int) -> Unit = {},
    onStageElementTapped: (Int) -> Unit = {},
) {
    var pulsedIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(pulsedIndex) {
        if (pulsedIndex != null) {
            delay(350)
            pulsedIndex = null
        }
    }
    val emptyBasket = visual.kind == VisualKind.COUNT_OBJECTS && visual.count == 0

    Box(
        modifier.pointerInput(visual) {
            detectTapGestures { offset ->
                when {
                    emptyBasket -> {
                        pulsedIndex = -1
                        onObjectTapped(0)
                    }
                    visual.kind == VisualKind.COUNT_OBJECTS && visual.count > 0 -> {
                        val grid = countingGrid(
                            visual.count,
                            size.width.toFloat(),
                            size.height.toFloat(),
                        )
                        val column = ((offset.x - (grid.startX - grid.cell / 2f)) / grid.cell)
                            .toInt().coerceIn(0, grid.columns - 1)
                        val row = ((offset.y - (grid.startY - grid.cell / 2f)) / grid.cell)
                            .toInt().coerceIn(0, grid.rows - 1)
                        val index = row * grid.columns + column + 1
                        if (index <= visual.count) {
                            pulsedIndex = index
                            onObjectTapped(index)
                        }
                    }
                    visual.kind == VisualKind.TENS_ONES -> {
                        val total = visual.valueA + visual.valueB
                        if (total > 0) {
                            val barWidth = size.width / (total + 1)
                            val column = (offset.x / barWidth).toInt()
                            if (column in 0..visual.valueA) {
                                pulsedIndex = -2
                                onStageElementTapped(10)
                            } else if (column > visual.valueA && column <= total) {
                                pulsedIndex = -3
                                onStageElementTapped(1)
                            }
                        }
                    }
                    visual.kind == VisualKind.BALANCE -> {
                        val side = if (offset.x < size.width / 2f) 1 else 2
                        pulsedIndex = if (side == 1) -2 else -3
                        onStageElementTapped(side)
                    }
                    visual.kind == VisualKind.NUMBER_LINE -> {
                        val value = ((offset.x / size.width - 0.06f) / 0.88f * 20f - 10f)
                            .toInt().coerceIn(-10, 10)
                        pulsedIndex = value + 20
                        onStageElementTapped(value)
                    }
                    visual.kind == VisualKind.GROUP_ROWS -> {
                        val rows = visual.groups.coerceIn(1, 12)
                        val perRow = visual.perGroup.coerceIn(1, 12)
                        val cell = min(size.width / (perRow + 1), size.height / (rows + 1)) * 0.8f
                        val startX = (size.width - perRow * cell) / 2f
                        val startY = (size.height - rows * cell) / 2f
                        val column = ((offset.x - startX) / cell).toInt()
                        val row = ((offset.y - startY) / cell).toInt()
                        if (row in 0 until rows && column in 0 until perRow) {
                            pulsedIndex = row + 1
                            onStageElementTapped(row + 1)
                        }
                    }
                    visual.kind == VisualKind.PIE -> {
                        val radius = min(size.width, size.height) * 0.38f
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val distance = kotlin.math.hypot(offset.x - center.x, offset.y - center.y)
                        if (distance <= radius) {
                            val sliceAngle = 2f * Math.PI.toFloat() / visual.parts.coerceIn(1, 12)
                            val angle = kotlin.math.atan2(
                                offset.y - center.y,
                                offset.x - center.x,
                            ) + Math.PI.toFloat() / 2f
                            val normalized = ((angle % (2f * Math.PI.toFloat())) + 2f * Math.PI.toFloat()) %
                                (2f * Math.PI.toFloat())
                            val index = (normalized / sliceAngle).toInt() + 1
                            pulsedIndex = index
                            onStageElementTapped(index)
                        }
                    }
                }
            }
        }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            when (visual.kind) {
                VisualKind.COUNT_OBJECTS -> {
                    if (emptyBasket) {
                        drawEmptyBasket(pulsedIndex == -1)
                    } else {
                        drawCountingObjects(visual.count, pulsedIndex)
                    }
                }
                VisualKind.TENS_ONES -> drawTensOnes(visual.valueA, visual.valueB)
                VisualKind.BLOCKS -> drawBlockGroups(visual.groups, visual.perGroup, visual.valueA, visual.valueB)
                VisualKind.BALANCE -> drawBalance(visual.valueA, visual.valueB)
                VisualKind.NUMBER_LINE -> drawNumberLine(visual.valueA, visual.valueB, visual.count)
                VisualKind.GROUP_ROWS -> drawGroupRows(visual.groups, visual.perGroup)
                VisualKind.PIE -> drawPie(visual.parts, visual.selectedParts)
            }
        }
        if (emptyBasket) {
            Text(
                "0 manzanas (ninguna)",
                style = MaterialTheme.typography.body2,
                color = Color(0xFF8A7355),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
            )
        }
    }
}

private data class CountingGrid(
    val columns: Int,
    val rows: Int,
    val cell: Float,
    val startX: Float,
    val startY: Float,
)

/** Fila de 5 arriba y los restantes abajo: agrupación Montessori 5 + N. */
private fun countingGrid(count: Int, width: Float, height: Float): CountingGrid {
    val columns = min(5, count.coerceAtLeast(1))
    val rows = (count + columns - 1) / columns
    val cell = min(width / columns, height / rows.coerceAtLeast(1)) * 0.8f
    return CountingGrid(
        columns = columns,
        rows = rows,
        cell = cell,
        startX = (width - columns * cell) / 2f + cell / 2f,
        startY = (height - rows * cell) / 2f + cell / 2f,
    )
}

private fun DrawScope.drawEmptyBasket(pulse: Boolean) {
    val width = size.width * 0.46f
    val height = size.height * 0.48f
    val left = (size.width - width) / 2f
    val top = (size.height - height) / 2f + size.height * 0.04f
    val center = Offset(size.width / 2f, top + height * 0.58f)
    if (pulse) {
        drawCircle(Color(0xFFFFF2A6).copy(alpha = 0.85f), width * 0.78f, center)
    }
    drawArc(
        color = Color(0xFFB9793F),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(left + width * 0.18f, top - height * 0.16f),
        size = Size(width * 0.64f, height * 0.48f),
        style = Stroke(8f),
    )
    drawRoundRect(
        color = Color(0xFFD89250),
        topLeft = Offset(left, top + height * 0.28f),
        size = Size(width, height * 0.62f),
        cornerRadius = CornerRadius(12f, 12f),
    )
    drawRoundRect(
        color = Color(0xFFB9793F),
        topLeft = Offset(left, top + height * 0.24f),
        size = Size(width, height * 0.12f),
        cornerRadius = CornerRadius(10f, 10f),
    )
    for (step in 1..3) {
        drawLine(
            Color(0xFFF6D2A8).copy(alpha = 0.8f),
            Offset(left + width * step / 4f, top + height * 0.38f),
            Offset(left + width * step / 4f, top + height * 0.86f),
            3f,
        )
    }
    drawLine(
        Color(0xFFF6D2A8).copy(alpha = 0.8f),
        Offset(left + width * 0.06f, top + height * 0.62f),
        Offset(left + width * 0.94f, top + height * 0.62f),
        3f,
    )
}

private fun DrawScope.drawCountingObjects(count: Int, pulsedIndex: Int? = null) {
    val grid = countingGrid(count, size.width, size.height)
    if (grid.rows > 1) {
        val separatorY = grid.startY + grid.cell * 0.5f
        drawLine(
            Color(0xFFF0C9A8).copy(alpha = 0.75f),
            Offset(grid.startX - grid.cell * 0.55f, separatorY),
            Offset(grid.startX + (grid.columns - 1) * grid.cell + grid.cell * 0.55f, separatorY),
            3f,
        )
    }
    for (index in 0 until count) {
        val center = Offset(
            grid.startX + (index % grid.columns) * grid.cell,
            grid.startY + (index / grid.columns) * grid.cell,
        )
        val pulse = index + 1 == pulsedIndex
        val radius = grid.cell * if (pulse) 0.46f else 0.38f
        if (pulse) {
            drawCircle(Color(0xFFFFF2A6).copy(alpha = 0.85f), radius * 1.5f, center)
        }
        drawApple(center, radius)
        if (index % 3 == 0) {
            drawStar(
                center.copy(x = center.x + grid.cell * 0.34f, y = center.y - grid.cell * 0.34f),
                grid.cell * 0.12f,
                HaruYellow,
            )
        }
    }
}

private fun DrawScope.drawTensOnes(tens: Int, ones: Int) {
    val total = tens + ones
    if (total == 0) return
    val barWidth = size.width / (total + 1)
    val barHeight = min(size.height * 0.5f, barWidth * 2.4f)
    val top = size.height * 0.18f
    repeat(tens) { index ->
        drawRoundRect(
            color = HaruBlue,
            topLeft = Offset(barWidth * (index + 0.5f), top),
            size = Size(barWidth * 0.72f, barHeight),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth * 0.16f),
        )
    }
    repeat(ones) { index ->
        val column = tens + index
        drawBlock(
            Offset(barWidth * (column + 0.6f), top + barHeight * 0.55f),
            barWidth * 0.66f,
            HaruOrange,
        )
    }
}

private fun DrawScope.drawBlockGroups(groups: Int, perGroup: Int, valueA: Int, valueB: Int) {
    val groupCount = groups.coerceAtLeast(1)
    val items = if (groups > 0 && perGroup > 0) groupCount * perGroup else valueA + valueB
    val columns = min(8, items.coerceAtLeast(1))
    val cell = min(size.width / columns, size.height / 5f) * 0.75f
    val startX = (size.width - columns * cell) / 2f
    for (index in 0 until items.coerceAtMost(80)) {
        drawBlock(
            Offset(startX + (index % columns) * cell, size.height * 0.20f + (index / columns) * cell),
            cell * 0.82f,
            if (index < valueA) HaruBlue else HaruOrange,
        )
    }
}

private fun DrawScope.drawBalance(a: Int, b: Int) {
    val centerY = size.height * 0.55f
    drawLine(HaruInk, Offset(size.width * 0.1f, centerY), Offset(size.width * 0.9f, centerY), 10f)
    drawCircle(HaruInk, 18f, Offset(size.width / 2f, centerY))
    drawBlock(Offset(size.width * 0.16f, centerY + 12f), 28f, HaruBlue)
    drawBlock(Offset(size.width * 0.76f, centerY + 12f), 28f, HaruOrange)
    repeat(min(a, 12)) { index ->
        drawCircle(HaruBlue, 10f, Offset(size.width * 0.14f + index * 20f, centerY - 26f))
    }
    repeat(min(b, 12)) { index ->
        drawCircle(HaruOrange, 10f, Offset(size.width * 0.74f - index * 20f, centerY - 26f))
    }
}

@Suppress("UNUSED_PARAMETER")
private fun DrawScope.drawNumberLine(from: Int, steps: Int, result: Int) {
    val y = size.height * 0.55f
    drawLine(HaruInk, Offset(size.width * 0.06f, y), Offset(size.width * 0.94f, y), 8f)
    for (value in -10..10) {
        val x = size.width * (0.06f + 0.88f * (value + 10) / 20f)
        drawLine(HaruInk, Offset(x, y - 10f), Offset(x, y + 10f), 4f)
    }
    val zeroX = size.width * 0.5f
    drawLine(HaruCoral, Offset(zeroX, y - 20f), Offset(zeroX, y + 20f), 10f)
    val chipX = size.width * (0.06f + 0.88f * (result.coerceIn(-10, 10) + 10) / 20f)
    drawCircle(HaruYellow, 26f, Offset(chipX, y))
    drawCircle(HaruOrange, 12f, Offset(chipX, y))
}

private fun DrawScope.drawGroupRows(rows: Int, perRow: Int) {
    val safeRows = rows.coerceIn(1, 12)
    val safePerRow = perRow.coerceIn(1, 12)
    val cell = min(size.width / (safePerRow + 1), size.height / (safeRows + 1)) * 0.8f
    val startX = (size.width - safePerRow * cell) / 2f
    val startY = (size.height - safeRows * cell) / 2f
    for (row in 0 until safeRows) {
        for (column in 0 until safePerRow) {
            drawBlock(
                Offset(startX + column * cell, startY + row * cell),
                cell * 0.86f,
                if (row % 2 == 0) HaruBlue else HaruGreen,
            )
        }
    }
}

private fun DrawScope.drawPie(parts: Int, selected: Int) {
    val safeParts = parts.coerceIn(1, 12)
    val radius = min(size.width, size.height) * 0.38f
    val center = Offset(size.width / 2f, size.height / 2f)
    val sliceAngle = 2f * Math.PI.toFloat() / safeParts
    for (index in 0 until safeParts) {
        val start = -Math.PI.toFloat() / 2f + index * sliceAngle
        val path = Path().apply {
            moveTo(center.x, center.y)
            arcTo(
                androidx.compose.ui.geometry.Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius),
                start * 180f / Math.PI.toFloat(),
                sliceAngle * 180f / Math.PI.toFloat(),
                false,
            )
            close()
        }
        drawPath(path, if (index < selected) HaruYellow else Color(0xFFF0F0F0))
    }
    drawCircle(Color.White, radius * 0.18f, center)
}
