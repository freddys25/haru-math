package com.haru.math.ui.graphics

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/** Expresiones disponibles para el avatar procedural de Haru. */
enum class HaruFaceMood {
    HAPPY,
    CURIOUS,
    CHEER,
    THINKING,
}

private val HaruFaceSkin = Color(0xFFFFF6E8)
private val HaruFaceInk = Color(0xFF3C3C3C)
private val HaruFaceCheek = Color(0xFFFF9F9F)

/**
 * Dibuja la cara de Haru de forma procedural.
 *
 * Se usa como respaldo visual en mapa, pistas y web. No depende de assets ni
 * de Live2D, y respeta la paleta canonica. [radius] es la mitad del ancho de la
 * cara, de modo que todo el dibujo escala con el contenedor.
 */
fun DrawScope.drawHaruFace(
    center: Offset,
    radius: Float,
    mood: HaruFaceMood = HaruFaceMood.HAPPY,
) {
    val skin = HaruFaceSkin
    val outline = HaruFaceInk.copy(alpha = 0.85f)

    // Orejas de gato con interior coral.
    val earRadius = radius * 0.46f
    val leftEar = Offset(center.x - radius * 0.62f, center.y - radius * 0.78f)
    val rightEar = Offset(center.x + radius * 0.62f, center.y - radius * 0.78f)
    drawCircle(skin, earRadius, leftEar)
    drawCircle(skin, earRadius, rightEar)
    drawCircle(HaruCoral.copy(alpha = 0.55f), earRadius * 0.55f, leftEar)
    drawCircle(HaruCoral.copy(alpha = 0.55f), earRadius * 0.55f, rightEar)

    // Cara redonda.
    drawCircle(skin, radius, center)
    drawCircle(outline, radius, center, style = Stroke(width = radius * 0.05f))

    // Flequillo.
    val fringe = Path().apply {
        moveTo(center.x - radius * 0.55f, center.y - radius * 0.42f)
        quadraticBezierTo(
            center.x - radius * 0.10f,
            center.y - radius * 0.85f,
            center.x + radius * 0.05f,
            center.y - radius * 0.42f,
        )
        quadraticBezierTo(
            center.x + radius * 0.35f,
            center.y - radius * 0.72f,
            center.x + radius * 0.58f,
            center.y - radius * 0.36f,
        )
    }
    drawPath(fringe, outline, style = Stroke(width = radius * 0.06f, cap = StrokeCap.Round))

    // Ojos.
    val eyeOffsetX = radius * 0.34f
    val eyeY = center.y - radius * 0.08f
    when (mood) {
        HaruFaceMood.CHEER -> {
            drawArc(
                color = outline,
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(center.x - eyeOffsetX - radius * 0.13f, eyeY - radius * 0.10f),
                size = Size(radius * 0.26f, radius * 0.26f),
                style = Stroke(width = radius * 0.07f, cap = StrokeCap.Round),
            )
            drawArc(
                color = outline,
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(center.x + eyeOffsetX - radius * 0.13f, eyeY - radius * 0.10f),
                size = Size(radius * 0.26f, radius * 0.26f),
                style = Stroke(width = radius * 0.07f, cap = StrokeCap.Round),
            )
        }
        HaruFaceMood.THINKING -> {
            drawCircle(outline, radius * 0.10f, Offset(center.x - eyeOffsetX, eyeY - radius * 0.05f))
            drawLine(
                color = outline,
                start = Offset(center.x + eyeOffsetX - radius * 0.12f, eyeY),
                end = Offset(center.x + eyeOffsetX + radius * 0.12f, eyeY),
                strokeWidth = radius * 0.07f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = outline,
                start = Offset(center.x - eyeOffsetX - radius * 0.16f, eyeY - radius * 0.30f),
                end = Offset(center.x - eyeOffsetX + radius * 0.14f, eyeY - radius * 0.36f),
                strokeWidth = radius * 0.05f,
                cap = StrokeCap.Round,
            )
        }
        else -> {
            drawCircle(outline, radius * 0.11f, Offset(center.x - eyeOffsetX, eyeY))
            drawCircle(outline, radius * 0.11f, Offset(center.x + eyeOffsetX, eyeY))
            drawCircle(Color.White, radius * 0.04f, Offset(center.x - eyeOffsetX + radius * 0.04f, eyeY - radius * 0.04f))
            drawCircle(Color.White, radius * 0.04f, Offset(center.x + eyeOffsetX + radius * 0.04f, eyeY - radius * 0.04f))
        }
    }

    // Mejillas.
    drawCircle(HaruFaceCheek.copy(alpha = 0.38f), radius * 0.14f, Offset(center.x - radius * 0.55f, center.y + radius * 0.30f))
    drawCircle(HaruFaceCheek.copy(alpha = 0.38f), radius * 0.14f, Offset(center.x + radius * 0.55f, center.y + radius * 0.30f))

    // Boca.
    when (mood) {
        HaruFaceMood.CHEER -> drawOval(
            color = outline,
            topLeft = Offset(center.x - radius * 0.16f, center.y + radius * 0.22f),
            size = Size(radius * 0.32f, radius * 0.26f),
        )
        HaruFaceMood.THINKING -> drawCircle(
            color = outline,
            radius = radius * 0.08f,
            center = Offset(center.x, center.y + radius * 0.34f),
            style = Stroke(width = radius * 0.05f),
        )
        else -> drawArc(
            color = outline,
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.22f, center.y + radius * 0.16f),
            size = Size(radius * 0.44f, radius * 0.30f),
            style = Stroke(width = radius * 0.06f, cap = StrokeCap.Round),
        )
    }

    // Bigotes.
    val whiskerWidth = radius * 0.05f
    drawLine(
        color = outline.copy(alpha = 0.55f),
        start = Offset(center.x - radius * 0.85f, center.y + radius * 0.18f),
        end = Offset(center.x - radius * 0.48f, center.y + radius * 0.24f),
        strokeWidth = whiskerWidth,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = outline.copy(alpha = 0.55f),
        start = Offset(center.x + radius * 0.85f, center.y + radius * 0.18f),
        end = Offset(center.x + radius * 0.48f, center.y + radius * 0.24f),
        strokeWidth = whiskerWidth,
        cap = StrokeCap.Round,
    )

    // Cuello verde de Haru.
    drawRoundRect(
        color = HaruGreen,
        topLeft = Offset(center.x - radius * 0.46f, center.y + radius * 0.82f),
        size = Size(radius * 0.92f, radius * 0.22f),
        cornerRadius = CornerRadius(radius * 0.11f),
    )
}
