package com.haru.math.ui.avatar

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import com.haru.math.data.avatar.AvatarAssetDiscovery
import com.haru.math.data.avatar.AvatarAssetRepository
import com.haru.math.graphics.avatar.AvatarFrame

/**
 * Avatar principal cuando las piezas PNG del rig están empaquetadas.
 * Usa los mismos parámetros de AvatarEngine que el Live2D: respiración, mirada,
 * parpadeo, cejas y apertura de boca para lip-sync.
 */
@Composable
fun PaperdollAvatar(
    frame: AvatarFrame,
    inventory: com.haru.math.data.avatar.AvatarInventory,
    repository: AvatarAssetRepository,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        scale(size.width / 200f, size.height / 200f) {
            val sway = frame.sway * 4f
            val breath = frame.breath * 1.5f

            fun part(key: String, x: Float, y: Float, w: Float, h: Float, alpha: Float = 1f) {
                val path = inventory.parts[key] ?: return
                val bitmap = repository.bitmap(path) ?: return
                drawImage(
                    image = bitmap,
                    dstOffset = IntOffset((x + sway).toInt(), y.toInt()),
                    dstSize = IntSize(w.toInt(), h.toInt()),
                    alpha = alpha,
                )
            }

            // Cuerpo y cabello posterior (capas de profundidad baja).
            part("cabello_fondo", 24f, 12f, 152f, 160f)
            part("piernas_botas_completas", 58f, 138f, 84f, 62f)
            part("falda", 50f, 118f, 100f, 56f)
            part("torso_chaqueta", 40f, 82f, 120f, 92f + breath)
            part("cuello_clavicula", 86f, 74f, 28f, 20f)
            part("hombro_brazo_superior_izq", 26f, 88f, 34f, 62f)
            part("hombro_brazo_superior_der", 140f, 88f, 34f, 62f)
            part("antebrazo_codo_izq", 20f, 132f, 30f, 50f)
            part("antebrazo_codo_der", 150f, 132f, 30f, 50f)
            part("mano_relajada_izq", 18f, 174f, 24f, 24f)
            part("mano_relajada_der", 158f, 174f, 24f, 24f)

            // Cabeza: se inclina con la emoción y el balanceo procedural.
            rotate(frame.headTilt * 9f + frame.sway * 2f, pivot = Offset(100f, 78f)) {
                part("rostro_vacio", 64f, 40f, 72f, 70f)

                val eyeShiftX = frame.eyeX * 3.5f
                val eyeShiftY = frame.eyeY * 2.5f

                part("esclerotica_izq", 76f + eyeShiftX, 66f + eyeShiftY, 20f, 16f)
                part("esclerotica_der", 104f + eyeShiftX, 66f + eyeShiftY, 20f, 16f)
                part("ojo_iris_izq", 79f + eyeShiftX, 68f + eyeShiftY, 14f, 12f)
                part("ojo_iris_der", 107f + eyeShiftX, 68f + eyeShiftY, 14f, 12f)
                part("pupila_izq", 83f + eyeShiftX, 70f + eyeShiftY, 8f, 8f)
                part("pupila_der", 111f + eyeShiftX, 70f + eyeShiftY, 8f, 8f)

                // Parpado superior baja con blink; el inferior siempre queda detrás de las pestañas.
                val lidDrop = frame.blink * 15f
                part("parpado_inf_izq", 76f, 74f, 20f, 7f)
                part("parpado_inf_der", 104f, 74f, 20f, 7f)
                part("parpado_sup_izq", 76f, 62f + lidDrop, 20f, 10f)
                part("parpado_sup_der", 104f, 62f + lidDrop, 20f, 10f)
                part("pestanas_izq", 74f, 62f + lidDrop * 0.6f, 24f, 10f)
                part("pestanas_der", 102f, 62f + lidDrop * 0.6f, 24f, 10f)

                rotate(-frame.browLeft * 12f, pivot = Offset(86f, 58f)) {
                    part("ceja_izq", 76f, 54f, 22f, 9f)
                }
                rotate(frame.browRight * 12f, pivot = Offset(114f, 58f)) {
                    part("ceja_der", 102f, 54f, 22f, 9f)
                }

                part("gafas", 72f, 62f, 56f, 24f)
                part("boca_cerrada", 90f, 96f, 20f, 12f, alpha = 1f - frame.mouthOpen)
                part("boca_abierta", 90f, 96f, 20f, 12f, alpha = frame.mouthOpen)

                part("flequillo_frontal", 60f, 24f, 80f, 46f)
                part("mechon_lateral_izq", 56f, 40f, 24f, 66f)
                part("mechon_lateral_der", 120f, 40f, 24f, 66f)
                part("coleta_degradado", 128f, 52f, 40f, 70f, alpha = 0.9f)
            }
        }
    }
}
