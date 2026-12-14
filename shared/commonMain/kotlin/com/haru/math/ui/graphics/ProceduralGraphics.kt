package com.haru.math.ui.graphics

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.cos
import kotlin.math.sin

fun DrawScope.drawStar(center: Offset, radius: Float, color: Color = HaruYellow) {
    val path = Path()
    for (index in 0 until 10) {
        val angle = -PI.toFloat() / 2f + index * PI.toFloat() / 5f
        val r = if (index % 2 == 0) radius else radius * 0.45f
        val point = Offset(center.x + r * cos(angle), center.y + r * sin(angle))
        if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
    }
    path.close()
    drawPath(path, color)
}

private const val PI = kotlin.math.PI

/** Llama naranja de la barra de racha. */
fun DrawScope.drawFlame(
    center: Offset,
    radius: Float,
    outerColor: Color = HaruOrange,
    innerColor: Color = HaruYellow,
) {
    val outer = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticBezierTo(center.x + radius * 0.85f, center.y - radius * 0.1f, center.x + radius * 0.45f, center.y + radius * 0.75f)
        quadraticBezierTo(center.x, center.y + radius, center.x - radius * 0.45f, center.y + radius * 0.75f)
        quadraticBezierTo(center.x - radius * 0.85f, center.y - radius * 0.1f, center.x, center.y - radius)
        close()
    }
    drawPath(outer, outerColor)
    val inner = Path().apply {
        moveTo(center.x, center.y - radius * 0.35f)
        quadraticBezierTo(center.x + radius * 0.4f, center.y + radius * 0.1f, center.x, center.y + radius * 0.6f)
        quadraticBezierTo(center.x - radius * 0.4f, center.y + radius * 0.1f, center.x, center.y - radius * 0.35f)
        close()
    }
    drawPath(inner, innerColor)
}
