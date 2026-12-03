# Ajuste de pivotes anatómicos y encuadre del avatar 2.5D

## Intento

Corregir los tres síntomas reportados (manos duplicadas, desalineación al animar y botas cortadas) en el avatar que **realmente se renderiza en la app**, conservando el kit de 31 piezas y el puerto `AvatarController` actual.

## Hallazgo importante

El `HaruAvatar.kt` de 7 capas `1376×768` vive solo en `avatar/avatar/kotlin_vtuber/src/` como kit de referencia. La app compila `HaruAvatar25D.kt` (lienzo `896×1200`, 31 piezas) y no existe `AvatarFrame.toAvatarSnapshot`. Por eso el parche literal pedido no afectaría la captura de la app.

## Approaches considerados

1. Parchear el kit 7 capas y añadir `AvatarSnapshot` allí. **Descartado**: no cambia el APK.
2. Trasladar los criterios anatómicos al renderer activo. **Elegido**.
3. Revertir la app al pipeline de 7 capas. **Descartado**: contradice la decisión previa de usar 31 piezas y reintroduce assets eliminados.

## Cambios concretos (aprobados en la conversación)

### `HaruAvatar25D.kt`

- Definir pivotes anatómicos derivados del lienzo maestro `896×1200`:
  - cuello/cabeza: `(0.51, 0.30)`;
  - cadera/torso: `(0.51, 0.58)`;
  - hombro del brazo de gesto (derecho de Haru, viewer-left en este asset): `(0.44, 0.36)`.
- Usar el pivote de cuello para **todo** el clúster de cabeza (rostro, ojos, párpados, cejas, boca, gafas, flequillo y mechones), en lugar de pivotes locales independientes. Así las facciones no se salen de la cuenca al rotar.
- Usar el pivote de cadera para el clúster torso/faldas y el de hombro para la cadena de brazo de gesto. Los codos, rodillas y muñecas conservan sus pivotes de segmento.
- En estado neutro (ángulos, mirada y voz en cero) todas las traslaciones/rotaciones decorativas quedan exactamente en `0f`. La respiración se mantiene.
- Limitar el parallax con `coerceIn`: cabeza/cabello frontal a `±4.dp` y cabello trasero a `∓2.dp`, convertidos a píxeles dentro del `Canvas`.
- Cambiar el escalado de `size.width / canvasWidth` a `min(width/canvasWidth, height/canvasHeight)` y centrar horizontalmente. El lienzo es alto (`896×1200`) y el viewport es `150×175`; escalar por ancho recortaba ~26 dp de las botas aunque el contenedor tuviera `clipToBounds()`.

### `HaruAvatarWidget.kt` y `HaruAvatarCornerWidget.kt`

- Default de `avatarTranslationY` de `0.dp` a `(-4).dp`, como pediste, para dejar margen extra bajo las botas. El menú radial sigue fuera del `clipToBounds()`.

### No se toca

- No hay capa `cuerpo` con brazos horneados: las 31 piezas dibujan cada mano una sola vez, así que no existe duplicación que enmascarar.
- Sin Material3, sin secretos, sin cambios en ViewModels ni en `AvatarController`.

## Verificación

- `python3 /tmp/opencode/check_avatar_fixes.py` → OK.
- `./gradlew :app:assembleDebug :app:testDebugUnitTest --no-daemon` → BUILD SUCCESSFUL.
- Revisión visual en reposo y al hablar: silueta idéntica al PNG original, sin manos extra, cabello alineado y botas completas.

## No objetivos

- No reintroducir las 7 capas `1376×768`.
- No modificar el kit de referencia `kotlin_vtuber`.
