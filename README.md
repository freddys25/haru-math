# Haru Math

App Android nativa (Kotlin + Jetpack Compose) de matemáticas infantil. Sin Google Play Services.

- `minSdk 26`, `targetSdk 34`, Kotlin 2.0.21, AGP 8.5.2, AndroidX Compose 1.6.8,
  Compose Multiplatform 1.7.1 para `:shared` y `:webApp`.
- La pizarra es 100 % procedural en Canvas. El avatar usa las piezas reales de Haru
  (rig PNG 2.5D) y mantiene un motor procedural propio a 60 FPS como fallback.
- Núcleo matemático local y determinista; Gemini solo genera pedagogía (nunca calcula).

## Estado actual
Proyecto con línea base KMP consolidada (F1 a F3). Módulo `:shared` como núcleo Multiplatform, `:androidApp` como host Android, `:webApp` con primer corte visual Compose Multiplatform (pantalla raiz que consume `MapViewModel` y se monta con `ComposeViewport`) y `:server` BFF Ktor. Compilación, pruebas unitarias y render en navegador en verde. La UI completa y la PWA se rigen por ADR-0002.

Nota: El servidor MCP stitch está bloqueado por errores de autenticación (401 Unauthorized). Todas las referencias a herramientas `stitch_*` han sido removidas. El flujo de trabajo de diseño UI se delega a `@ui_ux_designer` para que trabaje directamente con los archivos de `shared/commonMain/ui/` y `webApp/src/`.

## Módulos Gradle

| Módulo | Responsabilidad |
| --- | --- |
| `:shared` | Núcleo KMP: dominio (currículo, matemáticas, tutor, laboratorio, progreso), puertos `expect/actual`, `commonMain`/`androidMain`/`wasmJsMain`/`commonTest` |
| `:androidApp` | App Android nativa; consume `project(":shared")`; Activity, manifiesto, iconos, firma |
| `:webApp` | Target Wasm/JS; entry point Compose Multiplatform, APIs del navegador, PWA |
| `:server` | BFF Ktor: endpoints `/tutor`, `/tts`, `/health`; custodia de claves, cuotas, CORS, validación. `POST /tutor` responde el contrato socrático `{emocion_avatar, texto_voz, accion_ui, nivel_pista}` |

## Dominio (en `:shared/commonMain`)

| Paquete | Responsabilidad |
| --- | --- |
| `domain/curriculum` | 5 unidades × 10 nodos = 50 niveles (8 lecciones + laboratorio + cofre por unidad) |
| `domain/math` | Generación de ejercicios, desglose y diagnóstico de errores |
| `domain/tutor` | PromptBuilder, contratos de tutor/voz/avatar y modelos |
| `domain/lab` | Narración local del laboratorio |
| `domain/progress` | Avance del menor (en memoria, por migrar a DataStore KMP / SQLDelight) |
| `domain/security` | Hash de PIN con sal y SHA-256 portable |
| `domain/ports` | Contratos `expect/actual`: `SecureStore`, `CryptoRandom`, `PinHasher`, `AssetLocator`, `TtsEngine`, `SpeechInput`, `AvatarHost`, `PlatformInfo` |

## Compilación y verificación

```bash
# Matriz actual (:shared + :androidApp + :webApp + :server)
./gradlew :shared:testDebugUnitTest :androidApp:testDebugUnitTest :server:test :webApp:compileKotlinWasmJs --console=plain
# Ensamblado de variantes Android
./gradlew :androidApp:assembleDebug :androidApp:assembleRelease --console=plain
```

APK debug: `androidApp/build/outputs/apk/debug/androidApp-debug.apk` (62.773.968 bytes, 59,87 MiB).
APK release: `androidApp/build/outputs/apk/release/androidApp-release.apk` (21.296.950 bytes, 20,31 MiB; sin firmar si no hay keystore local).

