import os
import cv2
import numpy as np
from PIL import Image

# Rutas configuradas
BASE_DIR = "/home/savierjbeli/Documentos/profe haru/avatar/avatar"
DRAWABLE_OUT_DIR = os.path.join(BASE_DIR, "drawable_export")
KOTLIN_OUT_FILE = os.path.join(BASE_DIR, "AvatarPartsGenerated.kt")
APP_DRAWABLE_DIR = os.path.realpath(
    os.path.join(BASE_DIR, "..", "..", "app", "src", "main", "res", "drawable-nodpi")
)


def _resolve_input():
    candidates = [
        os.path.join(BASE_DIR, "image_e93b81.png"),
        os.path.join(BASE_DIR, "profesora_apose_base.png"),
        os.path.join(BASE_DIR, "..", "profesora_apose_base.png"),
        os.path.join(BASE_DIR, "..", "haru avatar", "profesora_apose_base.png"),
        "/home/savierjbeli/Documentos/profe haru/haru avatar/profesora_apose_base.png",
    ]
    for p in candidates:
        rp = os.path.realpath(p)
        if os.path.exists(rp):
            return rp
    raise FileNotFoundError("No se encontró imagen de entrada. Busqué: " + ", ".join(candidates))


INPUT_IMAGE = _resolve_input()

os.makedirs(DRAWABLE_OUT_DIR, exist_ok=True)


def limpiar_fondo(img_bgra, tolerancia=12):
    """Conserva el alfa original y elimina fondo blanco exterior conectado al borde.

    La imagen base es RGBA: usar IMREAD_COLOR convertiría el fondo transparente
    en negro opaco. Aquí el alfa original manda; los píxeles con alfa bajo pasan
    a alpha=0 y su RGB se pone a (0,0,0) para evitar halos al rotar.
    """
    bgr = img_bgra[:, :, :3].copy()
    alpha_original = img_bgra[:, :, 3].copy()
    alpha = alpha_original.copy()
    alpha[alpha < 8] = 0

    h, w = img_bgra.shape[:2]
    mask = np.zeros((h + 2, w + 2), np.uint8)
    flags = 4 | (255 << 8) | cv2.FLOODFILL_FIXED_RANGE | cv2.FLOODFILL_MASK_ONLY
    lo = (tolerancia, tolerancia, tolerancia)
    hi = (tolerancia, tolerancia, tolerancia)
    for x, y in [(0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)]:
        if alpha[y, x] > 200 and int(bgr[y, x].min()) > 235:
            cv2.floodFill(bgr, mask, (x, y), 255, lo, hi, flags)
    alpha[mask[1:-1, 1:-1] > 0] = 0

    alpha = cv2.GaussianBlur(alpha, (3, 3), 0)
    alpha[alpha_original < 8] = 0

    out = img_bgra.copy()
    out[:, :, :3] = bgr
    out[:, :, 3] = alpha
    out[out[:, :, 3] == 0, :3] = 0
    return out


