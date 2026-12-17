# Arquitectura del Sistema — Haru Math

## 1. Identificación y Propósito

Haru Math es una aplicación Android (`:app`) respaldada por un núcleo compartido Kotlin Multiplatform (`:shared`), junto con los módulos objetivo web (`:webApp`) y BFF (`:server`). Combina un currículo de 50 niveles, un motor matemático local determinista, un tutor conversacional (Gemini) que solo aporta pedagogía y un avatar 2.5D con motor procedural de respaldo.

> **Arquitectura objetivo:** migración completa a Kotlin Multiplatform + Compose Multiplatform (Android + Web/Wasm) con BFF en Ktor. Ver `docs/decisions/0001-multiplataforma-kmp-cmp.md`, `docs/decisions/0002-actualizacion-kmp-cmp-ktor.md` y `.antigravity/multiplataforma.md`.

**Restricciones estructurales:**

1. **Sin Google Play Services.** El APK por defecto no arrastra GMS. Las dependencias opcionales (ML Kit Digital Ink, TFLite) se activan por bandera de Gradle.
2. **El cálculo es local.** Gemini nunca recibe ni produce la respuesta correcta.
3. **El dominio es portable.** `shared/commonMain/kotlin/com/haru/math/domain/` es Kotlin puro; no importa `android.*`, `androidx.*` de Android, `java.*`, `data/`, `ui/`, `graphics/` ni `state/`.
4. **Control modular.** `:app` consume `project(":shared")`; no se crean módulos Gradle nuevos ni se duplican archivos de `domain/` en `:app` sin ticket de arquitectura aprobado.

---

## 2. Topología de Capas

```mermaid
flowchart TD
    subgraph Presentacion["Presentación (ui/)"]
        Screens["Screens y navegación (HaruMathApp, LessonScreen, LevelMapScreen)"]
        Components["Componentes (Duolingo3DButton, TopStatusBar)"]
        AvatarUI["Avatar (HaruAvatarCornerWidget, PaperdollAvatar)"]
    end
    subgraph Estado["Estado (state/)"]
        VM["ViewModels (Exercise, Lab, Lesson, Map, Onboarding)"]
        DI["AppContainer (Composition Root manual)"]
        VCC["VoiceConversationController"]
    end
    subgraph Dominio["Dominio (domain/)"]
        Curriculum["curriculum/ (50 niveles)"]
        Math["math/ (generación y evaluación)"]
        Tutor["tutor/ (prompt y contratos)"]
        Lab["lab/ (narración)"]
        Progress["progress/ (avance)"]
    end
    subgraph Datos["Datos (data/)"]
        Gemini["tutor/GeminiTutorClient"]
        Voice["voice/ (Vosk, ElevenLabs, TTS nativo)"]
        Settings["settings/ParentalSettingsStore"]
        Security["security/CryptoBox"]
        AvatarData["avatar/ (descubrimiento y Cubism)"]
    end
    subgraph Graficos["Gráficos (graphics/)"]
        Ink["StrokeRecognizer, DigitRecognizer, InkRecognizers"]
        Canvas["ProceduralArtCanvas, TracingCanvas"]
        Engine["avatar/AvatarEngine, AvatarFrameMapper"]
    end

    Screens --> VM
    Components --> VM
    AvatarUI --> VM
    VM --> DI
    VM --> Dominio
    VM --> Graficos
    DI --> Datos
    DI --> Dominio
    Datos --> Dominio
    Graficos --> Dominio
```

**Regla de dependencias:** `ui -> state -> domain`; `data -> domain`; `graphics -> domain`. Nunca al revés. `domain/` no importa `data/`, `ui/`, `graphics/` ni `android.*`.

---

## 3. Módulos y Responsabilidades

| Paquete | Responsabilidad | Archivos representativos |
| --- | --- | --- |
| `shared/.../domain/curriculum` | Catálogo de 5 unidades x 10 nodos, contrato `LevelSpec`, estados de acceso y modo QA | `CurriculumModels.kt`, `CurriculumRepository.kt`, `CurriculumSpeechCatalog.kt` |
| `shared/.../domain/math` | Generación determinista por nivel, evaluación, diagnóstico de errores, números en palabras | `ExerciseGenerator.kt`, `MathEvaluationEngine.kt`, `MathModels.kt`, `NumberWords.kt` |
| `shared/.../domain/tutor` | Contratos de tutor, voz y avatar; construcción del prompt pedagógico y filtro anti-spoiler | `HaruPromptBuilder.kt`, `TutorModels.kt`, `TutorReplyGuard.kt`, `VoicePorts.kt` |
| `shared/.../domain/lab` | Narración local del laboratorio por unidad | `LabNarrator.kt` |
| `shared/.../domain/progress` | Avance del menor (implementación en memoria, sin dependencia de UI) | `ProgressRepository.kt` |
| `shared/.../domain/security` | Hash de PIN con sal y SHA-256 portable | `PinHasher.kt`, `Sha256.kt` |
| `shared/.../domain/ports` | Contratos `expect/actual` multiplataforma | `SecureStore.kt`, `CryptoRandom.kt`, `AssetLocator.kt`, `TtsEngine.kt`, `SpeechInput.kt`, `AvatarHost.kt`, `PlatformInfo.kt` |
| `state` | ViewModels, contenedor de dependencias, orquestación de voz | `AppContainer.kt`, `*ViewModel.kt`, `VoiceConversationController.kt` |
| `data/tutor` | Cliente HTTP de Gemini | `GeminiTutorClient.kt` |
| `data/voice` | TTS nativo, ElevenLabs, Vosk, selección y fallback | `VoiceManager.kt`, `VoskVoiceListener.kt`, `ElevenLabsTtsClient.kt` |
| `data/settings` | Preferencias cifradas, PIN, onboarding, bandera QA | `ParentalSettingsStore.kt` |
| `data/security` | Cifrado AES-GCM con Android Keystore | `CryptoBox.kt` |
| `data/avatar` | Descubrimiento de assets, host Live2D/Cubism | `AvatarAssetDiscovery.kt`, `CubismAvatarHost.kt` |
| `graphics` | Reconocimiento de trazos, pizarra, arte procedural | `TracingCanvas.kt`, `ProceduralArtCanvas.kt`, `InkRecognizer.kt` |
| `graphics/avatar` | Motor procedural del avatar y mapeo de frames | `AvatarEngine.kt`, `AvatarFrameMapper.kt` |
| `ui` | Navegación, pantallas, componentes, tema, avatar visual | `HaruMathApp.kt`, `ui/screens/`, `ui/map/`, `ui/components/` |
| `debug` | Puentes y receptores de prueba en dispositivo | `DebugTestBridge.kt`, `DebugTestReceiver.kt` |

