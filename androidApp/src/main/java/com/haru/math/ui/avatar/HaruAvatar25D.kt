package com.haru.math.ui.avatar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.min

/** Pieza recortada con posición en lienzo maestro y pivote normalizado (0..1). */
data class AvatarPart(
    val bitmap: ImageBitmap,
    val posX: Float,
    val posY: Float,
    /** Medidas exactas del recorte original; evita escalado por densidad. */
    val designWidth: Int,
    val designHeight: Int,
    val pivotNormalized: Offset = Offset(0.5f, 0.5f),
)

data class HaruAvatarAssetSet(
    val canvasWidth: Float,
    val canvasHeight: Float,
    val parts: Map<String, AvatarPart>,
)

/**
 * Renderizador 2.5D articulado completo (nivel Live2D-like por capas).
 * Soporta el set de 31 piezas de generar_piezas_haru.py y degrada con gracia si faltan piezas.
 */
@Composable
fun HaruAvatar25D(
    controller: AIAvatarController,
    assets: HaruAvatarAssetSet,
    modifier: Modifier = Modifier,
    onAvatarTapped: () -> Unit = {},
) {
    LaunchedEffect(controller) {
        var lastFrameNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { frameNanos ->
                val dt = (frameNanos - lastFrameNanos) / 1_000_000_000f
                lastFrameNanos = frameNanos
                controller.update(dt)
            }
        }
    }

    val p = assets.parts
    fun part(name: String): AvatarPart? = p[name]

    // Pivotes anatómicos sobre el lienzo maestro 1376x768 (equivalentes a
    // cuello 0.51/0.30, cadera 0.51/0.58 y hombro de gesto 0.44/0.36,
    // escalados desde el canvas anterior 896x1200 para mantener proporciones).
    val neckPivot = Offset(assets.canvasWidth * 0.51f, assets.canvasHeight * 0.30f)
    val hipPivot = Offset(assets.canvasWidth * 0.51f, assets.canvasHeight * 0.58f)
    val gestureShoulderPivot = Offset(assets.canvasWidth * 0.44f, assets.canvasHeight * 0.36f)

    Canvas(modifier = modifier.pointerInput(Unit) { detectTapGestures { onAvatarTapped() } }) {
        // Escalar por alto: el viewport es 150x175 y el lienzo 896x1200, así que
        // escalar por ancho recortaba las botas aunque el contenedor recortase.
        val scaleFactor = min(
            size.width / assets.canvasWidth,
            size.height / assets.canvasHeight,
        )
        val offsetX = (size.width - assets.canvasWidth * scaleFactor) / 2f
        val offsetY = (size.height - assets.canvasHeight * scaleFactor) / 2f

        val intentNeutral = abs(controller.pupilOffset.x) < 0.01f &&
            abs(controller.pupilOffset.y) < 0.01f &&
            controller.mouthOpenY < 0.01f
        val parallaxCap = 2.5.dp.toPx()
        val headShift = if (intentNeutral) 0f else (controller.headAngleX * 1.2f).coerceIn(-parallaxCap, parallaxCap)
        // Limits hair parallax between cabello_trasero and cabello_frontal to ±2.5dp
        // so the hair never detaches from the head contour.
        val backHairShift = (-headShift * 0.5f).coerceIn(-parallaxCap, parallaxCap)

        withTransform({
            translate(left = offsetX, top = offsetY)
            scale(scaleFactor, scaleFactor, pivot = Offset.Zero)
        }) {
            // Partes
            val cabelloTrasero = part("haru_cabello_trasero")
            val mechonIzq = part("haru_mechon_izq")
            val mechonDer = part("haru_mechon_der")
            val flequillo = part("haru_flequillo_frontal")
            val musloIzq = part("haru_muslo_izq")
            val botaIzq = part("haru_bota_izq")
            val musloDer = part("haru_muslo_der")
            val botaDer = part("haru_bota_der")
            val cadera = part("haru_cadera_cintura")
            val torso = part("haru_torso_pecho")
            val faldaFront = part("haru_falda_frontal")
            val faldaIzq = part("haru_falda_izq")
            val faldaDer = part("haru_falda_der")
            val hombreras = part("haru_hombreras_cordones")
            val brazoIzqSup = part("haru_brazo_izq_sup")
            val brazoIzqInf = part("haru_brazo_izq_inf")
            val manoIzq = part("haru_mano_izq")
            val brazoDerSup = part("haru_brazo_der_sup")
            val brazoDerInf = part("haru_brazo_der_inf")
            val manoDer = part("haru_mano_der")
            val cuello = part("haru_cuello")
            val rostro = part("haru_rostro_base")
            val esclerotica = part("haru_esclerotica")
            val irisIzq = part("haru_iris_izq")
            val irisDer = part("haru_iris_der")
            val parpados = part("haru_parpados_pestanas")
            val cejaIzq = part("haru_ceja_izq")
            val cejaDer = part("haru_ceja_der")
            val bocaCerrada = part("haru_boca_cerrada")
            val bocaAbierta = part("haru_boca_abierta")
            val gafas = part("haru_gafas")

            // Capa trasera cabello (detrás de todo)
            cabelloTrasero?.let {
                withTransform({
                    rotate(controller.hairSwayAngle, pivot = neckPivot)
                    translate(left = backHairShift, top = controller.breathOffsetY * 0.2f)
                }) { drawPart(it) }
            }

            // Piernas segmentadas
            if (musloIzq != null && botaIzq != null) {
                withTransform({ rotate(controller.leftThighAngle, pivot = musloIzq.pivotPx()) }) {
                    drawPart(musloIzq)
                    withTransform({ rotate(controller.leftBootAngle, pivot = botaIzq.pivotPx()) }) { drawPart(botaIzq) }
                }
            }
            if (musloDer != null && botaDer != null) {
                withTransform({ rotate(controller.rightThighAngle, pivot = musloDer.pivotPx()) }) {
                    drawPart(musloDer)
                    withTransform({ rotate(controller.rightBootAngle, pivot = botaDer.pivotPx()) }) { drawPart(botaDer) }
                }
            }

            // Nodo pelvis/cintura con respiración
            withTransform({
                translate(top = controller.breathOffsetY)
                rotate(controller.hipAngle, pivot = hipPivot)
            }) {
                // Faldas traseras/laterales con física independiente
                faldaIzq?.let { withTransform({ rotate(controller.skirtLeftSway, pivot = it.pivotPx()) }) { drawPart(it) } }
                faldaDer?.let { withTransform({ rotate(controller.skirtRightSway, pivot = it.pivotPx()) }) { drawPart(it) } }
                faldaFront?.let { withTransform({ rotate(controller.skirtFrontSway, pivot = it.pivotPx()) }) { drawPart(it) } }
                cadera?.let { drawPart(it) }

                // Torso
                withTransform({ rotate(controller.torsoAngle, pivot = hipPivot) }) {
                    torso?.let { drawPart(it) }
                    hombreras?.let { withTransform({ rotate(controller.shoulderPadSway, pivot = it.pivotPx()) }) { drawPart(it) } }

                    // Brazo izq: hombro -> codo -> mano
                    brazoIzqSup?.let { sup ->
                        withTransform({ rotate(controller.leftShoulderAngle, pivot = gestureShoulderPivot) }) {
                            drawPart(sup)
                            brazoIzqInf?.let { inf ->
                                withTransform({ rotate(controller.leftElbowAngle, pivot = inf.pivotPx()) }) {
                                    drawPart(inf)
                                    manoIzq?.let { withTransform({ rotate(controller.leftHandAngle, pivot = it.pivotPx()) }) { drawPart(it) } }
                                }
                            }
                        }
                    }
                    // Brazo der: hombro -> codo -> mano
                    brazoDerSup?.let { sup ->
                        withTransform({ rotate(controller.rightShoulderAngle, pivot = sup.pivotPx()) }) {
                            drawPart(sup)
                            brazoDerInf?.let { inf ->
                                withTransform({ rotate(controller.rightElbowAngle, pivot = inf.pivotPx()) }) {
                                    drawPart(inf)
                                    manoDer?.let { withTransform({ rotate(controller.rightHandAngle, pivot = it.pivotPx()) }) { drawPart(it) } }
                                }
                            }
                        }
                    }

                    cuello?.let { drawPart(it) }

                    // Cabeza
                    withTransform({
                        rotate(controller.headAngleZ, pivot = neckPivot)
                        translate(left = headShift)
                    }) {
                        rostro?.let { drawPart(it) }
                        esclerotica?.let { drawPart(it) }

                        // Iris dentro de ojos (paralaje + blink por escala de párpados)
                        val eyeCenterY = esclerotica?.let { it.posY + it.designHeight / 2f } ?: (irisIzq?.let { it.posY + it.designHeight / 2f } ?: 0f)
                        withTransform({
                            translate(left = controller.pupilOffset.x * 7f + headShift * 0.25f, top = controller.pupilOffset.y * 5f)
                        }) {
                            irisIzq?.let { drawPart(it) }
                            irisDer?.let { drawPart(it) }
                        }
                        parpados?.let {
                            withTransform({ scale(1f, controller.eyeOpenY, pivot = Offset(assets.canvasWidth * 0.5f, eyeCenterY)) }) { drawPart(it) }
                        }

                        // Cejas independientes
                        cejaIzq?.let {
                            withTransform({
                                translate(left = headShift * 0.2f, top = controller.cejaIzqY + controller.browOffsetY)
                                rotate(controller.cejaIzqAngle + controller.browAngle, pivot = it.pivotPx())
                            }) { drawPart(it) }
                        }
                        cejaDer?.let {
                            withTransform({
                                translate(left = headShift * 0.2f, top = controller.cejaDerY + controller.browOffsetY)
                                rotate(controller.cejaDerAngle - controller.browAngle, pivot = it.pivotPx())
                            }) { drawPart(it) }
                        }

                        // Boca
                        withTransform({ translate(left = headShift * 0.3f) }) {
                            if (controller.mouthOpenY < 0.15f) bocaCerrada?.let { drawPart(it) }
                            else bocaAbierta?.let { mo ->
                                val mouthPivot = Offset(mo.posX + mo.designWidth / 2f, mo.posY + mo.designHeight * 0.35f)
                                withTransform({ scale(1f, 0.4f + controller.mouthOpenY * 0.85f, pivot = mouthPivot) }) { drawPart(mo) }
                            }
                        }

                        gafas?.let { withTransform({ translate(left = headShift * 0.55f) }) { drawPart(it) } }

                        // Mechones laterales + flequillo (física independiente)
                        mechonIzq?.let { withTransform({ rotate(controller.hairSideLSway * 0.35f, pivot = it.pivotPx()); translate(left = headShift * 0.45f) }) { drawPart(it) } }
                        mechonDer?.let { withTransform({ rotate(controller.hairSideRSway * 0.35f, pivot = it.pivotPx()); translate(left = headShift * 0.45f) }) { drawPart(it) } }
                        flequillo?.let { withTransform({ rotate(controller.hairSwayAngle * 0.20f, pivot = it.pivotPx()); translate(left = headShift * 0.65f) }) { drawPart(it) } }
                    }
                }
            }
        }
    }
}

private fun AvatarPart.pivotPx(): Offset = Offset(
    posX + designWidth * pivotNormalized.x,
    posY + designHeight * pivotNormalized.y,
)

private fun DrawScope.drawPart(part: AvatarPart) {
    drawImage(
        image = part.bitmap,
        dstOffset = IntOffset(part.posX.toInt(), part.posY.toInt()),
        dstSize = IntSize(part.designWidth, part.designHeight),
    )
}

/** Pantalla de prueba: emociones, gestos, voz RMS, lookAt por tap. */
