# Diseño: hooks QA debug y bucle en dispositivo real

Fecha: 2026-11-28
Estado: propuesto (pendiente de aprobación)

## Intento

Ejecutar en el Realme Note 50 (`192.168.100.103:35657`) una verificación autónoma de
los 50 niveles de Haru Math, el avatar 2.5D y la voz bidireccional, con parada y
reparación ante cualquier fallo.

## Hallazgos

- Dispositivo conectado y en estado `device`; package `com.haru.math`.
- Permiso `RECORD_AUDIO` concedido por ADB; Gemini, ElevenLabs y voice id configurados.
- `HaruMathApp` posee el estado de navegación; un receiver aislado no puede navegar.
- N9/N19/N29/N39/N49 y N10/N20/N30/N40/N50 ya se resuelven como `LessonScreen`
  con ids `.9`/`.10`, usando `ExerciseViewModel` y `ProceduralVisual`.
- `AvatarControllerImpl` expone `listening`, `emotion` y `mouthAmplitude`;
  `VoiceManager` expone `speaking`; `VoskVoiceListener` calienta el modelo en background.

## Goals

- `DebugTestReceiver` registrado dinámicamente solo con `BuildConfig.DEBUG == true`.
- Tres acciones ADB:
  - `com.harumath.DEBUG_OPEN_LEVEL --ei level <1..50>`
  - `com.harumath.DEBUG_SOLVE_CURRENT`
  - `com.harumath.DEBUG_TEST_AVATAR_VOICE --es mock_speech "..."`
- `DEBUG_SOLVE_CURRENT` usa `MathEvaluationEngine.evaluate`, aplica el avance real
  (`progress.markComplete`, emoción del avatar, siguiente exercise con su scaffold)
  y emite logs QA trazables.
- `DEBUG_TEST_AVATAR_VOICE` simula el toque, verifica `LISTENING`/`ANIMO_CURIOSO`,
  prueba Vosk, llama a Gemini con el texto inyectado, valida `[EMOCION:...]` y
  sin spoilers, reproduzca voz femenina y mida `mouthOpen`.
- Script de bucle con capturas `/tmp/haru_level_$N.png`, logcat filtrado,
  detención en el primer fallo y reanudación desde el nivel fallido.

## Non-goals / anti-goals

- No exponer estos comandos en el APK release.
- No falsificar el progreso: los niveles se marcan completados por el mismo camino
  que el botón “Comprobar”.
- No pedir a Gemini que resuelva los ejercicios; solo se usa para la prueba de voz.
- No ignorar fallos de red/modelo: se registran y rompen el bucle.

## Approaches

1. **Receiver dinámico DEBUG + `SharedFlow` (elegido)**: el receiver emite comandos;
   `HaruMathApp` los consume y llama a los view models/container. Release no registra
   nada y no cambia su comportamiento.
2. **Receiver en manifest**: sobrevive a app cerrada, pero requiere exponerlo y
   blindarlo también en release; más superficie de ataque.
3. **UiAutomator puro**: fiel al toque humano, pero demasiado frágil para 50 niveles;
   se mantiene solo para los taps físicos del avatar.

## Diseño

### 1. Puente y receiver

`debug/DebugTestBridge.kt`:

```kotlin
sealed interface DebugCommand {
  data class OpenLevel(val level: Int) : DebugCommand
  data object SolveCurrent : DebugCommand
  data class TestAvatarVoice(val speech: String) : DebugCommand
}
```

`SharedFlow<DebugCommand>` con buffer. `DebugTestReceiver.kt` convierte intents en
comandos, valida rango 1..50 y usa `ContextCompat.RECEIVER_EXPORTED` solo en DEBUG.
`MainActivity` registra/desregistra el receiver bajo `if (BuildConfig.DEBUG)`.

### 2. Navegación y resolución

`HaruMathApp` recoge el flow en un `LaunchedEffect`:

- `OpenLevel`: traduce `level -> LevelId.raw`, hace `load(raw)`, fija
  `screen = Screen.Exercise(raw)` y cierra ajustes. Logs:
  `QA_OPEN level=N id=X.Y scaffold=... exercises=...`.
