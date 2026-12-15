package com.haru.math.ui.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haru.math.ui.graphics.HaruBackground
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruCoral
import com.haru.math.ui.graphics.HaruGreen
import com.haru.math.ui.graphics.HaruInk
import com.haru.math.ui.graphics.HaruYellow

/**
 * Tokens de dimension usados por el sistema visual gamificado.
 *
 * Viven en un unico lugar para que mapa, leccion y web compartan radios,
 * espaciados y areas tactiles. Ningun composable debe declarar valores
 * magicos de layout que ya existan aqui.
 */
object HaruDimens {
    /** Area tactil minima exigida por accesibilidad. */
    val TouchTarget = 48.dp

    /** Margen horizontal de pantalla en telefono. */
    val ScreenHorizontal = 20.dp

    val SpaceXs = 4.dp
    val SpaceSm = 8.dp
    val SpaceMd = 12.dp
    val SpaceLg = 16.dp
    val SpaceXl = 20.dp
    val Space2Xl = 24.dp
    val Space3Xl = 32.dp

    val CardRadius = 24.dp
    val CardRadiusLarge = 28.dp
    val ButtonRadius = 24.dp
    val ButtonShadow = 5.dp
    val KeyRadius = 16.dp
    val KeyShadow = 4.dp

    val NodeSize = 76.dp
    val NodeShadow = 6.dp
    val NodeSlot = 128.dp
    val UnitBannerHeight = 96.dp
    val KeyHeight = 56.dp
    val AnswerHeight = 76.dp
    val VisualStageHeight = 196.dp
    val TracingHeight = 220.dp

    /** Tamanio del avatar pequeno. */
    val AvatarSmall = 44.dp
    
    /** Tamanio del avatar mediano. */
    val AvatarMedium = 60.dp
    
    /** Tamanio del avatar grande. */
    val AvatarLarge = 72.dp

    /** Ancho maximo del mapa en escritorio. */
    val MapMaxWidth = 560.dp

    /** Ancho maximo del contenido de leccion en escritorio. */
    val LessonMaxWidth = 760.dp
}

/** Escala tipografica infantil del sistema visual. */
object HaruType {
    val Display = 28.sp
    val Title = 22.sp
    val Subtitle = 18.sp
    val Body = 16.sp
    val Label = 14.sp
    val Caption = 12.sp
    val Answer = 40.sp
    val Key = 24.sp
}

/**
 * Esquema Material 3 derivado de la paleta canonica. La app Android puede
 * seguir usando su tema propio; este esquema alimenta la UI compartida y la web.
 */
val HaruLightColorScheme = lightColorScheme(
    primary = HaruGreen,
    onPrimary = Color.White,
    secondary = HaruBlue,
    onSecondary = Color.White,
    tertiary = HaruYellow,
    onTertiary = HaruInk,
    background = HaruBackground,
    onBackground = HaruInk,
    surface = Color.White,
    onSurface = HaruInk,
    error = HaruCoral,
    onError = Color.White,
)