def aplicar_mascara_capsula(recorte_bgra, feather=8, radio_x=None, radio_y=None):
    """Aplica máscara cápsula/óvalo con feather alfa para evitar cortes rectos en articulaciones."""
    h, w = recorte_bgra.shape[:2]
    if h < 4 or w < 4:
        return recorte_bgra
    rx = int((w / 2) if radio_x is None else radio_x)
    ry = int((h / 2) if radio_y is None else radio_y)
    rx = max(1, min(rx, w // 2))
    ry = max(1, min(ry, h // 2))
    mask = np.zeros((h, w), dtype=np.uint8)
    cv2.ellipse(mask, (w // 2, h // 2), (rx, ry), 0, 0, 360, 255, -1)
    if feather > 0:
        k = feather * 2 + 1
        mask = cv2.GaussianBlur(mask, (k, k), 0)
    out = recorte_bgra.copy()
    out[:, :, 3] = (out[:, :, 3].astype(np.float32) * (mask.astype(np.float32) / 255.0)).astype(np.uint8)
    out[out[:, :, 3] == 0, :3] = 0
    return out


def aplicar_mascara_suave(recorte_bgra, margen_feather=6):
    """Feather rectangular suave para piezas grandes."""
    h, w = recorte_bgra.shape[:2]
    if h <= margen_feather * 2 or w <= margen_feather * 2:
        return recorte_bgra
    mascara_borde = np.ones((h, w), dtype=np.float32)
    for i in range(margen_feather):
        factor = (i + 1) / float(margen_feather)
        mascara_borde[i, :] = np.minimum(mascara_borde[i, :], factor)
        mascara_borde[h - 1 - i, :] = np.minimum(mascara_borde[h - 1 - i, :], factor)
        mascara_borde[:, i] = np.minimum(mascara_borde[:, i], factor)
        mascara_borde[:, w - 1 - i] = np.minimum(mascara_borde[:, w - 1 - i], factor)
    out = recorte_bgra.copy()
    out[:, :, 3] = (out[:, :, 3].astype(np.float32) * mascara_borde).astype(np.uint8)
    out[out[:, :, 3] == 0, :3] = 0
    return out


def guardar_png(recorte_bgra, ruta):
    """Guarda RGBA de 32 bits con PIL; nunca RGB/JPEG de 24 bits."""
    rgba = cv2.cvtColor(recorte_bgra, cv2.COLOR_BGRA2RGBA)
    Image.fromarray(rgba, mode="RGBA").save(ruta, format="PNG")


def procesar_avatar():
    print(f"Usando imagen: {INPUT_IMAGE}")
    img_bgra = cv2.imread(INPUT_IMAGE, cv2.IMREAD_UNCHANGED)
    if img_bgra is None:
        raise FileNotFoundError(f"No se encontró la imagen en: {INPUT_IMAGE}")
    if img_bgra.shape[2] == 3:
        img_bgra = cv2.cvtColor(img_bgra, cv2.COLOR_BGR2BGRA)

    h, w = img_bgra.shape[:2]
    img_rgba = limpiar_fondo(img_bgra)
    guardar_png(img_rgba, os.path.join(DRAWABLE_OUT_DIR, "haru_cuerpo_completo.png"))

    # (nx1, ny1, nx2, ny2, pivotX, pivotY, mask_type, feather)
    # mask_type: 'capsule' para articulaciones, 'soft' para piezas grandes/ropa
    P = {
        # Cabello (4)
        "haru_cabello_trasero":   (0.18, 0.04, 0.82, 0.46, 0.50, 0.12, "soft", 10),
        "haru_mechon_izq":        (0.24, 0.10, 0.40, 0.38, 0.70, 0.08, "capsule", 8),
        "haru_mechon_der":        (0.60, 0.10, 0.76, 0.38, 0.30, 0.08, "capsule", 8),
        "haru_flequillo_frontal": (0.34, 0.04, 0.66, 0.20, 0.50, 0.15, "soft", 8),
        # Piernas articuladas (4)
        "haru_muslo_izq":         (0.40, 0.56, 0.50, 0.72, 0.50, 0.08, "capsule", 8),
        "haru_bota_izq":          (0.38, 0.69, 0.50, 0.95, 0.50, 0.08, "capsule", 8),
        "haru_muslo_der":         (0.50, 0.56, 0.60, 0.72, 0.50, 0.08, "capsule", 8),
        "haru_bota_der":          (0.50, 0.69, 0.62, 0.95, 0.50, 0.08, "capsule", 8),
        # Ropa con física (6)
        "haru_cadera_cintura":    (0.34, 0.44, 0.66, 0.56, 0.50, 0.50, "soft", 8),
        "haru_torso_pecho":       (0.32, 0.25, 0.68, 0.46, 0.50, 0.90, "soft", 8),
        "haru_falda_frontal":     (0.28, 0.50, 0.72, 0.78, 0.50, 0.05, "soft", 10),
        "haru_falda_izq":         (0.18, 0.50, 0.42, 0.80, 0.70, 0.05, "soft", 10),
        "haru_falda_der":         (0.58, 0.50, 0.82, 0.80, 0.30, 0.05, "soft", 10),
        "haru_hombreras_cordones":(0.28, 0.24, 0.72, 0.34, 0.50, 0.50, "soft", 6),
        # Brazos completos (6)
        "haru_brazo_izq_sup":     (0.26, 0.26, 0.40, 0.39, 0.80, 0.15, "capsule", 7),
        "haru_brazo_izq_inf":     (0.22, 0.36, 0.35, 0.48, 0.75, 0.12, "capsule", 7),
        "haru_mano_izq":          (0.19, 0.45, 0.31, 0.55, 0.72, 0.12, "capsule", 6),
        "haru_brazo_der_sup":     (0.60, 0.26, 0.74, 0.39, 0.20, 0.15, "capsule", 7),
        "haru_brazo_der_inf":     (0.65, 0.36, 0.78, 0.48, 0.25, 0.12, "capsule", 7),
        "haru_mano_der":          (0.69, 0.45, 0.81, 0.55, 0.28, 0.12, "capsule", 6),
        # Cabeza y rostro granular (11)
        "haru_cuello":            (0.44, 0.21, 0.56, 0.29, 0.50, 0.85, "capsule", 6),
        "haru_rostro_base":       (0.38, 0.08, 0.62, 0.25, 0.50, 0.85, "soft", 8),
        "haru_esclerotica":       (0.41, 0.145, 0.59, 0.185, 0.50, 0.50, "soft", 3),
        "haru_iris_izq":          (0.43, 0.150, 0.48, 0.180, 0.50, 0.50, "capsule", 2),
        "haru_iris_der":          (0.52, 0.150, 0.57, 0.180, 0.50, 0.50, "capsule", 2),
        "haru_parpados_pestanas": (0.41, 0.135, 0.59, 0.185, 0.50, 0.40, "soft", 3),
        "haru_ceja_izq":          (0.42, 0.125, 0.49, 0.150, 0.75, 0.60, "capsule", 2),
        "haru_ceja_der":          (0.51, 0.125, 0.58, 0.150, 0.25, 0.60, "capsule", 2),
        "haru_boca_cerrada":      (0.46, 0.195, 0.54, 0.225, 0.50, 0.50, "capsule", 3),
        "haru_boca_abierta":      (0.46, 0.195, 0.54, 0.235, 0.50, 0.40, "capsule", 3),
        "haru_gafas":             (0.40, 0.135, 0.60, 0.190, 0.50, 0.50, "soft", 3),
    }

    lineas_kotlin = [
        "package com.savierjbeli.harumath.ui.avatar",
        "",
        "import androidx.compose.runtime.Composable",
        "import androidx.compose.ui.geometry.Offset",
        "import androidx.compose.ui.graphics.ImageBitmap",
        "import androidx.compose.ui.res.imageResource",
        "import com.savierjbeli.harumath.R",
        "",
        f"// Resolución del lienzo maestro: {w}f x {h}f",
        "data class AvatarPart(",
        "    val bitmap: ImageBitmap,",
        "    val posX: Float,",
        "    val posY: Float,",
        "    val designWidth: Int,",
        "    val designHeight: Int,",
        "    val pivotNormalized: Offset = Offset(0.5f, 0.5f),",
        ")",
        "",
        "data class HaruAvatarAssetSet(",
        "    val canvasWidth: Float,",
        "    val canvasHeight: Float,",
        "    val parts: Map<String, AvatarPart>",
        ")",
        "",
        "@Composable",
        "fun rememberHaruAvatarAssets(): HaruAvatarAssetSet {",
        "    val parts = mapOf(",
    ]

    copiadas = 0
    for nombre, (nx1, ny1, nx2, ny2, px, py, mask_type, feather) in P.items():
        x1, y1 = int(nx1 * w), int(ny1 * h)
        x2, y2 = int(nx2 * w), int(ny2 * h)
        x1, y1 = max(0, x1), max(0, y1)
        x2, y2 = min(w, x2), min(h, y2)
        recorte = img_rgba[y1:y2, x1:x2].copy()
        if mask_type == "capsule":
            recorte = aplicar_mascara_capsula(recorte, feather=feather)
        else:
            recorte = aplicar_mascara_suave(recorte, margen_feather=feather)

        ruta_png = os.path.join(DRAWABLE_OUT_DIR, f"{nombre}.png")
        guardar_png(recorte, ruta_png)
        if os.path.isdir(APP_DRAWABLE_DIR):
            guardar_png(recorte, os.path.join(APP_DRAWABLE_DIR, f"{nombre}.png"))
            copiadas += 1

        lineas_kotlin.append(
            f'        "{nombre}" to AvatarPart('
            f'ImageBitmap.imageResource(R.drawable.{nombre}), '
            f'posX = {x1}.0f, posY = {y1}.0f, '
            f'designWidth = {x2 - x1}, designHeight = {y2 - y1}, '
            f'pivotNormalized = Offset({px}f, {py}f)),'
        )
        print(f"Exportado: {nombre}.png -> posX={x1}, posY={y1} ({x2-x1}x{y2-y1}) mask={mask_type}")

    lineas_kotlin.extend([
        "    )",
        f"    return HaruAvatarAssetSet({w}f, {h}f, parts)",
        "}",
    ])
    with open(KOTLIN_OUT_FILE, "w", encoding="utf-8") as f:
        f.write("\n".join(lineas_kotlin))

    print(f"\nListo. {len(P)} piezas en: {DRAWABLE_OUT_DIR}")
    print(f"Copiadas a drawable-nodpi: {copiadas}")
    print(f"Código Kotlin generado en: {KOTLIN_OUT_FILE}")


if __name__ == "__main__":
    procesar_avatar()
