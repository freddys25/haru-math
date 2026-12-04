# Arquitectura Multiplataforma — Haru Math

> Documento derivado de `docs/decisions/0001-multiplataforma-kmp-cmp.md`.
> Estado: aprobado. Implementación pendiente por fases.

## 1. Objetivo

Compartir el dominio, el estado y la interfaz entre Android y Web usando Kotlin Multiplatform y Compose Multiplatform, sin duplicar la lógica matemática y sin exponer claves de API en el navegador.

## 2. Módulos Objetivo

```
haru-math/
├─ shared/
│  ├─ commonMain/kotlin/com/haru/math/
│  │  ├─ domain/          currículo, matemáticas, tutor (contratos), laboratorio, progreso
│  │  ├─ presentation/    ViewModels y estado compartido
│  │  ├─ ui/              Compose común, tema, componentes, pantallas
│  │  └─ ports/           interfaces de plataforma
│  ├─ androidMain/kotlin/ actuals Android
│  ├─ wasmJsMain/kotlin/  actuals Web
│  └─ commonTest/kotlin/  pruebas de dominio y presentación
├─ androidApp/            Activity, manifiesto, iconos, firma
├─ webApp/                entry point Wasm, index.html, PWA, assets
├─ server/                BFF Ktor
└─ gradle/libs.versions.toml
```

## 3. Reglas de Dependencia

1. `commonMain` no puede importar `android.*`, `androidx.*` de Android, `java.*` ni APIs del navegador.
2. Toda capacidad de plataforma se declara como `expect` en `commonMain` y se implementa en `androidMain` y `wasmJsMain`.
3. `domain/` no depende de `presentation/` ni de `ui/`.
4. `presentation/` no depende de `ui/`.
5. Los clientes de red usan **Ktor Client** y `kotlinx.serialization`; prohibido `HttpURLConnection`.
6. El BFF es el único que conoce las claves de Gemini y ElevenLabs.

## 4. Puertos de Plataforma

| Puerto | Android (`androidMain`) | Web (`wasmJsMain`) |
| --- | --- | --- |
| `SecureStore` | `EncryptedSharedPreferences` + Keystore | WebCrypto + IndexedDB con sesión efímera |
| `CryptoRandom` | `SecureRandom` | `crypto.getRandomValues` |
| `PinHasher` | `java.security.MessageDigest` o librería KMP | WebCrypto `digest` / PBKDF2 |
| `TtsEngine` | `android.speech.tts.TextToSpeech` | Web Speech API `speechSynthesis` |
| `SpeechInput` | Vosk Android | Web Speech API `SpeechRecognition` con fallback a teclado |
| `AssetLocator` | APK assets | `fetch` sobre CDN |
| `AvatarHost` | WebView Cubism | iframe / Cubism Web SDK |
| `PlatformInfo` | `Build.VERSION`, `BuildConfig` | `navigator.userAgent`, build info |

## 5. BFF (Ktor)

Endpoints mínimos:

| Método | Ruta | Función |
| --- | --- | --- |
| `POST` | `/tutor` | Proxy pedagógico a Gemini; valida tamaño y contexto |
| `POST` | `/tts` | Proxy a ElevenLabs; devuelve audio |
| `GET` | `/health` | Estado del servicio |

Requisitos:

- Claves en variables de entorno del servidor.
- CORS restringido a los dominios de la app.
- Cuotas por IP y por sesión anónima.
- Límite de tamaño y timeout.
- Sin registro de datos del menor ni de claves.
- El BFF no calcula matemáticas ni recibe la respuesta correcta.

## 6. Persistencia

| Dato | Android | Web |
| --- | --- | --- |
| Claves de API | Cifradas en Keystore | Solo sesión del servidor; el cliente no las guarda |
| PIN | Hash con sal en almacenamiento cifrado | WebCrypto + IndexedDB, sesión efímera |
| Progreso | Almacenamiento local multiplataforma | IndexedDB |
| Modo QA | Memoria de proceso | Memoria de sesión |

La persistencia de progreso se implementará con una librería multiplataforma (DataStore KMP o SQLDelight) y deberá pasar por `@security_engineer`.

