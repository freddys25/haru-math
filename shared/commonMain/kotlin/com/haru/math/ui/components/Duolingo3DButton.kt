package com.haru.math.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruGreen
import com.haru.math.ui.graphics.HaruMuted
import com.haru.math.ui.qaTag
import com.haru.math.ui.theme.HaruDimens

/**
 * Boton 3D estilo Duolingo: esquinas muy redondeadas, borde inferior solido de 5.dp
 * y hundimiento elastico al presionar.
 */
@Composable
fun Duolingo3DButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = HaruGreen,
    shadowColor: Color = color.darken(),
    enabled: Boolean = true,
    fontSize: Int = 18,
    height: Dp = 64.dp,
    cornerRadius: Dp = 24.dp,
    shadow: Dp = 5.dp,
    qaLabel: String? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val sink by animateDpAsState(
        targetValue = if (pressed && enabled) shadow else 0.dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 520f),
        label = "duolingoButtonSink",
    )
    val shape = RoundedCornerShape(cornerRadius)
    val activeColor = if (enabled) color else HaruMuted
    val activeShadow = if (enabled) shadowColor else HaruMuted.copy(alpha = 0.7f)
    val resolvedHeight = if (height < HaruDimens.TouchTarget) HaruDimens.TouchTarget else height

    Box(modifier.height(resolvedHeight)) {
        Box(
            Modifier
                .matchParentSize()
                .offset(y = shadow)
                .clip(shape)
                .background(activeShadow),
        )
        Box(
            Modifier
                .matchParentSize()
                .offset(y = sink)
                .clip(shape)
                .background(activeColor)
                .semantics {
                    role = Role.Button
                    contentDescription = text
                }
                .then(if (qaLabel != null) Modifier.qaTag(qaLabel) else Modifier)
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null,
                    onClickLabel = text,
                    role = Role.Button,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text,
                color = Color.White,
                fontSize = fontSize.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
}

/** Sombra por defecto: el mismo tono oscurecido un 22 %. */
private fun Color.darken(): Color = copy(
    red = red * 0.78f,
    green = green * 0.78f,
    blue = blue * 0.78f,
    alpha = alpha,
)

@Composable
fun DuolingoSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = HaruBlue,
) {
    Duolingo3DButton(text, onClick, modifier.fillMaxWidth(), color = color, fontSize = 16)
}
