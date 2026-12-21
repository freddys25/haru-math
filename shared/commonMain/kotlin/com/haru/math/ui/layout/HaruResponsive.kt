package com.haru.math.ui.layout

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class HaruWindowSize { COMPACT, MEDIUM, EXPANDED }

fun haruWindowSize(maxWidth: Dp): HaruWindowSize = when {
    maxWidth >= 900.dp -> HaruWindowSize.EXPANDED
    maxWidth >= 600.dp -> HaruWindowSize.MEDIUM
    else -> HaruWindowSize.COMPACT
}