## Despliegue Web (Wasm + PWA)
- El target web se compila con `:webApp:compileKotlinWasmJs`.
- Servidor de desarrollo: `:webApp:wasmJsBrowserDevelopmentRun` (puerto 8080).
- Se requiere configuración de BFF para peticiones externas.
- Content-Security-Policy estricta configurada en `index.html`: `default-src 'self'; script-src 'self' 'wasm-unsafe-eval'; style-src 'self'; img-src 'self' data:; font-src 'self'; connect-src 'self' http://localhost:8080;`.
- Soporte PWA mediante `manifest.json` con icons 192x192 y 512x512.
- Manejo de duplicados en recursos: `DuplicatesStrategy.EXCLUDE` configurado en `webApp/build.gradle.kts` para evitar conflictos con `index.html`.

## Verificación completa (matriz de calidad)

```bash
# Matriz completa (shared + androidApp + web + server)
./gradlew :shared:testDebugUnitTest :androidApp:testDebugUnitTest :androidApp:assembleDebug :androidApp:assembleRelease :webApp:compileKotlinWasmJs :server:test --console=plain
```

Todos los checks pasan:
- `:shared:testDebugUnitTest` - Tests de dominio y commonTest - OK
- `:androidApp:testDebugUnitTest` - Tests unitarios Android - OK
- `:androidApp:assembleDebug` - APK debug 59,87 MiB - OK
- `:androidApp:assembleRelease` - APK release 20,31 MiB (sin firmar localmente) - OK
- `:webApp:compileKotlinWasmJs` - Compilación Wasm - OK
- `:server:test` - Tests del BFF Ktor - OK
- `:webApp:wasmJsBrowserDevelopmentRun` - Servidor de desarrollo en localhost:8080 - OK

## Arquitectura del Servidor BFF (Ktor) y Gestión de Ciclo de Vida del HttpClient

El servidor backend (módulo `:server`) actúa como un BFF (Backend for Frontend) que custodia las claves de API sensibles (Gemini y ElevenLabs) y aplica control de tasas (Rate Limiting) y sanitización de prompts para prevenir inyecciones.

### Patrón de Reutilización del HttpClient

Para evitar el agotamiento de sockets y excepciones por cliente cerrado (`IllegalStateException`), Ktor `HttpClient` se instancia una única vez a nivel de aplicación como un singleton compartido (`sharedHttpClient` en `Routing.kt`) y persiste durante todo el ciclo de vida de la aplicación.

- **Regla estricta:** Nunca invocar `.close()` en instancias de `HttpClient` dentro de manejadores de peticiones individuales o bloques `finally` de endpoints.
- **Pruebas de regresión:** El módulo incluye pruebas en `TutorTtsRoutingTest.kt` que verifican peticiones consecutivas múltiples a los endpoints protegidos (`/tutor`, `/tts`) y de salud (`/health`) sin fallos por clientes cerrados.

## Configuración en la app

El primer arranque pide la clave de Gemini (`https://aistudio.google.com/app/apikey`), ofrece la
tarjeta **Voz de Haru (Opcional)** y permite un PIN de 4 dígitos. La misma tarjeta aparece en los
ajustes protegidos por PIN. Puedes elegir entre **Voz del Sistema (Gratis)** y **Voz Neuronal
ElevenLabs** (enlace directo a `https://elevenlabs.io/app/settings/api-keys`, campo `xi-api-key`
con permiso **Text to Speech** habilitado y Voice ID de tu biblioteca, con
`JBFqnCBsd6RMkjVDRZzb` por defecto). El modelo
`eleven_flash_v2_5` se aplica automáticamente en la petición; no es un Voice ID. Las instalaciones
que guardaron el modelo como Voice ID se migran al valor válido al arrancar. «Escuchar Prueba de
Voz» mueve el lip-sync del avatar. Si falta la clave, falla la red o se agota la cuota, `VoiceManager` cae silenciosamente
al TTS nativo en español, modulando pitch y speechRate según `[EMOCION:...]`. Las claves se cifran
con AES-GCM y Android Keystore; el PIN se guarda como SHA-256 con sal.

## Integraciones opcionales

