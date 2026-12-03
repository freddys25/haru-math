# Haru Avatar

Esta carpeta contiene assets del avatar y un demo usable.

## Usable ahora (2.5D, controlable por IA)

- `demo_web/` — demo HTML/Canvas con API JS (`haru.set(...)`), lip-sync por micrófono y controles.

Ejecutar:

```bash
cd "/home/savierjbeli/Documentos/profe haru/haru avatar/demo_web"
python3 -m http.server 8080
```

Abrir `http://localhost:8080`.

## Assets fuente

- `piezas_rig/` — recortes PNG generados desde los atlas (base para Krita/Cubism/rig 2.5D).

## No incluido

- No hay runtime Live2D (`.model3.json`, `.moc3`). Para VTube Studio/apps Live2D hay que riggear y exportar desde Live2D Cubism Editor.
