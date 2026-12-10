package com.haru.math.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruGreen

/**
 * Compatibilidad con el nombre usado por las pantallas anteriores.
 * La implementacion 3D canonica vive en Duolingo3DButton.kt.
 */
@Composable
fun HaruButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = HaruGreen,
    enabled: Boolean = true,
    fontSize: Int = 18,
    height: Dp = 64.dp,
    qaLabel: String? = null,
) {
    Duolingo3DButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        color = color,
        enabled = enabled,
        fontSize = fontSize,
        height = height,
        qaLabel = qaLabel,
    )
}

@Composable
fun HaruSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = HaruBlue,
) {
    DuolingoSecondaryButton(text, onClick, modifier, color)
}