## 7. Fases

| Fase | Alcance | Responsable principal |
| --- | --- | --- |
| F0 | Línea base, build verde, ADR, actualización de Kotlin/CMP | `@devops_engineer`, `@qa_engineer` |
| F1 | Extraer `:shared` y `:androidApp`, purificar dominio | `@multiplatform_engineer` |
| F2 | Puertos y adaptadores, Ktor Client | `@multiplatform_engineer`, `@ai_voice_engineer` |
| F3 | UI compartida en `commonMain` | `@android_dev`, `@ui_ux_designer` |
| F4 | Target Wasm, APIs web, PWA, assets | `@web_dev` |
| F5 | BFF Ktor, cuotas, CORS | `@backend_bff_engineer` |
| F6 | Seguridad, accesibilidad, rendimiento | `@security_engineer`, `@qa_engineer` |
| F7 | CI matriz y despliegue | `@devops_engineer` |
| F8 | Gobernanza y documentación | `@orquestador`, `@technical_writer` |

## 8. Métricas de Éxito

- Cero imports de plataforma en `commonMain`.
- Cobertura de dominio en `commonTest` igual o superior a la actual.
- Paridad funcional Android/web en los 50 niveles.
- Primera carga web dentro de un presupuesto acordado (bundle + assets).
- Cero claves en el bundle web.
- Pipeline de CI en verde para Android, Wasm y servidor.

---

## 9. Línea Base Verificada (F0)

Fecha: 2026-12-03. Entorno: Windows, JDK 17 (Android Studio JBR), Android SDK 34.

Comando ejecutado:

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon --console=plain
```

Resultado: **FALLO** en `:app:compileDebugKotlin`. El repositorio no compila en su estado actual.

### Archivos con errores de compilación

| Archivo | Problema observado |
| --- | --- |
| `domain/math/ExerciseGenerator.kt` | Declaraciones duplicadas (`counting`, `sequence`, `labNumberLine`, `mutableRefOf`), pseudo-código (`private fun ShuffleBag(...)`, `mutableRefOf[T]`), referencias inexistentes (`Ref`, `random` fuera de ámbito) |
| `domain/curriculum/CurriculumRepository.kt` | `levelSpec` declarado más de una vez |
| `data/settings/ParentalSettingsStore.kt` | `seedFromBuildConfigIfEmpty` duplicado; referencias a propiedades inexistentes (`voiceMode`, `editor`, `geminiApiKey`) |
| `state/LessonViewModel.kt` | `import java.util.UUID` dentro de una función; import de `LessonScreenKt.countedIndices` que no existe |
| `state/OnboardingViewModel.kt` | Cuerpo truncado o desalineado: decenas de referencias sin resolver (`Log`, `avatar`, `curriculum`, `result`, `busy`) |
| `ui/screens/LessonScreen.kt` | Archivo truncado (sin cierre de llaves); usa `PedagogicalCoach`, `drawConfetti`, `ExerciseScreen` y métodos de ViewModel inexistentes |
| `ui/onboarding/OnboardingScreen.kt` | Imports rotos (`store`, `VoiceSettingsCard`), API de Compose inexistente o desactualizada |
| `graphics/ProceduralArtCanvas.kt`, `graphics/TracingCanvas.kt` | Declaraciones `DrawScope` duplicadas |
| `ui/avatar/AIAvatarController.kt` | `update` declarado más de una vez |

### Conclusión

El commit inicial `8904cf8` contiene código a medio editar: bloques duplicados, fragmentos sin cerrar y APIs que no existen en Compose. No es una regresión de esta revisión; es el estado del repositorio remoto.

**F0 no puede iniciar con este código.** La primera tarea es restaurar una línea base compilable desde una copia sana (respaldo local o reconstrucción dirigida), y solo entonces ejecutar la modularización F1.

### Criterio de salida de F0

1. `:app:testDebugUnitTest :app:assembleDebug` en verde.
2. Las 12 pruebas existentes se ejecutan y pasan.
3. El APK de debug se instala y completa el recorrido N1-N50 sin bloqueos.
4. Se registra en este documento la versión y el origen de los archivos restaurados.
