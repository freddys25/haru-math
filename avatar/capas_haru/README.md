# Capas Haru (separación heurística)

Generadas automáticamente desde `../haru_base.png` (fondo eliminado con `rembg`, modelo `isnet-anime`). **Requieren pulido manual en Krita/GIMP/Photoshop.**

## Archivos

- `cuerpo_base.png` — torso/falda/piernas (heurístico). Se rellenó el hueco del cuello/cabeza con un color promedio de la banda inferior; revisa y repinta para que no queden bordes.
- `cabeza_rostro.png` — región superior del personaje (cara/gafas/cuello) como recorte geométrico.
- `cabello_frontal.png` — franja superior aproximada del cabello.
- `cabello_trasero.png` — silueta superior ampliada/oscurecida como base para cabello detrás; ajustar forma y profundidad.
- `brazo_varita.png` — recorte heurístico del cuadrante superior-izquierdo del cuerpo (candidato a brazo con varita); probablemente necesite corrección de máscara.
- `boca_abierta.png` — parche aproximado de boca tomado de la imagen base (estado original). Para lip-sync, crea variantes abiertas/cerradas en Krita.
- `ojos_cerrados.png` — parche aproximado de ojos tomado de la imagen base. Para parpadeo, pinta la versión cerrada sobre este parche.
- `haru_base_ref.png` — referencia completa.

## Notas importantes

- La separación es **geométrica/heurística**, no segmentación semántica: habrá solapes y zonas faltantes.
- `cabello_frontal`/`cabello_trasero` no son una separación real de capas de pelo; úsalos como punto de partida.
- Para animación 2.5D en Compose, importa cada PNG como capa, define pivotes (cuello, hombro, mandíbula, párpados) y anima con `graphicsLayer`/Canvas.
