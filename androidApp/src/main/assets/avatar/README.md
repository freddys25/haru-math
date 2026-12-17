Avatar 2.5D Haru
================

El motor activo en produccion usa las 31 piezas PNG en `androidApp/src/main/res/drawable-nodpi/`
con lienzo maestro 896x1200 (ver `HaruAvatarAssets.kt` y `HaruAvatarWidget.kt`).

Este directorio de assets conserva solo archivos de runtime para el host Live2D opcional:
- `avatar_host.html`
- `avatar_engine.js`

Los assets de pipeline/diseño (ORA, atlas, piezas_rig, demos y PNGs fuente) se retiraron del APK.
Los scripts utiles de pipeline se conservan en `tools/avatar-pipeline/`.