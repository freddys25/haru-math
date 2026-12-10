package com.haru.math.graphics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.haru.math.domain.curriculum.ScaffoldLevel
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruInk
import com.haru.math.ui.graphics.HaruMuted
import com.haru.math.ui.qaTag

/**
 * Pizarra táctil con tres niveles de andamiaje. Si la respuesta esperada es una
 * fracción, separa el trazo superior (numerador) del inferior (denominador) y
 * dibuja la raya de fracción para evitar ambigüedades con el reconocedor.
 */
@Composable
fun TracingCanvas(
    scaffold: ScaffoldLevel,
    expectedSymbol: String,
    clearSignal: Int,
    modifier: Modifier = Modifier,
    onStrokesChanged: (InkSubmission) -> Unit,
    onFingerMove: (InkPoint) -> Unit = {},
    onStrokeEnd: (InkSubmission) -> Unit = {},
) {
    var single by remember { mutableStateOf(emptyList<List<Offset>>()) }
    var numerator by remember { mutableStateOf(emptyList<List<Offset>>()) }
    var denominator by remember { mutableStateOf(emptyList<List<Offset>>()) }
    val isFraction = expectedSymbol.contains('/')

    fun submission(): InkSubmission = InkSubmission(
        single = toInk(single),
        numerator = toInk(numerator),
        denominator = toInk(denominator),
    )

    fun emit() {
        onStrokesChanged(submission())
    }

    LaunchedEffect(clearSignal) {
        single = emptyList()
        numerator = emptyList()
        denominator = emptyList()
        emit()
    }

    Box(modifier) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(isFraction) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val current = mutableListOf(down.position)
                    onFingerMove(InkPoint(down.position.x, down.position.y))

                    val zone = when {
                        !isFraction -> StrokeZone.SINGLE
                        down.position.y < size.height / 2f -> StrokeZone.NUMERATOR
                        else -> StrokeZone.DENOMINATOR
                    }
                    fun appendCurrent(newStroke: Boolean) {
                        val snapshot = current.toList()
                        // Al bajar el dedo se abre un trazo nuevo; cada movimiento
                        // actualiza ese mismo trazo. Añadir uno por movimiento
                        // convertía un gesto en decenas de trazos diminutos.
                        fun update(list: List<List<Offset>>) =
                            (if (newStroke) list else list.dropLast(1)) + listOf(snapshot)
                        when (zone) {
                            StrokeZone.SINGLE -> single = update(single)
                            StrokeZone.NUMERATOR -> numerator = update(numerator)
                            StrokeZone.DENOMINATOR -> denominator = update(denominator)
                        }
                        emit()
                    }
                    appendCurrent(true)

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        current.add(change.position)
                        onFingerMove(InkPoint(change.position.x, change.position.y))
                        appendCurrent(false)
                    }
                    // El niño acaba de levantar el dedo: reconocimiento inmediato.
                    onStrokeEnd(submission())
                }
            },
        ) {
            drawRoundRect(
                color = Color.White,
                topLeft = Offset.Zero,
                size = Size(size.width, size.height),
                cornerRadius = CornerRadius(32f),
            )
            drawRoundRect(
                color = HaruMuted,
                topLeft = Offset.Zero,
                size = Size(size.width, size.height),
                cornerRadius = CornerRadius(32f),
                style = Stroke(4f),
            )

            if (isFraction) {
                drawFractionGuides()
            } else {
                when (scaffold) {
                    ScaffoldLevel.FULL_TRACE -> {
                        val digit = expectedSymbol.firstOrNull { it.isDigit() } ?: '0'
                        // Óvalo vertical estilizado (ancho = 0.55 * alto) y sin flecha:
                        // el niño ve exactamente la forma que el recognizer espera.
                        drawDigitGuide(digit, Color(0xFFB7D9F2), 14f, dashed = true)
                    }

                    ScaffoldLevel.FAINT_HINT -> {
                        val digit = expectedSymbol.firstOrNull { it.isDigit() }
                        if (digit != null) {
                            drawDigitGuide(digit, Color(0xFFDCECF7), 10f, dashed = false)
                        } else {
                            val count = expectedSymbol.filter { it.isDigit() }.length.coerceIn(1, 4)
                            val boxWidth = size.width / (count + 1)
                            repeat(count) { index ->
                                drawRoundRect(
                                    color = Color(0xFFDCECF7),
                                    topLeft = Offset(boxWidth * (index + 0.5f), size.height * 0.34f),
                                    size = Size(boxWidth * 0.72f, size.height * 0.32f),
                                    cornerRadius = CornerRadius(16f),
                                    style = Stroke(5f),
                                )
                            }
                        }
                        drawLine(
                            Color(0xFFE8E8E8),
                            Offset(size.width * 0.12f, size.height * 0.74f),
                            Offset(size.width * 0.88f, size.height * 0.74f),
                            4f,
                        )
                    }

                    ScaffoldLevel.FREE_DRAW -> Unit
                }
            }

            drawStrokes(single)
            drawStrokes(numerator)
            drawStrokes(denominator)
        }

        // Sub-regiones lógicas para el QA físico: son cajas transparentes sin
        // pointerInput, por lo que no roban los toques que sí recibe la pizarra.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.5f)
                .qaTag("canvas_top_numerator"),
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.5f)
                .qaTag("canvas_bottom_denominator"),
        )
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(0.5f)
                .qaTag("canvas_left_slot"),
        )
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .fillMaxWidth(0.5f)
                .qaTag("canvas_right_slot"),
        )
    }
}

