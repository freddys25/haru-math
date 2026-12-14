package com.haru.math.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruCoral
import com.haru.math.ui.graphics.HaruGreen
import com.haru.math.ui.graphics.HaruInk
import com.haru.math.ui.graphics.HaruOrange
import com.haru.math.ui.graphics.HaruYellow
import com.haru.math.ui.graphics.drawFlame
import com.haru.math.ui.graphics.drawStar
import com.haru.math.ui.theme.HaruDimens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Iconografia procedural propia: cero emojis y cero assets externos. */
enum class HaruGlyph {
    FLAME,
    STAR,
    SETTINGS,
    BACK,
    CLOSE,
    SPEAKER,
    CHECK,
    CROSS,
    DELETE,
    LIGHTBULB,
    LOCK,
    TROPHY,
}

/**
 * Icono vectorial dibujado en Canvas. Si [contentDescription] es nulo se trata
 * como decorativo y no se anuncia a lectores de pantalla.
 */
@Composable
fun HaruIcon(
    glyph: HaruGlyph,
    tint: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val semantics = if (contentDescription == null) {
        Modifier
    } else {
        Modifier.semantics {
            this.contentDescription = contentDescription
        }
    }
    Canvas(modifier.then(semantics)) {
        drawHaruGlyph(glyph, tint, Offset(size.width / 2f, size.height / 2f), size.minDimension / 2f)
    }
}

/** Boton circular con area tactil garantizada de 48dp. */
@Composable
fun HaruIconButton(
    glyph: HaruGlyph,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Transparent,
    tint: Color = HaruBlue,
    iconSize: Dp = 24.dp,
) {
    Box(
        modifier
            .size(HaruDimens.TouchTarget)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick,
            )
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center,
    ) {
        HaruIcon(glyph, tint, Modifier.size(iconSize))
    }
}

/** Punto de entrada unico para dibujar un glifo dentro de un DrawScope. */
fun DrawScope.drawHaruGlyph(
    glyph: HaruGlyph,
    tint: Color,
    center: Offset,
    radius: Float,
) {
    when (glyph) {
        HaruGlyph.FLAME -> drawFlame(center, radius * 0.92f, HaruOrange, HaruYellow)
        HaruGlyph.STAR -> drawStar(center, radius * 0.95f, tint)
        HaruGlyph.SETTINGS -> drawGear(center, radius, tint)
        HaruGlyph.BACK -> drawChevron(center, radius, tint, pointRight = false)
        HaruGlyph.CLOSE -> drawClose(center, radius, tint)
        HaruGlyph.SPEAKER -> drawSpeaker(center, radius, tint)
        HaruGlyph.CHECK -> drawCheck(center, radius, tint)
        HaruGlyph.CROSS -> drawClose(center, radius, tint)
        HaruGlyph.DELETE -> drawDelete(center, radius, tint)
        HaruGlyph.LIGHTBULB -> drawLightbulb(center, radius, tint)
        HaruGlyph.LOCK -> drawLock(center, radius, tint)
        HaruGlyph.TROPHY -> drawTrophy(center, radius, tint)
    }
}

private fun DrawScope.drawGear(center: Offset, radius: Float, color: Color) {
    repeat(8) { index ->
        val angle = index * (PI / 4.0).toFloat()
        drawLine(
            color = color,
            start = Offset(
                center.x + cos(angle) * radius * 0.62f,
                center.y + sin(angle) * radius * 0.62f,
            ),
            end = Offset(
                center.x + cos(angle) * radius,
                center.y + sin(angle) * radius,
            ),
            strokeWidth = radius * 0.30f,
            cap = StrokeCap.Round,
        )
    }
    drawCircle(color, radius * 0.62f, center)
    drawCircle(Color.White, radius * 0.26f, center)
}

private fun DrawScope.drawChevron(center: Offset, radius: Float, color: Color, pointRight: Boolean) {
    val direction = if (pointRight) 1f else -1f
    val path = Path().apply {
        moveTo(center.x + direction * radius * 0.30f, center.y - radius * 0.62f)
        lineTo(center.x - direction * radius * 0.38f, center.y)
        lineTo(center.x + direction * radius * 0.30f, center.y + radius * 0.62f)
    }
    drawPath(path, color, style = Stroke(width = radius * 0.26f, cap = StrokeCap.Round))
}

private fun DrawScope.drawClose(center: Offset, radius: Float, color: Color) {
    val width = radius * 0.24f
    drawLine(
        color,
        Offset(center.x - radius * 0.58f, center.y - radius * 0.58f),
        Offset(center.x + radius * 0.58f, center.y + radius * 0.58f),
        width,
        StrokeCap.Round,
    )
    drawLine(
        color,
        Offset(center.x + radius * 0.58f, center.y - radius * 0.58f),
        Offset(center.x - radius * 0.58f, center.y + radius * 0.58f),
        width,
        StrokeCap.Round,
    )
}

