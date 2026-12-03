# Haru Avatar 2.5D (Kotlin / Jetpack Compose)

Avatar 2.5D controlable por IA usando las piezas PNG generadas. **No es Live2D `.moc3`**: es un rig por código (capas + transformaciones) pensado para que una IA lo controle en tiempo real.

## Contenido

- `assets/` — PNGs full-canvas (1376x768), mismas dimensiones para apilar capas.
- `src/AvatarState.kt` — `HaruAvatarController` con API para IA (`apply(...)`).
- `src/LipSync.kt` — `LipSyncProcessor` (PCM16 -> `mouthOpen` con RMS + EMA).
- `src/HaruAvatar.kt` — Composable `HaruAvatar` que renderiza y anima las capas.
- `src/ExampleUsage.kt` — ejemplo de integración.

## 1) Copiar assets al proyecto Android

Copia estos archivos a `app/src/main/res/drawable-nodpi/` (recomendado para evitar escalado automático):

- `assets/cuerpo_base.png` -> `drawable-nodpi/cuerpo_base.png`
- `assets/cabello_trasero.png` -> `drawable-nodpi/cabello_trasero.png`
- `assets/cabeza_rostro.png` -> `drawable-nodpi/cabeza_rostro.png`
- `assets/cabello_frontal.png` -> `drawable-nodpi/cabello_frontal.png`
- `assets/brazo_varita.png` -> `drawable-nodpi/brazo_varita.png`
- `assets/boca_abierta.png` -> `drawable-nodpi/boca_abierta.png`
- `assets/ojos_cerrados.png` -> `drawable-nodpi/ojos_cerrados.png`

## 2) Copiar código Kotlin

Copia los archivos de `src/` a tu paquete, por ejemplo:

`app/src/main/java/com/haru/avatar/`

Ajusta el `package` si usas otro.

## 3) Dependencias

Necesitas Jetpack Compose (UI/Foundation/Animation). En un proyecto Compose típico ya están; si no, incluye:

```kotlin
implementation(platform("androidx.compose:compose-bom:2024.10.01"))
implementation("androidx.compose.ui:ui")
implementation("androidx.compose.foundation:foundation")
implementation("androidx.compose.animation:animation")
implementation("androidx.compose.material3:material3")
```

## 4) Uso básico

```kotlin
val controller = remember { HaruAvatarController() }

HaruAvatar(
    painters = HaruAvatarPainters(
        cuerpoBase = painterResource(R.drawable.cuerpo_base),
        cabelloTrasero = painterResource(R.drawable.cabello_trasero),
        cabezaRostro = painterResource(R.drawable.cabeza_rostro),
        cabelloFrontal = painterResource(R.drawable.cabello_frontal),
        brazoVarita = painterResource(R.drawable.brazo_varita),
        bocaAbierta = painterResource(R.drawable.boca_abierta),
        ojosCerrados = painterResource(R.drawable.ojos_cerrados),
    ),
    controller = controller,
)
```

## 5) Control por IA / app

La IA puede enviar parámetros parciales:

```kotlin
controller.apply(
    mouthOpen = 0.7f,
    blink = 0f,
    headYaw = 5f,
    headPitch = -2f,
    armRaise = 0.3f,
    emotion = "happy",
)
```

## 6) Lip-sync con audio PCM16

```kotlin
val lipSync = LipSyncProcessor(smoothing = 0.35f, gain = 3.5f, noiseGate = 0.08f)

// Por cada buffer PCM16 little-endian
val mouth = lipSync.processPcm16Buffer(pcmBytes, bytesRead)
controller.setMouthOpen(mouth)
```

Si usas Android `Visualizer` o TTS nativo, calcula RMS desde el waveform y aplica el mismo EMA; luego llama `controller.setMouthOpen(...)`.

## 7) Ajustes recomendados

- **Pivotes**: los `TransformOrigin` en `HaruAvatar.kt` son aproximados; ajústalos a tu composición final.
- **Piezas**: las capas actuales son heurísticas. Para mejor resultado, reemplaza por piezas limpias desde Krita/PSD.
- **Parpadeo/boca**: ahora son overlays simples. Para mayor calidad, crea variantes reales (varios shapes de boca, párpados separados).
- **Auto comportamientos**: `autoBlink` y `autoBreath` vienen activos; si la IA controla todo, pásalos en `false`.

## Limitaciones

- No es formato Live2D (`.moc3/.model3.json`), no carga en VTube Studio.
- La separación de cabello/frente/atrás y brazo es heurística; requiere pulido artístico para producción.
- No incluye física real de cabello; se puede añadir con springs/senoides por capa.
