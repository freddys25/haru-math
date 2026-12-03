package com.haru.math.ui.avatar

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haru.math.state.AvatarControllerImpl

/**
 * Avatar anclado a la esquina inferior derecha: 150 × 175.dp, sin fondo propio
 * para no tapar ni el enunciado ni la pizarra. Al tocarlo se inicia/detiene la
 * conversación por voz; no hay menú radial.
 */
@Composable
fun HaruAvatarCornerWidget(
    controller: AvatarControllerImpl,
    interactionState: HaruInteractionState,
    micRmsLevel: Float,
    onAvatarTapped: () -> Unit,
    modifier: Modifier = Modifier,
    pcmMouthProvider: (() -> Float?)? = null,
    avatarZoom: Float = 1f,
    avatarTranslationX: Dp = 0.dp,
    avatarTranslationY: Dp = (-4).dp,
) {
    HaruAvatarWidget(
        controller = controller,
        interactionState = interactionState,
        micRmsLevel = micRmsLevel,
        onAvatarTapped = onAvatarTapped,
        modifier = modifier.size(width = 150.dp, height = 175.dp),
        pcmMouthProvider = pcmMouthProvider,
        avatarZoom = avatarZoom,
        avatarTranslationX = avatarTranslationX,
        avatarTranslationY = avatarTranslationY,
    )
}
