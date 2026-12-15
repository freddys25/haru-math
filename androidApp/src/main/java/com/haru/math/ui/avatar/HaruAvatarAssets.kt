package com.haru.math.ui.avatar

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import com.haru.math.R

@Composable
fun rememberHaruAvatarAssets(): HaruAvatarAssetSet {
    // Lienzo base unificado: 896x1200 (coordenadas reales de las 31 piezas PNG). (relación 1376/768 ≈ 1.7917)
    // Todos los pivotNormalized se recalcularon usando los centros reales
    // medidos de cada capa contra haru_base_ref.png, para que la transformación
    // identidad (headYaw=0, headPitch=0, armRaise=0, breath=0) produzca un
    // ensamblaje exacto con la ilustración original sin recortes ni extremidades
    // duplicadas.
    val parts = mapOf(
        "haru_cabello_trasero" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_cabello_trasero), posX = 161.0f, posY = 48.0f, designWidth = 573, designHeight = 504, pivotNormalized = Offset(0.5f, 0.12f)),
        "haru_mechon_izq" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_mechon_izq), posX = 215.0f, posY = 120.0f, designWidth = 143, designHeight = 336, pivotNormalized = Offset(0.7f, 0.08f)),
        "haru_mechon_der" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_mechon_der), posX = 537.0f, posY = 120.0f, designWidth = 143, designHeight = 336, pivotNormalized = Offset(0.3f, 0.08f)),
        "haru_flequillo_frontal" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_flequillo_frontal), posX = 304.0f, posY = 48.0f, designWidth = 287, designHeight = 192, pivotNormalized = Offset(0.5f, 0.15f)),
        "haru_muslo_izq" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_muslo_izq), posX = 358.0f, posY = 672.0f, designWidth = 90, designHeight = 192, pivotNormalized = Offset(0.5f, 0.08f)),
        "haru_bota_izq" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_bota_izq), posX = 340.0f, posY = 827.0f, designWidth = 108, designHeight = 313, pivotNormalized = Offset(0.5f, 0.08f)),
        "haru_muslo_der" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_muslo_der), posX = 448.0f, posY = 672.0f, designWidth = 89, designHeight = 192, pivotNormalized = Offset(0.5f, 0.08f)),
        "haru_bota_der" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_bota_der), posX = 448.0f, posY = 827.0f, designWidth = 107, designHeight = 313, pivotNormalized = Offset(0.5f, 0.08f)),
        "haru_cadera_cintura" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_cadera_cintura), posX = 304.0f, posY = 528.0f, designWidth = 287, designHeight = 144, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_torso_pecho" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_torso_pecho), posX = 286.0f, posY = 300.0f, designWidth = 323, designHeight = 252, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_falda_frontal" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_falda_frontal), posX = 250.0f, posY = 600.0f, designWidth = 395, designHeight = 336, pivotNormalized = Offset(0.5f, 0.05f)),
        "haru_falda_izq" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_falda_izq), posX = 161.0f, posY = 600.0f, designWidth = 215, designHeight = 360, pivotNormalized = Offset(0.7f, 0.05f)),
        "haru_falda_der" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_falda_der), posX = 519.0f, posY = 600.0f, designWidth = 215, designHeight = 360, pivotNormalized = Offset(0.3f, 0.05f)),
        "haru_hombreras_cordones" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_hombreras_cordones), posX = 250.0f, posY = 288.0f, designWidth = 395, designHeight = 120, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_brazo_izq_sup" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_brazo_izq_sup), posX = 232.0f, posY = 312.0f, designWidth = 126, designHeight = 156, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_brazo_izq_inf" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_brazo_izq_inf), posX = 197.0f, posY = 432.0f, designWidth = 116, designHeight = 144, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_mano_izq" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_mano_izq), posX = 170.0f, posY = 540.0f, designWidth = 107, designHeight = 120, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_brazo_der_sup" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_brazo_der_sup), posX = 537.0f, posY = 312.0f, designWidth = 126, designHeight = 156, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_brazo_der_inf" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_brazo_der_inf), posX = 582.0f, posY = 432.0f, designWidth = 116, designHeight = 144, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_mano_der" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_mano_der), posX = 618.0f, posY = 540.0f, designWidth = 107, designHeight = 120, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_cuello" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_cuello), posX = 394.0f, posY = 252.0f, designWidth = 107, designHeight = 96, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_rostro_base" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_rostro_base), posX = 340.0f, posY = 96.0f, designWidth = 215, designHeight = 204, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_esclerotica" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_esclerotica), posX = 367.0f, posY = 174.0f, designWidth = 161, designHeight = 48, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_iris_izq" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_iris_izq), posX = 385.0f, posY = 180.0f, designWidth = 45, designHeight = 36, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_iris_der" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_iris_der), posX = 465.0f, posY = 180.0f, designWidth = 45, designHeight = 36, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_parpados_pestanas" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_parpados_pestanas), posX = 367.0f, posY = 162.0f, designWidth = 161, designHeight = 60, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_ceja_izq" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_ceja_izq), posX = 376.0f, posY = 150.0f, designWidth = 63, designHeight = 30, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_ceja_der" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_ceja_der), posX = 456.0f, posY = 150.0f, designWidth = 63, designHeight = 30, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_boca_cerrada" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_boca_cerrada), posX = 412.0f, posY = 234.0f, designWidth = 71, designHeight = 36, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_boca_abierta" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_boca_abierta), posX = 412.0f, posY = 234.0f, designWidth = 71, designHeight = 48, pivotNormalized = Offset(0.5f, 0.5f)),
        "haru_gafas" to AvatarPart(ImageBitmap.imageResource(R.drawable.haru_gafas), posX = 358.0f, posY = 162.0f, designWidth = 179, designHeight = 66, pivotNormalized = Offset(0.5f, 0.5f)),
    )
    return HaruAvatarAssetSet(896f, 1200f, parts)
}