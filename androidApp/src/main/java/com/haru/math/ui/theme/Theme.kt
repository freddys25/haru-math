package com.haru.math.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.MaterialTheme
import androidx.compose.material.lightColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haru.math.ui.graphics.HaruBackground
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruCard
import com.haru.math.ui.graphics.HaruCoral
import com.haru.math.ui.graphics.HaruDeepBlue
import com.haru.math.ui.graphics.HaruGreen
import com.haru.math.ui.graphics.HaruOrange
import com.haru.math.ui.graphics.HaruPurple
import com.haru.math.ui.graphics.HaruYellow

private val HaruShapes = androidx.compose.material.Shapes(
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(32.dp),
)

private val HaruTypography = androidx.compose.material.Typography(
    h4 = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 30.sp),
    h5 = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 24.sp),
    h6 = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp),
    body1 = TextStyle(fontWeight = FontWeight.Medium, fontSize = 17.sp),
    button = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 18.sp),
)

@Composable
fun HaruTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colors = lightColors(
            primary = HaruGreen,
            primaryVariant = HaruGreen,
            secondary = HaruBlue,
            background = HaruCard,
            surface = HaruBackground,
            error = HaruCoral,
            onPrimary = Color.White,
            onSecondary = Color.White,
        ),
        shapes = HaruShapes,
        typography = HaruTypography,
        content = content,
    )
}

/** Colores exactos de las cinco unidades del prompt maestro. */
val UnitBanners = listOf(
    HaruGreen,      // 1. Números
    HaruBlue,       // 2. Suma
    HaruOrange,     // 3. Resta y negativos
    HaruPurple,     // 4. Multiplicación
    HaruDeepBlue,   // 5. División y fracciones
)
