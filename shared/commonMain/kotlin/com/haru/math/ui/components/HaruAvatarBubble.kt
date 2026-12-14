package com.haru.math.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruFaceMood
import com.haru.math.ui.graphics.HaruGreen
import com.haru.math.ui.graphics.drawHaruFace
import com.haru.math.ui.theme.HaruDimens

/**
 * Burbuja circular con la cara procedural de Haru. Se usa como avatar de
 * acompanamiento en el mapa, la consigna y las pistas, sin depender de Live2D.
 */
@Composable
fun HaruAvatarBubble(
    modifier: Modifier = Modifier,
    size: Dp = HaruDimens.AvatarMedium,
    mood: HaruFaceMood = HaruFaceMood.HAPPY,
    description: String = "Haru, tu amigo matematico",
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(
                        HaruGreen.copy(alpha = 0.22f),
                        HaruBlue.copy(alpha = 0.22f),
                        Color(0xFFFFF6E8),
                    ),
                ),
            )
            .semantics { contentDescription = description },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawHaruFace(
                center = Offset(sizePx() / 2f, sizePx() * 0.54f),
                radius = sizePx() * 0.30f,
                mood = mood,
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.sizePx(): Float =
    size.minDimension
