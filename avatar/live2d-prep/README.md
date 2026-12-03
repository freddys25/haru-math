# Preparación Live2D - Profe Haru

Esta carpeta contiene los recursos generados desde `../Imagen pegada.png` para importar en **Live2D Cubism Editor**.

## Archivos generados

- `avatar_sin_fondo.png` — Imagen recortada con fondo transparente (canal alfa).
- `avatar_sin_fondo_canvas.png` — Misma imagen en el lienzo original, sin recortar.
- `avatar_original.png` — Copia del original para referencia.

## Siguiente paso en Live2D Cubism Editor

1. Abre **Live2D Cubism Editor** (versión gratuita disponible).
2. Importa `avatar_sin_fondo.png` como textura base (en Cubism también puedes crear un PSD con capas desde tu editor de imagen favorito y luego importarlo).
3. Separa manualmente las partes necesarias para rigging (mínimo recomendado):
   - Cabello (mechones frontal/lateral/trasero)
   - Cejas (izq/der)
   - Ojos (párpado superior/inferior, iris, brillo, blanco) izq/der
   - Boca (formas para visemas: cerrado, A, I, U, E, O)
   - Nariz
   - Rostro/base cabeza
   - Cuello
   - Torso/ropa
   - Brazos/manos (si aplica)
4. Crea la malla (ArtMesh), deformadores y parámetros (Angle X/Y/Z, EyeBlink, MouthOpen, Body X/Y, respiración).
5. Exporta como `.moc3` para usar en **VTube Studio** u otro runtime Live2D.

## Notas

- El fondo blanco fue eliminado automáticamente; revisa bordes y detalles blancos internos (ojos, brillos, ropa) antes de riggear.
- Para mejor calidad de rigging, separa las partes en un editor de imagen (Krita/Photoshop/GIMP) y guarda como PSD con capas antes de importar a Cubism.