- **Live2D:** añade `*.model3.json`, `*.moc3` y los scripts del runtime Cubism en
  `androidApp/src/main/assets/avatar/`. El detector los carga como avatar principal; si falla, se usa el rig PNG.
- **Vosk:** `com.alphacephei:vosk-android:0.3.47` ya está incluido (sin GMS).
  `VoskVoiceListener` descomprime `vosk-model-small-es-0.42` en
  `context.filesDir/vosk-model-es` con `StorageService.unpack` si está en assets, o lo descarga
  en `Dispatchers.IO` desde `warmUp()` en el arranque. Captura PCM 16-bit mono a 16 kHz solo tras tocar el micrófono radial o
  cuando Haru termina de preguntar; nunca mientras TTS/ElevenLabs habla. Cierra a los 1.5 s de
  silencio, envía el `text` de Vosk junto al contexto matemático a Gemini y muestra el estado de
  escucha en el avatar. Si se deniega `RECORD_AUDIO`, solo se desactiva la voz.
- **ML Kit Digital Ink / TFLite:** desactivados por defecto para no arrastrar Google Play
  Services. Se activan con `-PenableMlKitInk=true` o `-PenableTfliteInk=true`; la fábrica
  `InkRecognizers` usa reflexión y cae a `TemplateInkRecognizer` si el adapter no está presente.

## Capa visual gamificada y mapa completo

- `ui/components/Duolingo3DButton.kt`: botón canónico con 24.dp de esquina, sombra inferior
  sólida de 5.dp y hundimiento elástico (`spring`). `HaruButton` es un alias retrocompatible.
- `ui/components/TopStatusBar.kt`: llama y racha procedurales, estrellas, regreso y engranaje
  de ajustes. El acceso a la configuración pasa por `ParentalSettingsDialog`, que pide PIN si
  existe y muestra el mismo `ParentalSettingsScreen` del onboarding.
- `ui/map/LevelMapScreen.kt`: `LazyColumn` con cinco banners, guía rápida por unidad y camino
  sinuoso de nodos de 76.dp con relieve 3D. `LOCKED` usa `#E5E5E5`, `CURRENT` el color de la
  unidad con anillo pulsante y etiqueta «¡EMPEZAR!», y `COMPLETED` dorado con corona.
- `ui/screens/LessonScreen.kt`: envoltorio de `ExerciseScreen` con la consigna pedagógica literal
  de los 50 niveles: conteo, decenas, sumas, restas, negativos, tablas, división y fracciones.
- Paleta exacta: verde `#58CC02`, azul `#1CB0F6`, naranja `#FF9600`, amarillo `#FFC800`,
  coral `#FF4B4B`, púrpura `#CE82FF`, azul profundo `#2B70C9`, fondo `#F7F9FA`.
- `HaruEmotion` incluye `celebracion_nivel` para el cierre de nivel/cofre.

## Anexo: assets del avatar 2.5D

Los assets del avatar se versionan directamente en `androidApp/src/main/assets/avatar/`.
La tarea `syncHaruAvatar` fue retirada; ya no hay copia automática desde `haru avatar/`.
Los nombres con espacio se normalizan (`text 1.png` → `text_1.png`) para aapt2.

Orden de selección en `HaruAvatarCornerWidget` (145 × 165.dp, esquina inferior derecha):

1. `.model3.json` + runtime Cubism disponible → WebView Live2D (`CubismAvatarHost`).
2. Piezas en `avatar/piezas_rig/` → `PaperdollAvatar`, animado con los mismos parámetros
   de `AvatarFrame` (respiración, mirada, parpadeo, cejas y lip-sync).
3. Si no hay assets utilizables o falla el modelo → Canvas procedural de emergencia.

Estado actual del paquete: 111 piezas PNG están dentro del APK. No hay `.model3.json`
ni `.moc3` en la carpeta de origen, por lo que hoy se usa la ruta 2; la ruta 1 se activa
automáticamente en cuanto se añaden el modelo y el runtime.

Ver `docs/superpowers/specs/2026-11-26-haru-math-bloque-1-design.md` para el diseño acordado.