private fun DrawScope.drawSpeaker(center: Offset, radius: Float, color: Color) {
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - radius * 0.82f, center.y - radius * 0.26f),
        size = Size(radius * 0.34f, radius * 0.52f),
        cornerRadius = CornerRadius(radius * 0.10f),
    )
    val cone = Path().apply {
        moveTo(center.x - radius * 0.50f, center.y - radius * 0.24f)
        lineTo(center.x - radius * 0.10f, center.y - radius * 0.62f)
        lineTo(center.x - radius * 0.10f, center.y + radius * 0.62f)
        lineTo(center.x - radius * 0.50f, center.y + radius * 0.24f)
        close()
    }
    drawPath(cone, color)
    drawArc(
        color = color,
        startAngle = -52f,
        sweepAngle = 104f,
        useCenter = false,
        topLeft = Offset(center.x - radius * 0.10f, center.y - radius * 0.62f),
        size = Size(radius * 1.10f, radius * 1.24f),
        style = Stroke(width = radius * 0.18f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawCheck(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x - radius * 0.62f, center.y + radius * 0.02f)
        lineTo(center.x - radius * 0.18f, center.y + radius * 0.46f)
        lineTo(center.x + radius * 0.62f, center.y - radius * 0.48f)
    }
    drawPath(path, color, style = Stroke(width = radius * 0.26f, cap = StrokeCap.Round))
}

private fun DrawScope.drawDelete(center: Offset, radius: Float, color: Color) {
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - radius * 0.86f, center.y - radius * 0.48f),
        size = Size(radius * 1.60f, radius * 0.96f),
        cornerRadius = CornerRadius(radius * 0.20f),
        style = Stroke(width = radius * 0.14f),
    )
    drawLine(
        color,
        Offset(center.x - radius * 0.30f, center.y - radius * 0.20f),
        Offset(center.x + radius * 0.28f, center.y + radius * 0.22f),
        radius * 0.14f,
        StrokeCap.Round,
    )
    drawLine(
        color,
        Offset(center.x + radius * 0.28f, center.y - radius * 0.20f),
        Offset(center.x - radius * 0.30f, center.y + radius * 0.22f),
        radius * 0.14f,
        StrokeCap.Round,
    )
}

private fun DrawScope.drawLightbulb(center: Offset, radius: Float, color: Color) {
    drawCircle(color, radius * 0.56f, Offset(center.x, center.y - radius * 0.18f))
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - radius * 0.24f, center.y + radius * 0.36f),
        size = Size(radius * 0.48f, radius * 0.24f),
        cornerRadius = CornerRadius(radius * 0.08f),
    )
    repeat(3) { index ->
        val angle = (-150f + index * 60f) * PI.toFloat() / 180f
        drawLine(
            color = color,
            start = Offset(
                center.x + cos(angle) * radius * 0.74f,
                center.y - radius * 0.18f + sin(angle) * radius * 0.74f,
            ),
            end = Offset(
                center.x + cos(angle) * radius * 0.96f,
                center.y - radius * 0.18f + sin(angle) * radius * 0.96f,
            ),
            strokeWidth = radius * 0.10f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawLock(center: Offset, radius: Float, color: Color) {
    drawArc(
        color = color,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(center.x - radius * 0.42f, center.y - radius * 0.74f),
        size = Size(radius * 0.84f, radius * 0.90f),
        style = Stroke(width = radius * 0.16f, cap = StrokeCap.Round),
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - radius * 0.64f, center.y - radius * 0.10f),
        size = Size(radius * 1.28f, radius * 0.88f),
        cornerRadius = CornerRadius(radius * 0.16f),
    )
    drawCircle(HaruInk.copy(alpha = 0.55f), radius * 0.10f, Offset(center.x, center.y + radius * 0.28f))
}

private fun DrawScope.drawTrophy(center: Offset, radius: Float, color: Color) {
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - radius * 0.46f, center.y - radius * 0.72f),
        size = Size(radius * 0.92f, radius * 0.86f),
        cornerRadius = CornerRadius(radius * 0.30f),
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - radius * 0.14f, center.y + radius * 0.08f),
        size = Size(radius * 0.28f, radius * 0.34f),
        cornerRadius = CornerRadius(radius * 0.06f),
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - radius * 0.52f, center.y + radius * 0.40f),
        size = Size(radius * 1.04f, radius * 0.24f),
        cornerRadius = CornerRadius(radius * 0.10f),
    )
    drawCircle(HaruGreen, radius * 0.12f, Offset(center.x, center.y - radius * 0.32f))
}

/** Color de acento por glifo, para no repetir decisiones en cada pantalla. */
val HaruGlyph.defaultTint: Color
    get() = when (this) {
        HaruGlyph.FLAME -> HaruOrange
        HaruGlyph.STAR -> HaruYellow
        HaruGlyph.CHECK -> HaruGreen
        HaruGlyph.CROSS -> HaruCoral
        HaruGlyph.SETTINGS, HaruGlyph.BACK, HaruGlyph.SPEAKER, HaruGlyph.LIGHTBULB -> HaruBlue
        else -> HaruInk
    }