private enum class StrokeZone { SINGLE, NUMERATOR, DENOMINATOR }

private fun toInk(strokes: List<List<Offset>>): List<List<InkPoint>> =
    strokes.map { stroke -> stroke.map { InkPoint(it.x, it.y) } }

private fun DrawScope.drawFractionGuides() {
    val boxWidth = size.width * 0.34f
    val boxHeight = size.height * 0.26f
    val left = (size.width - boxWidth) / 2f
    val top = size.height * 0.10f
    val bottom = size.height * 0.64f
    val guideColor = Color(0xFFDCECF7)
    drawRoundRect(
        color = guideColor,
        topLeft = Offset(left, top),
        size = Size(boxWidth, boxHeight),
        cornerRadius = CornerRadius(16f),
        style = Stroke(5f),
    )
    drawRoundRect(
        color = guideColor,
        topLeft = Offset(left, bottom),
        size = Size(boxWidth, boxHeight),
        cornerRadius = CornerRadius(16f),
        style = Stroke(5f),
    )
    drawLine(
        color = HaruBlue,
        start = Offset(size.width * 0.24f, size.height * 0.5f),
        end = Offset(size.width * 0.76f, size.height * 0.5f),
        strokeWidth = 6f,
    )
}

private fun DrawScope.drawStrokes(strokes: List<List<Offset>>) {
    strokes.forEach { stroke ->
        if (stroke.size < 2) return@forEach
        val path = Path().apply {
            moveTo(stroke.first().x, stroke.first().y)
            stroke.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(path, HaruInk.copy(alpha = 0.9f), style = Stroke(12f))
    }
}

/**
 * Guía vectorial de un dígito con proporción de escritura real: el bounding box
 * del trazo mide 0.55 de ancho por 1.0 de alto. Se usa la misma plantilla del
 * recognizer, sin iconos que tapen el punto de inicio.
 */
private fun DrawScope.drawDigitGuide(
    digit: Char,
    color: Color,
    strokeWidth: Float,
    dashed: Boolean,
) {
    val guide = StrokeRecognizer().guideFor(digit)
    if (guide.isEmpty()) return
    val glyphHeight = size.height * 0.68f
    val glyphWidth = glyphHeight * 0.55f
    val left = (size.width - glyphWidth) / 2f
    val top = (size.height - glyphHeight) / 2f
    val path = Path().apply {
        guide.forEachIndexed { index, point ->
            val x = left + point.x * glyphWidth
            val y = top + point.y * glyphHeight
            if (index == 0) moveTo(x, y) else lineTo(x, y)
        }
    }
    drawPath(
        path,
        color,
        style = Stroke(
            width = strokeWidth,
            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f) else null,
        ),
    )
}
