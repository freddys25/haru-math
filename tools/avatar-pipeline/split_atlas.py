import os
from pathlib import Path

import cv2
import numpy as np

BASE = Path(__file__).resolve().parent


def separar_y_guardar_atlas(image_path, output_dir, file_prefix):
    """
    Toma un Texture Atlas, le quita el fondo blanco (lo hace transparente),
    detecta los contornos de cada pieza y las guarda por separado.
    """
    image_path = Path(image_path)
    output_dir = Path(output_dir)

    # 1. Cargar la imagen
    img = cv2.imread(str(image_path), cv2.IMREAD_UNCHANGED)
    if img is None:
        print(f"Error: No se pudo cargar {image_path}")
        return

    # Asegurar que tenga canal Alpha
    if img.shape[2] == 3:
        img = cv2.cvtColor(img, cv2.COLOR_BGR2BGRA)

    # 2. Hacer transparente el fondo (blanco casi puro)
    # Buscamos píxeles donde R, G y B sean superiores a 250
    rgb = img[:, :, :3]
    blanco = (rgb[:, :, 0] > 250) & (rgb[:, :, 1] > 250) & (rgb[:, :, 2] > 250)
    img[blanco, 3] = 0  # Convertir en invisible el fondo

    # 3. Detectar contornos usando escala de grises y umbral
    gris = cv2.cvtColor(img[:, :, :3], cv2.COLOR_BGR2GRAY)
    # Suavizado para evitar ruido en los bordes
    gris_borroso = cv2.GaussianBlur(gris, (5, 5), 0)
    # Cualquier cosa que no sea blanco es objeto
    _, thresh = cv2.threshold(gris_borroso, 250, 255, cv2.THRESH_BINARY_INV)

    # Encontrar contornos externos
    contornos, _ = cv2.findContours(thresh, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)

    output_dir.mkdir(parents=True, exist_ok=True)
    contador = 1

    for c in contornos:
        # Omitir contornos excesivamente pequeños (posible ruido)
        x, y, w, h = cv2.boundingRect(c)
        if w < 10 or h < 10:
            continue

        # 4. Extraer el objeto aplicando máscara para evitar que agarre partes de otros
        mascara = np.zeros(img.shape[:2], dtype=np.uint8)
        cv2.drawContours(mascara, [c], -1, 255, thickness=cv2.FILLED)

        # Recortar el área
        recorte_mascara = mascara[y : y + h, x : x + w]
        recorte_img = img[y : y + h, x : x + w].copy()

        # Aplicar el canal Alpha al recorte según la forma del contorno
        # Si la máscara es 0, hacemos el píxel transparente
        for i in range(h):
            for j in range(w):
                if recorte_mascara[i, j] == 0:
                    recorte_img[i, j, 3] = 0

        # Guardar archivo individual
        out_name = f"{file_prefix}_{contador:02d}.png"
        out_path = output_dir / out_name
        cv2.imwrite(str(out_path), recorte_img)
        print(f"Guardado: {out_path} (Tamaño {w}x{h})")
        contador += 1


# Ejecutar el proceso para ambos archivos
print("Procesando Primer Atlas (Anatomía y Rostro)...")
separar_y_guardar_atlas(
    BASE / "text 1.png",
    BASE / "piezas_rig" / "atlas_00_cuerpo",
    "anatomia_rostro",
)

print("\nProcesando Segundo Atlas (Vestuario y Cabello)...")
separar_y_guardar_atlas(
    BASE / "text 2.png",
    BASE / "piezas_rig" / "atlas_01_ropa",
    "ropa_cabello",
)

print(
    "\n¡Despiece completado! Todas las partes se han guardado con transparencia en la carpeta 'piezas_rig/'."
)