---

## 4. Flujo de Datos de una Lección

```
LevelMapScreen
  -> MapViewModel (estado de nodos: LOCKED / AVAILABLE / COMPLETED / AVAILABLE_QA)
  -> LessonScreen (consigna pedagógica del nivel)
  -> ExerciseViewModel
       -> CurriculumRepository.levelSpec(levelId)
       -> ExerciseGenerator.generate(spec, attempt)      [determinista]
       -> MathEvaluationEngine.evaluate(exercise, answer)
       -> HaruPromptBuilder.build(context)               [solo pedagogía]
            -> GeminiTutorClient (red, opcional)
       -> VoiceManager (TTS nativo o ElevenLabs, fallback silencioso)
       -> AvatarController / AvatarEngine (emoción y lip-sync)
  -> ProgressRepository.markComplete(nodeId)
```

**Puntos invariantes:**

- La respuesta correcta se calcula en `ExerciseGenerator`/`MathEvaluationEngine`; nunca viaja a Gemini.
- Si falla la red, la cuota o la clave, la lección sigue funcionando con TTS nativo y pedagogía local.
- El modo QA (`isDeveloperUnlockEnabled`) es estado de proceso: no se persiste y no altera `ProgressRepository`.

---

## 5. Estrategia de Persistencia

| Dato | Almacenamiento | Cifrado |
| --- | --- | --- |
| Claves de API (Gemini, ElevenLabs) | `EncryptedSharedPreferences` | AES256-GCM / AES256-SIV con Android Keystore |
| PIN parental | `EncryptedSharedPreferences` | SHA-256 con sal (`PinHasher`) |
| Onboarding (nombre, edad) | `EncryptedSharedPreferences` | AES256-GCM |
| Progreso de niveles | `InMemoryProgressRepository` | No persistido (se pierde al reiniciar) |
| Modo QA | `MutableStateFlow` en memoria | No persistido |

**Deuda conocida:** el progreso no sobrevive al cierre de la app. Cualquier persistencia nueva debe pasar por `@security_engineer` y mantener el formato cifrado.

---

## 6. Integraciones Externas

| Integración | Tipo | Activación | Fallback |
| --- | --- | --- | --- |
| Gemini | HTTP REST | Clave configurada en onboarding o `local.properties` | Pedagogía local / silencio |
| ElevenLabs | HTTP REST | Modo "Voz Neuronal" + clave + Voice ID | TTS nativo en español |
| Vosk | Motor local (AAR) | Permiso `RECORD_AUDIO` concedido | Entrada por voz desactivada |
| ML Kit Digital Ink | AAR opcional | `-PenableMlKitInk=true` | `TemplateInkRecognizer` |
| TFLite | AAR opcional | `-PenableTfliteInk=true` | `TemplateInkRecognizer` |
| Live2D/Cubism | Assets + WebView | `*.model3.json` y runtime presentes | Rig PNG 2.5D / Canvas procedural |

---

## 7. Build y Variantes

- **Debug:** incluye receptores de prueba exportados (`DebugTestReceiver`, `DebugAvatarReceiver`) protegidos por el permiso de firma `com.haru.math.permission.DEBUG_AVATAR`. No distribuir.
- **Release:** filtra ABIs a `arm64-v8a` y `armeabi-v7a` mediante `abiFilters` dentro de `buildTypes.release`; no usa `splits` y mantiene un único APK (`androidApp-release.apk`). La firma depende del keystore de release; `isMinifyEnabled = false` sigue siendo deuda pendiente.
- **Assets del avatar:** se versionan en `androidApp/src/main/assets/avatar/`. La tarea `syncHaruAvatar` fue retirada; ya no hay copia automática desde `haru avatar/`.

---

## 8. Riesgos Arquitectónicos Vigentes

1. Receptores de debug `exported="true"` en el manifiesto, sin restricción de build. Deben quedar solo en `debug` o protegerse con permiso.
2. Progreso en memoria: no hay continuidad entre sesiones.
3. `release` sin ofuscación ni firma configurada en el repositorio.
4. Acoplamiento de la UI al `AppContainer` manual; cualquier sustitución de dependencias en pruebas requiere disciplina.
5. El avatar Live2D depende de un runtime Cubism que no está versionado en el repositorio.
