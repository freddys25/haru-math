package com.haru.avatar

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.random.Random

/**
 * Capas del avatar. Todas deben tener el mismo tamaño/canvas (1376x768 en los assets incluidos).
 * Coloca los PNG en res/drawable-nodpi/ y pásalos como painters.
 */
data class HaruAvatarPainters(
    val cuerpoBase: Painter,
    val cabelloTrasero: Painter,
    val cabezaRostro: Painter,
    val cabelloFrontal: Painter,
    val brazoVarita: Painter,
    val bocaAbierta: Painter,
    val ojosCerrados: Painter,
)

/**
 * Avatar 2.5D controlable por IA.
 *
 * La IA/app controla el estado vía [controller]:
 * - mouthOpen: 0..1 (lip-sync)
 * - blink: 0..1 (0 abierto, 1 cerrado). Si autoBlink=true, se anima solo.
 * - headYaw/headPitch/headRoll: grados
 * - breath: 0..1 (si autoBreath=true, se anima solo)
 * - armRaise: 0..1
 */
@Composable
fun HaruAvatar(
    painters: HaruAvatarPainters,
    controller: HaruAvatarController,
    modifier: Modifier = Modifier,
    autoBlink: Boolean = true,
    autoBreath: Boolean = true,
) {
    // Respiración idle
    val breathTransition = rememberInfiniteTransition(label = "breath")
    val breathAnim by breathTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathAnim",
    )

    // Parpadeo automático simple
    LaunchedEffect(autoBlink) {
        if (!autoBlink) return@LaunchedEffect
        while (true) {
            delay(Random.nextLong(2200, 5200))
            controller.setBlink(1f)
            delay(90)
            controller.setBlink(0f)
            if (Random.nextFloat() < 0.18f) {
                delay(120)
                controller.setBlink(1f)
                delay(80)
                controller.setBlink(0f)
            }
        }
    }

    val breath = if (autoBreath) breathAnim else controller.breath
    val breathScale = 1f + (breath * 0.008f)
    val breathDy = -breath * 2f

    val headYaw = controller.headYaw
    val headPitch = controller.headPitch
    val headRoll = controller.headRoll
    val headDx = headYaw * 0.6f
    val headDy = headPitch * 0.6f

    Box(
        modifier = modifier.aspectRatio(1376f / 768f)
    ) {
        // Cabello trasero
        Image(
            painter = painters.cabelloTrasero,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                // Pivote anatómico del cuello compartido: todas las faczas giran alrededor
                // del mismo punto (0.515f, 0.265f) para evitar desfasaje al inclinar la cabeza.
                transformOrigin = TransformOrigin(0.515f, 0.265f)
                translationX = headDx * 0.7f
                translationY = headDy * 0.7f + breathDy
                rotationZ = headRoll * 0.35f
                scaleX = breathScale
                scaleY = breathScale
            }
        )

        // Cuerpo
        Image(
            painter = painters.cuerpoBase,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                // Centro real del bbox de cuerpo_base.png (702, 496.5) / 1376x768.
                transformOrigin = TransformOrigin(0.510f, 0.647f)
                translationY = breathDy
                scaleX = breathScale
                scaleY = breathScale
            }
        )

        // Brazo/varita: cuerpo_base ya dibuja ambos brazos, así que en reposo
        // esta capa se oculta para no superponer el izquierdo.
        Image(
            painter = painters.brazoVarita,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                val raise = controller.armRaise.coerceIn(0f, 1f)
                alpha = if (raise <= 0.05f) 0f else ((raise - 0.05f) / 0.95f).coerceIn(0f, 1f)
                // Centro real del bbox de brazo_varita.png (566, 279.5) / 1376x768.
                transformOrigin = TransformOrigin(0.411f, 0.364f)
                rotationZ = -raise * 18f
                translationY = -raise * 6f + breathDy
            }
        )

        // Cabeza/rostro
        Image(
            painter = painters.cabezaRostro,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                // Pivote anatómico del cuello compartido: todas las faczas giran alrededor
                // del mismo punto (0.515f, 0.265f) para evitar desfasaje al inclinar la cabeza.
                transformOrigin = TransformOrigin(0.515f, 0.265f)
                translationX = headDx
                translationY = headDy + breathDy
                rotationZ = headRoll
                rotationY = headYaw * 0.25f
                rotationX = -headPitch * 0.15f
            }
        )

        // Cabello frontal
        Image(
            painter = painters.cabelloFrontal,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                // Pivote anatómico del cuello compartido: todas las faczas giran alrededor
                // del mismo punto (0.515f, 0.265f) para evitar desfasaje al inclinar la cabeza.
                transformOrigin = TransformOrigin(0.515f, 0.265f)
                translationX = headDx * 1.05f
                translationY = headDy * 1.05f + breathDy
                rotationZ = headRoll * 1.05f
            }
        )

        // Boca abierta (overlay controlado por mouthOpen)
        Image(
            painter = painters.bocaAbierta,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                // Pivote anatómico del cuello compartido: todas las faczas giran alrededor
                // del mismo punto (0.515f, 0.265f) para evitar desfasaje al inclinar la cabeza.
                transformOrigin = TransformOrigin(0.515f, 0.265f)
                translationX = headDx
                translationY = headDy + breathDy
                rotationZ = headRoll
                alpha = controller.mouthOpen.coerceIn(0f, 1f)
            }
        )

        // Ojos cerrados (overlay controlado por blink)
        Image(
            painter = painters.ojosCerrados,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                // Pivote anatómico del cuello compartido: todas las faczas giran alrededor
                // del mismo punto (0.515f, 0.265f) para evitar desfasaje al inclinar la cabeza.
                transformOrigin = TransformOrigin(0.515f, 0.265f)
                translationX = headDx
                translationY = headDy + breathDy
                rotationZ = headRoll
                alpha = controller.blink.coerceIn(0f, 1f)
            }
        )
    }
}
