package com.haru.avatar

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
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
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

/** Pieza recortada con posición en lienzo maestro y pivote normalizado (0..1). */
data class AvatarPart(
    val bitmap: ImageBitmap,
    val posX: Float,
    val posY: Float,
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

    Canvas(modifier = modifier.pointerInput(Unit) { detectTapGestures { onAvatarTapped() } }) {
        val scaleFactor = size.width / assets.canvasWidth
        withTransform({ scale(scaleFactor, scaleFactor, pivot = Offset.Zero) }) {
            // Partes
            val cabelloTrasero = part("haru_cabello_trasero")
            val mechonIzq = part("haru_mechon_izq")
            val mechonDer = part("haru_mechon_der")
            val flequillo = part("haru_flequillo_frontal") ?: part("haru_flequillo")
            val musloIzq = part("haru_muslo_izq")
            val botaIzq = part("haru_bota_izq")
            val musloDer = part("haru_muslo_der")
            val botaDer = part("haru_bota_der")
            val piernasBoots = part("haru_piernas_botas") // fallback viejo
            val cadera = part("haru_cadera_cintura")
            val torso = part("haru_torso_pecho") ?: part("haru_torso_chaqueta")
            val faldaFront = part("haru_falda_frontal") ?: part("haru_falda")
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
            val parpados = part("haru_parpados_pestanas") ?: part("haru_pestanas")
            val cejaIzq = part("haru_ceja_izq") ?: part("haru_cejas")
            val cejaDer = part("haru_ceja_der")
            val bocaCerrada = part("haru_boca_cerrada")
            val bocaAbierta = part("haru_boca_abierta")
            val gafas = part("haru_gafas")

            val pelvisPivot = Offset(assets.canvasWidth * 0.5f, assets.canvasHeight * 0.50f)
            val waistPivot = Offset(assets.canvasWidth * 0.5f, assets.canvasHeight * 0.48f)

            // Capa trasera cabello (detrás de todo)
            cabelloTrasero?.let {
                withTransform({
                    rotate(controller.hairSwayAngle, pivot = it.pivotPx())
                    translate(left = -controller.headAngleX * 0.5f, top = controller.breathOffsetY * 0.2f)
                }) { drawPart(it) }
            }

            // Piernas (si hay segmentadas, usarlas; si no, fallback)
            if (musloIzq != null && botaIzq != null) {
                withTransform({ rotate(controller.leftThighAngle, pivot = musloIzq.pivotPx()) }) {
                    drawPart(musloIzq)
                    withTransform({ rotate(controller.leftBootAngle, pivot = botaIzq.pivotPx()) }) { drawPart(botaIzq) }
                }
            } else piernasBoots?.let { drawPart(it) }
            if (musloDer != null && botaDer != null) {
                withTransform({ rotate(controller.rightThighAngle, pivot = musloDer.pivotPx()) }) {
                    drawPart(musloDer)
                    withTransform({ rotate(controller.rightBootAngle, pivot = botaDer.pivotPx()) }) { drawPart(botaDer) }
                }
            }

            // Nodo pelvis/cintura con respiración
            withTransform({
                translate(top = controller.breathOffsetY)
                rotate(controller.hipAngle, pivot = pelvisPivot)
            }) {
                // Faldas traseras/laterales con física independiente
                faldaIzq?.let { withTransform({ rotate(controller.skirtLeftSway, pivot = it.pivotPx()) }) { drawPart(it) } }
                faldaDer?.let { withTransform({ rotate(controller.skirtRightSway, pivot = it.pivotPx()) }) { drawPart(it) } }
                faldaFront?.let { withTransform({ rotate(controller.skirtFrontSway, pivot = it.pivotPx()) }) { drawPart(it) } }
                cadera?.let { drawPart(it) }

                // Torso
                withTransform({ rotate(controller.torsoAngle, pivot = waistPivot) }) {
                    torso?.let { drawPart(it) }
                    hombreras?.let { withTransform({ rotate(controller.shoulderPadSway, pivot = it.pivotPx()) }) { drawPart(it) } }

                    // Brazo izq: hombro -> codo -> mano
                    brazoIzqSup?.let { sup ->
                        withTransform({ rotate(controller.leftShoulderAngle, pivot = sup.pivotPx()) }) {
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
                    val headPivot = rostro?.pivotPx() ?: Offset(assets.canvasWidth * 0.5f, assets.canvasHeight * 0.24f)
                    withTransform({
                        rotate(controller.headAngleZ, pivot = headPivot)
                        translate(left = controller.headAngleX * 0.8f)
                    }) {
                        rostro?.let { drawPart(it) }
                        esclerotica?.let { drawPart(it) }

                        // Iris dentro de ojos (paralaje + blink por escala de párpados)
                        val eyeCenterY = esclerotica?.let { it.posY + it.bitmap.height / 2f } ?: (irisIzq?.let { it.posY + it.bitmap.height / 2f } ?: 0f)
                        withTransform({
                            translate(left = controller.pupilOffset.x * 7f + controller.headAngleX * 0.25f, top = controller.pupilOffset.y * 5f)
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
                                translate(left = controller.headAngleX * 0.2f, top = controller.cejaIzqY + controller.browOffsetY)
                                rotate(controller.cejaIzqAngle + controller.browAngle, pivot = it.pivotPx())
                            }) { drawPart(it) }
                        }
                        cejaDer?.let {
                            withTransform({
                                translate(left = controller.headAngleX * 0.2f, top = controller.cejaDerY + controller.browOffsetY)
                                rotate(controller.cejaDerAngle - controller.browAngle, pivot = it.pivotPx())
                            }) { drawPart(it) }
                        }

                        // Boca
                        withTransform({ translate(left = controller.headAngleX * 0.3f) }) {
                            if (controller.mouthOpenY < 0.15f) bocaCerrada?.let { drawPart(it) }
                            else bocaAbierta?.let { mo ->
                                val mouthPivot = Offset(mo.posX + mo.bitmap.width / 2f, mo.posY + mo.bitmap.height * 0.35f)
                                withTransform({ scale(1f, 0.4f + controller.mouthOpenY * 0.85f, pivot = mouthPivot) }) { drawPart(mo) }
                            }
                        }

                        gafas?.let { withTransform({ translate(left = controller.headAngleX * 0.55f) }) { drawPart(it) } }

                        // Mechones laterales + flequillo (física independiente)
                        mechonIzq?.let { withTransform({ rotate(controller.hairSideLSway * 0.35f, pivot = it.pivotPx()); translate(left = controller.headAngleX * 0.45f) }) { drawPart(it) } }
                        mechonDer?.let { withTransform({ rotate(controller.hairSideRSway * 0.35f, pivot = it.pivotPx()); translate(left = controller.headAngleX * 0.45f) }) { drawPart(it) } }
                        flequillo?.let { withTransform({ rotate(controller.hairSwayAngle * 0.20f, pivot = it.pivotPx()); translate(left = controller.headAngleX * 0.65f) }) { drawPart(it) } }
                    }
                }
            }
        }
    }
}

private fun AvatarPart.pivotPx(): Offset = Offset(posX + bitmap.width * pivotNormalized.x, posY + bitmap.height * pivotNormalized.y)

private fun DrawScope.drawPart(part: AvatarPart) {
    drawImage(
        image = part.bitmap,
        dstOffset = IntOffset(part.posX.toInt(), part.posY.toInt()),
        dstSize = IntSize(part.bitmap.width, part.bitmap.height),
    )
}

/** Pantalla de prueba: emociones, gestos, voz RMS, lookAt por tap. */
@Composable
fun HaruAvatarTestScreen(assets: HaruAvatarAssetSet, modifier: Modifier = Modifier) {
    val controller = remember { AIAvatarController() }
    var rms by remember { mutableFloatStateOf(0f) }
    var autoVoice by remember { mutableStateOf(false) }

    LaunchedEffect(autoVoice) {
        if (!autoVoice) return@LaunchedEffect
        var t = 0f
        while (autoVoice) {
            withFrameNanos { }
            t += 0.016f
            val wave = (kotlin.math.sin(t * 8f) * 0.5f + 0.5f) * (kotlin.math.sin(t * 2.3f) * 0.5f + 0.5f)
            controller.setSpeakingAmplitude(wave); rms = wave
        }
        controller.setSpeakingAmplitude(0f); rms = 0f
    }

    Column(modifier = modifier.fillMaxSize().background(Color(0xFF111111)).padding(12.dp)) {
        Box(
            modifier = Modifier.fillMaxWidth().weight(1f).pointerInput(Unit) {
                detectTapGestures { offset ->
                    val nx = ((offset.x / size.width) - 0.5f) * 2f
                    val ny = ((offset.y / size.height) - 0.5f) * 2f
                    controller.lookAt(nx, ny)
                }
            },
            contentAlignment = Alignment.Center,
        ) { HaruAvatar25D(controller = controller, assets = assets, modifier = Modifier.size(320.dp, 428.dp)) }

        Spacer(Modifier.height(8.dp))
        Text("Emoción: ${controller.emotion}", color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { controller.setEmotion(AvatarEmotion.NEUTRAL) }) { Text("Neutral") }
            Button(onClick = { controller.setEmotion(AvatarEmotion.HAPPY) }) { Text("Happy") }
            Button(onClick = { controller.setEmotion(AvatarEmotion.THINKING) }) { Text("Think") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { controller.setEmotion(AvatarEmotion.EXPLAINING) }) { Text("Explain") }
            Button(onClick = { controller.setEmotion(AvatarEmotion.SURPRISED) }) { Text("Surprise") }
            Button(onClick = { autoVoice = !autoVoice }) { Text(if (autoVoice) "Stop voz" else "Sim voz") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { controller.triggerEnergeticGesture(EnergeticGesture.POINT_BOARD) }) { Text("Señalar") }
            Button(onClick = { controller.triggerEnergeticGesture(EnergeticGesture.CELEBRATE) }) { Text("Celebrar") }
            Button(onClick = { controller.triggerEnergeticGesture(EnergeticGesture.WAVE) }) { Text("Saludar") }
        }
        Text("RMS voz: ${"%.2f".format(rms)}", color = Color.LightGray)
        Slider(value = rms, onValueChange = { rms = it; autoVoice = false; controller.setSpeakingAmplitude(it) }, valueRange = 0f..1f)
        Text("Toca el área del avatar para lookAt(x,y).", color = Color.Gray)
    }
}
