# Toque directo de Haru → voz bidireccional

## Intento

Que tocar a Haru en la esquina inferior derecha inicie/termine la conversación por voz, sin menú radial, con aro de escucha, interrupción inmediata y labios sincronizados. Además, corregir el kit de referencia de 7 capas usando los `getbbox()` reales.

## Hallazgos

- `cuerpo_base.png` ya contiene ambos brazos; `brazo_varita.png` duplica solo el izquierdo (`x=455–600`).
- Centros reales de `getbbox()` (sobre 1376×768): cuerpo `(702,496.5)`, brazo `(566,279.5)`, cabello trasero `(703.5,160)`, rostro `(711,130.5), cabello frontal (717.5,93), ojos (709,141.5), boca (701.5,201)`.
- La app ya tiene Vosk (16 kHz, corte por 1,5 s de silencio, eco-guard), Gemini con `TutorContext`, voz femenina nativa y lip-sync. Falta el cableado del toque.

## Approaches

1. **App + parche de referencia al kit** — elegido. Cambia la conducta del teléfono y deja el kit correcto como fuente.
2. Solo app — descartado: ignoraba la petición explícita sobre el kit.
3. Revertir la app a 7 capas — descartado: contradice el renderer de 31 piezas ya integrado.

## Cambios en la app

### `HaruAvatarWidget.kt` / `HaruAvatarCornerWidget.kt`

- Quitar `menuOpen`, `expansion` y los tres `RadialAction`.
- Nuevo parámetro único `onAvatarTapped: () -> Unit` y `interactionState: () -> HaruInteractionState` (`IDLE`/`LISTENING`/`SPEAKING`) y `micRmsLevel: () -> Float`.
- Toque sin `indication` (`clickable(interactionSource, null)`).
- `LISTENING`: aro pulsante esmeralda `#58CC02` / cielo `#1CB0F6` cuya escala sigue `micRmsLevel`; emoción `ANIMO_CURIOSO`.
- `SPEAKING`: halo cálido; boca alimentada por `VoiceManager` vía `avatarController`.
- Interrupción: en `SPEAKING`, `voice.stop()` + `mouthAmplitude=0f`.

### `HaruMathApp.kt`

- `rememberLauncherForActivityResult` sigue pidiendo `RECORD_AUDIO`, pero al aprobar llama a `startDirectVoice()` (sin pregunta hablada previa).
- Deriva el estado: `voice.speaking` → `SPEAKING`, `controller.listening` → `LISTENING`, si no `IDLE`.
- Pasa `micRmsLevel` desde un `MutableStateFlow<Float>` alimentado por `VoskVoiceListener.onLevel`.

### `ExerciseViewModel.kt`

- `startDirectVoice()`: `conversation.askOpenQuestion(context(""))` directamente; conserva `askVoiceQuestion()` como compatibilidad.

### `AppContainer.kt`

- Crear `micRms` flow e inyectar `onLevel` en `VoskVoiceListener`.

### Sin cambios

- `VoskVoiceListener` y `VoiceManager` ya cumplen el corte por silencio, eco-guard, ElevenLabs → TTS femenino y lip-sync; solo se les consume desde el nuevo flujo.

## Cambio en el kit de referencia

`avatar/avatar/kotlin_vtuber/src/HaruAvatar.kt`:

- Ocultar `brazo_varita` cuando `armRaise <= 0.05f`; cuando se active, rotarlo desde el hombro real `(566,279.5)` en vez del centro.
- `TransformOrigin` derivados de los centros `getbbox()` anteriores, no de `Center`.
- En reposo, traslaciones y rotaciones exactamente `0f`.

## Verificación

- `./gradlew :app:assembleDebug :app:testDebugUnitTest --no-daemon` → BUILD SUCCESSFUL.
- Prueba en teléfono: toque → aro verde/azul → 1,5 s de silencio → voz femenina con labios; segundo toque durante la respuesta → silencio inmediato.
- Instalación pendiente de `IP:PUERTO` de depuración inalámbrica.

## No objetivos

- No cambiar Gemini, Vosk ni el renderer 2.5D de 31 piezas.
- No añadir Material3 ni secretos.
