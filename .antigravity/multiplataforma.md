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

Fecha: 2026-12-04. Entorno: Windows, JDK 17 (Android Studio JBR), Android SDK 34.

Verificación realizada:

1. `:app:testDebugUnitTest :app:assembleDebug` en verde.
2. Resultados detallados y certificación por `@qa_engineer` registrados en `docs/qa/f0-linea-base.md`.

La fase F0 se considera completada. Ver `docs/restauracion/f0-registro.md` para el historial de reconstrucción de esta línea base.

## 10. Estado Parcial Verificado de F1 y Puente hacia F2/F3

- `:shared` ya expone `androidTarget` y `wasmJs`, aloja el dominio determinista y los puertos base (`SecureStore`, `CryptoRandom`, `PinHasher`, `AssetLocator`, `TtsEngine`, `SpeechInput`, `AvatarHost`, `PlatformInfo`) en `commonMain`.
- `:app` consume `project(":shared")` y elimina sus copias duplicadas de `domain/`.
- `:webApp` y `:server` compilan y ejecutan pruebas unitarias base en Gradle.
- El salto a UI compartida con Compose Multiplatform y cliente HTTP Ktor en `wasmJs` (`F2`/`F3`) requiere aprobar `docs/decisions/0002-actualizacion-kmp-cmp-ktor.md` (Kotlin 2.x + Compose Multiplatform + Ktor 3.x) y renombrar o delegar `:app` a `:androidApp` cuando la UI resida en `shared/commonMain`.
