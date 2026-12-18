package com.haru.math.ui.avatar

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.haru.math.data.avatar.AvatarAssetDiscovery
import com.haru.math.data.avatar.AvatarAssetRepository
import com.haru.math.data.avatar.CubismAvatarHost
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruCoral
import com.haru.math.ui.graphics.HaruGreen
import com.haru.math.ui.graphics.HaruInk
import com.haru.math.ui.graphics.HaruYellow
import com.haru.math.graphics.avatar.AvatarFrame
import com.haru.math.graphics.avatar.toAiAvatarTarget
import com.haru.math.state.AvatarControllerImpl

/** Estados del ciclo de voz directa al tocar a Haru. */
enum class HaruInteractionState { IDLE, LISTENING, SPEAKING }

/**
 * Avatar 2.5D en la esquina inferior derecha, flotante y translúcido.
 * Un toque inicia/detiene la conversación por voz; no hay menú radial.
 *
 * La capa principal es [HaruAvatar25D], que corre su propio bucle a 60 fps.
 * El puerto [AvatarControllerImpl] sigue siendo la única entrada de IA/TTS.
 */
@Composable
fun HaruAvatarWidget(
    controller: AvatarControllerImpl,
    interactionState: HaruInteractionState,
    micRmsLevel: Float,
    onAvatarTapped: () -> Unit,
    modifier: Modifier = Modifier,
    /** RMS real del TTS. Si existe, sustituye al envelope sintético del controlador. */
    pcmMouthProvider: (() -> Float?)? = null,
    /** Ajuste fino opcional del encuadre dentro del viewport compacto. */
    avatarZoom: Float = 1f,
    avatarTranslationX: Dp = 0.dp,
    avatarTranslationY: Dp = (-4).dp,
) {
    val emotion by controller.emotion.collectAsState()
    val amplitude by controller.mouthAmplitude.collectAsState()
    val gaze by controller.eyeTarget.collectAsState()

    val aiController = remember { AIAvatarController() }
    val assets = rememberHaruAvatarAssets()
    val useNewRig = assets.parts.isNotEmpty()

    val pcmMouth = pcmMouthProvider?.invoke()
    val aiTarget = emotion.toAiAvatarTarget(
        gazeX = gaze.first,
        gazeY = gaze.second,
        pcmMouth = pcmMouth,
        syntheticAmplitude = amplitude,
    )

    // La fase de voz decide si el avatar puede actuar por su cuenta.
    LaunchedEffect(interactionState) {
        aiController.setVoicePhase(
            when (interactionState) {
                HaruInteractionState.SPEAKING -> AvatarVoicePhase.SPEAKING
                HaruInteractionState.LISTENING -> AvatarVoicePhase.LISTENING
                HaruInteractionState.IDLE -> AvatarVoicePhase.IDLE
            },
        )
    }
    // Solo rearmamos la pose cuando cambia la intención, no en cada frame.
    LaunchedEffect(aiTarget.emotion, aiTarget.gesture) {
        aiController.setEmotion(aiTarget.emotion)
        aiController.markTutorEmotion()
        aiTarget.gesture?.let { aiController.triggerEnergeticGesture(it) }
    }
    // La mirada y la boca sí son continuas; el controlador las suaviza con resortes.
    SideEffect {
        aiController.lookAt(aiTarget.gazeX, aiTarget.gazeY)
        aiController.setSpeakingAmplitude(aiTarget.speakingAmplitude)
    }

    val pulseTransition = rememberInfiniteTransition(label = "haruMicPulse")
    val micPulse by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "haruMicPulseAnim",
    )

    // Fallback heredado: se construye solo con el estado del puerto, sin AvatarEngine.
    val legacyFrame = AvatarFrame(
        breath = 0f,
        blink = 0f,
        sway = 0f,
        eyeX = aiTarget.gazeX,
        eyeY = aiTarget.gazeY,
        mouthOpen = aiTarget.speakingAmplitude,
        headTilt = 0f,
        browLeft = 0f,
        browRight = 0f,
        emotion = emotion,
    )

    val context = LocalContext.current
    val discovery = remember { AvatarAssetDiscovery(context) }
    val repository = remember { AvatarAssetRepository(context) }
    val inventory = remember { discovery.scan() }
    var modelFailed by remember { mutableStateOf(false) }
    val useCubism = inventory.modelPath != null && !modelFailed

    Box(modifier, contentAlignment = Alignment.BottomEnd) {
        // Contenedor único con relación de aspecto exacta 1376/768,
        // garantizando que las capas compartan el lienzo maestro real sin recorte.
        val avatarBoxModifier = Modifier
            .aspectRatio(896f / 1200f)
            .clipToBounds()
        
        Box(
            modifier = avatarBoxModifier,
            contentAlignment = Alignment.Center,
        ) {
            when {
                useCubism -> AndroidView(
                    factory = { ctx ->
                        CubismAvatarHost(ctx, inventory.modelCandidates) { ok, _ ->
                            if (!ok) modelFailed = true
                        }
                    },
                    update = { it.bind(legacyFrame) },
                    modifier = Modifier.matchParentSize(),
                )
                useNewRig -> HaruAvatar25D(
                    controller = aiController,
                    assets = assets,
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            scaleX = avatarZoom
                            scaleY = avatarZoom
                            translationX = avatarTranslationX.toPx()
                            translationY = avatarTranslationY.toPx()
                        },
                    onAvatarTapped = onAvatarTapped,
                )
                inventory.hasRig -> PaperdollAvatar(
                    frame = legacyFrame,
                    inventory = inventory,
                    repository = repository,
                    modifier = Modifier.matchParentSize(),
                )
                else -> Canvas(Modifier.matchParentSize()) {
                    drawAvatarFrame(this, legacyFrame)
                }
            }
            when (interactionState) {
                HaruInteractionState.LISTENING -> Canvas(Modifier.matchParentSize()) {
                    val energy = micRmsLevel.coerceIn(0f, 1f)
                    val base = size.minDimension * 0.40f
                    val radius = base + micPulse * 10f + energy * 26f
                    drawCircle(
                        HaruGreen.copy(alpha = 0.18f + energy * 0.28f),
                        radius,
                        style = Stroke(5f),
                    )
                    drawCircle(
                        HaruBlue.copy(alpha = 0.30f + energy * 0.30f),
                        radius * 0.86f + micPulse * 6f,
                        style = Stroke(7f),
                    )
                }
                HaruInteractionState.SPEAKING -> Canvas(Modifier.matchParentSize()) {
                    drawCircle(
                        HaruYellow.copy(alpha = 0.26f),
                        size.minDimension * 0.44f + micPulse * 4f,
                        style = Stroke(5f),
                    )
                }
                HaruInteractionState.IDLE -> Unit
            }
            // Cubism y los fallbacks no gestionan toques: capa transparente sin indicación.
            if (useCubism || !useNewRig) {
                Box(
                    Modifier.matchParentSize().clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onAvatarTapped,
                    ),
                )
            }
        }
    }
}

