package com.haru.math.ui.avatar

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import org.jetbrains.compose.resources.imageResource
import com.haru.math.shared.resources.Res
import com.haru.math.shared.resources.*

/**
 * Carga las 31 piezas del rig 2.5D desde Compose Multiplatform Resources.
 * Los PNGs viven en shared/src/commonMain/composeResources/drawable/.
 * imageResource devuelve ImageBitmap directamente en CMP 1.7.1.
 */
@Composable
fun rememberHaruAvatarAssets(): HaruAvatarAssetSet {
    // Lienzo base unificado 896x1200: pivotes medidos contra haru_base_ref.png
    // para que la pose identidad ensamble la ilustración sin recortes ni duplicados.
    val parts = mapOf(
        "haru_cabello_trasero" to AvatarPart(
            imageResource(Res.drawable.haru_cabello_trasero), 161.0f, 48.0f, 573, 504, Offset(0.5f, 0.12f)),
        "haru_mechon_izq" to AvatarPart(
            imageResource(Res.drawable.haru_mechon_izq), 215.0f, 120.0f, 143, 336, Offset(0.7f, 0.08f)),
        "haru_mechon_der" to AvatarPart(
            imageResource(Res.drawable.haru_mechon_der), 537.0f, 120.0f, 143, 336, Offset(0.3f, 0.08f)),
        "haru_flequillo_frontal" to AvatarPart(
            imageResource(Res.drawable.haru_flequillo_frontal), 304.0f, 48.0f, 287, 192, Offset(0.5f, 0.15f)),
        "haru_muslo_izq" to AvatarPart(
            imageResource(Res.drawable.haru_muslo_izq), 358.0f, 672.0f, 90, 192, Offset(0.5f, 0.08f)),
        "haru_bota_izq" to AvatarPart(
            imageResource(Res.drawable.haru_bota_izq), 340.0f, 827.0f, 108, 313, Offset(0.5f, 0.08f)),
        "haru_muslo_der" to AvatarPart(
            imageResource(Res.drawable.haru_muslo_der), 448.0f, 672.0f, 89, 192, Offset(0.5f, 0.08f)),
        "haru_bota_der" to AvatarPart(
            imageResource(Res.drawable.haru_bota_der), 448.0f, 827.0f, 107, 313, Offset(0.5f, 0.08f)),
        "haru_cadera_cintura" to AvatarPart(
            imageResource(Res.drawable.haru_cadera_cintura), 304.0f, 528.0f, 287, 144, Offset(0.5f, 0.5f)),
        "haru_torso_pecho" to AvatarPart(
            imageResource(Res.drawable.haru_torso_pecho), 286.0f, 300.0f, 323, 252, Offset(0.5f, 0.5f)),
        "haru_falda_frontal" to AvatarPart(
            imageResource(Res.drawable.haru_falda_frontal), 250.0f, 600.0f, 395, 336, Offset(0.5f, 0.05f)),
        "haru_falda_izq" to AvatarPart(
            imageResource(Res.drawable.haru_falda_izq), 161.0f, 600.0f, 215, 360, Offset(0.7f, 0.05f)),
        "haru_falda_der" to AvatarPart(
            imageResource(Res.drawable.haru_falda_der), 519.0f, 600.0f, 215, 360, Offset(0.3f, 0.05f)),
        "haru_hombreras_cordones" to AvatarPart(
            imageResource(Res.drawable.haru_hombreras_cordones), 250.0f, 288.0f, 395, 120, Offset(0.5f, 0.5f)),
        "haru_brazo_izq_sup" to AvatarPart(
            imageResource(Res.drawable.haru_brazo_izq_sup), 232.0f, 312.0f, 126, 156, Offset(0.5f, 0.5f)),
        "haru_brazo_izq_inf" to AvatarPart(
            imageResource(Res.drawable.haru_brazo_izq_inf), 197.0f, 432.0f, 116, 144, Offset(0.5f, 0.5f)),
        "haru_mano_izq" to AvatarPart(
            imageResource(Res.drawable.haru_mano_izq), 170.0f, 540.0f, 107, 120, Offset(0.5f, 0.5f)),
        "haru_brazo_der_sup" to AvatarPart(
            imageResource(Res.drawable.haru_brazo_der_sup), 537.0f, 312.0f, 126, 156, Offset(0.5f, 0.5f)),
        "haru_brazo_der_inf" to AvatarPart(
            imageResource(Res.drawable.haru_brazo_der_inf), 582.0f, 432.0f, 116, 144, Offset(0.5f, 0.5f)),
        "haru_mano_der" to AvatarPart(
            imageResource(Res.drawable.haru_mano_der), 618.0f, 540.0f, 107, 120, Offset(0.5f, 0.5f)),
        "haru_cuello" to AvatarPart(
            imageResource(Res.drawable.haru_cuello), 394.0f, 252.0f, 107, 96, Offset(0.5f, 0.5f)),
        "haru_rostro_base" to AvatarPart(
            imageResource(Res.drawable.haru_rostro_base), 340.0f, 96.0f, 215, 204, Offset(0.5f, 0.5f)),
        "haru_esclerotica" to AvatarPart(
            imageResource(Res.drawable.haru_esclerotica), 367.0f, 174.0f, 161, 48, Offset(0.5f, 0.5f)),
        "haru_iris_izq" to AvatarPart(
            imageResource(Res.drawable.haru_iris_izq), 385.0f, 180.0f, 45, 36, Offset(0.5f, 0.5f)),
        "haru_iris_der" to AvatarPart(
            imageResource(Res.drawable.haru_iris_der), 465.0f, 180.0f, 45, 36, Offset(0.5f, 0.5f)),
        "haru_parpados_pestanas" to AvatarPart(
            imageResource(Res.drawable.haru_parpados_pestanas), 367.0f, 162.0f, 161, 60, Offset(0.5f, 0.5f)),
        "haru_ceja_izq" to AvatarPart(
            imageResource(Res.drawable.haru_ceja_izq), 376.0f, 150.0f, 63, 30, Offset(0.5f, 0.5f)),
        "haru_ceja_der" to AvatarPart(
            imageResource(Res.drawable.haru_ceja_der), 456.0f, 150.0f, 63, 30, Offset(0.5f, 0.5f)),
        "haru_boca_cerrada" to AvatarPart(
            imageResource(Res.drawable.haru_boca_cerrada), 412.0f, 234.0f, 71, 36, Offset(0.5f, 0.5f)),
        "haru_boca_abierta" to AvatarPart(
            imageResource(Res.drawable.haru_boca_abierta), 412.0f, 234.0f, 71, 48, Offset(0.5f, 0.5f)),
        "haru_gafas" to AvatarPart(
            imageResource(Res.drawable.haru_gafas), 358.0f, 162.0f, 179, 66, Offset(0.5f, 0.5f)),
    )
    return HaruAvatarAssetSet(896f, 1200f, parts)
}