- `SolveCurrent`: llama a `exerciseViewModel.debugSolveCurrent()`.

`ExerciseViewModel.debugSolveCurrent()`:

- Toma `exercise.expectedResult`, llama a `math.evaluate(exercise, answer)`.
- Si `correct`, incrementa `solvedInLesson`, marca `progress` al completar, fija
  emoción `EUFORIA`/`CELEBRACION_NIVEL` y genera el siguiente reto con su scaffold.
- Logs `QA_SOLVE`, `QA_COMPLETE` y `QA_UNLOCK next=N+1 state=AVAILABLE`.
- No llama a Gemini para que el bucle sea determinista.

### 3. Avatar y voz

`AppContainer.debugTestAvatarVoice(speech)`:

1. `avatar.setListening(true)`, emoción `ANIMO_CURIOSO` y log `QA_AVATAR_TAP`.
2. Smoke test Vosk: `speech.startListening()` + `stopAndTranscribe()` con timeout;
   log `QA_VOSK transcript=... note=...`.
3. `GeminiTutorClient.askDebug(context)` devuelve raw, réplica y latencia; valida
   etiqueta `[EMOCION:...]` y que la respuesta no contenga el resultado interno
   cuando `respuesta_aceptada=false`. Logs `QA_GEMINI`.
4. `voice.speak(...)` midiendo `mouthAmplitude` máximo y motor usado
   (`QA_TTS engine=... voice=... mouth_max=...`).
5. Interrupción: `voice.stop()`, `avatar.setListening(false)`, log
   `QA_VOICE_INTERRUPT state=IDLE`.

`VoiceManager` y `NativeTtsEngine` exponen el motor/voz seleccionada solo para logs QA.

### 4. Script y verificación

Script `scripts/qa_device_loop.sh`:

- `adb connect`, `adb devices`, `pm grant`, `./gradlew installDebug`, launch app.
- Para N=1..50: `logcat -c`, broadcast open, espera 1.5 s, screencap, escaneo de
  excepciones, repetir `DEBUG_SOLVE_CURRENT` según `exercises` del log `QA_OPEN`,
  verificar `QA_COMPLETE` y desbloqueo de N+1.
- En N1/N15/N27/N37/N47: tap físico en ~`(615,1480)` (720x1600, densidad 194),
  broadcast `DEBUG_TEST_AVATAR_VOICE`, verificar logs de Gemini/TTS/lip-sync e interrupción.
- Si falla: parar, guardar log y captura, corregir, reinstalar y reanudar desde N.

## Riesgos

- Gemini/Vosk dependen de red y modelo local; si fallan por causas externas se
  registrará el error exacto y no se maquillará el resultado.
- El tap físico puede caer fuera del avatar si cambia el layout; se ajustará desde
  la captura si hace falta.

## Criterio de aceptación

50/50 niveles con `QA_COMPLETE` y `QA_UNLOCK` válidos, 0 excepciones en logcat,
5 pruebas de avatar/voz con Gemini etiquetado sin spoilers, voz femenina confirmada y
`mouth_max > 0`, e interrupt limpio a `IDLE`.

## Verificación ejecutada (2026-11-28)
- `testDebugUnitTest`: BUILD SUCCESSFUL, 45 tests / 0 failures. `CurriculumVerificationTest` 7/7 (50 niveles, 5×(8 lecciones + LAB + cofre), 1.000 ejercicios).
- Dispositivo `192.168.100.103:35657`: `installDebug` OK, recorrido N1–N50 con `EXIT=0` y `ALL_50_OK`.
- 50 capturas `/tmp/haru_recheck_level_$N.png`; 5 LAB, 5 cofres, desbloqueo exacto N+1 y 0 errores filtrados por PID de la app.
- Voz/avatar en N1, N15, N27, N37, N47: Vosk OK, Gemini válido sin spoiler, ElevenLabs femenina con lip-sync > 0 e interrupción a IDLE.