private fun drawAvatarFrame(scope: DrawScope, frame: AvatarFrame) {
    scope.apply {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val unit = size.minDimension
        val sway = frame.sway

        drawRoundRect(
            color = HaruBlue,
            topLeft = Offset(cx - unit * 0.28f + sway * unit * 0.02f, cy + unit * 0.16f),
            size = Size(unit * 0.56f, unit * 0.34f + frame.breath * unit * 0.012f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(unit * 0.16f),
        )

        val headCenter = Offset(cx + sway * unit * 0.045f, cy - unit * 0.04f + frame.breath * unit * 0.008f)
        drawCircle(HaruGreen, unit * 0.30f, headCenter)
        drawCircle(HaruGreen, unit * 0.08f, headCenter.copy(x = headCenter.x - unit * 0.28f))
        drawCircle(HaruGreen, unit * 0.08f, headCenter.copy(x = headCenter.x + unit * 0.28f))

        val eyeOffset = unit * 0.12f
        val eyeY = headCenter.y - unit * 0.03f
        listOf(-1f, 1f).forEach { side ->
            val eyeCenter = Offset(headCenter.x + side * eyeOffset + frame.eyeX * unit * 0.03f, eyeY + frame.eyeY * unit * 0.02f)
            drawCircle(Color.White, unit * 0.072f, eyeCenter)
            drawCircle(HaruInk, unit * 0.034f, eyeCenter.copy(y = eyeCenter.y + unit * 0.004f))
            if (frame.blink > 0.05f) {
                drawLine(
                    HaruGreen,
                    Offset(eyeCenter.x - unit * 0.075f, eyeCenter.y),
                    Offset(eyeCenter.x + unit * 0.075f, eyeCenter.y),
                    unit * 0.075f * frame.blink,
                )
            }
            val brow = if (side < 0) frame.browLeft else frame.browRight
            drawLine(
                HaruInk,
                Offset(eyeCenter.x - unit * 0.06f, eyeY - unit * 0.10f - brow * unit * 0.05f),
                Offset(eyeCenter.x + unit * 0.06f, eyeY - unit * 0.10f + brow * unit * 0.05f),
                unit * 0.018f,
            )
        }

        drawCircle(HaruCoral.copy(alpha = 0.35f), unit * 0.045f, headCenter.copy(x = headCenter.x - unit * 0.20f, y = headCenter.y + unit * 0.09f))
        drawCircle(HaruCoral.copy(alpha = 0.35f), unit * 0.045f, headCenter.copy(x = headCenter.x + unit * 0.20f, y = headCenter.y + unit * 0.09f))

        val mouthCenter = Offset(headCenter.x, headCenter.y + unit * 0.13f)
        if (frame.mouthOpen > 0.06f) {
            drawCircle(
                HaruInk,
                unit * (0.03f + frame.mouthOpen * 0.05f),
                mouthCenter,
            )
        } else {
            val tilt = when (frame.emotion) {
                com.haru.math.domain.tutor.HaruEmotion.EMPATIA_SUAVE -> -1f
                else -> 1f
            }
            drawLine(
                HaruInk,
                Offset(mouthCenter.x - unit * 0.06f, mouthCenter.y),
                Offset(mouthCenter.x + unit * 0.06f, mouthCenter.y - tilt * unit * 0.012f),
                unit * 0.022f,
            )
        }
        drawCircle(HaruYellow.copy(alpha = 0.9f), unit * 0.025f, Offset(cx + sway * unit * 0.02f, cy + unit * 0.26f))
    }
}
