# Registro de restauración F1 - Haru Math

- Fecha: 2026-12-07
- Responsable: `@technical_writer`
- Commit base: corresponde al cierre de `T-F1-04` (etiqueta local `f1-linea-base`)

## 1. Contexto de la consolidación

La fase F1 extrajo el módulo `:shared` como núcleo Kotlin Multiplatform y eliminó las copias duplicadas de `domain/` que residían en `:app`. Se establecieron los source sets `commonMain`, `androidMain`, `wasmJsMain` y `commonTest` en `:shared`, y se verificó que `:app` consume `project(":shared")` sin duplicación de dominio. Los módulos `:webApp` y `:server` compilan y ejecutan sus pruebas unitarias base.

## 2. Inventario de consolidación y reparaciones

### 2.1 Módulo `:shared` (nuevo / consolidado)
- Estructura de source sets creada:
  - `commonMain/kotlin/com/haru/math/domain/` — currículo, matemáticas, tutor (contratos), laboratorio, progreso, puertos de plataforma
  - `commonMain/kotlin/com/haru/math/domain/ports/` — `SecureStore`, `CryptoRandom`, `PinHasher`, `AssetLocator`, `TtsEngine`, `SpeechInput`, `AvatarHost`, `PlatformInfo` (expect/actual)
  - `androidMain/kotlin/.../domain/ports/` — implementaciones Android (Keystore, Vosk, TTS nativo, assets APK)
  - `wasmJsMain/kotlin/.../domain/ports/` — implementaciones Web (WebCrypto, IndexedDB, Web Speech API, fetch/CDN)
  - `commonTest/kotlin/` — pruebas de dominio determinista (`ExerciseGeneratorTest`, `Sha256Test`, `DomainParityCommonTest`, `PinHasherTest`)
  - `wasmJsTest/kotlin/` — pruebas Wasm de puertos criptográficos
- `shared/build.gradle.kts` configurado con `kotlin("multiplatform")`, `androidTarget`, `wasmJs { nodejs() }`, serialización y corrutinas.
- Dominio purificado: cero importaciones de `android.*`, `androidx.*`, `java.*`, `data/`, `ui/`, `graphics/` ni `state/` en `commonMain`.

### 2.2 Módulo `:app` (consumidor de `:shared`)
- Eliminadas las copias duplicadas de `domain/` (17 archivos borrados, visibles en `git status` como `deleted`).
- `app/build.gradle.kts` actualizado para depender de `project(":shared")`.
- `ExerciseViewModel`, `OnboardingViewModel` y demás ViewModels adaptados a los contratos de `shared`.
- `ParentalSettingsStore.kt` y `GeminiTutorClient.kt` ajustados (sin romper contratos de dominio).

### 2.3 Módulo `:webApp` (target Wasm)
- `webApp/build.gradle.kts` con plugin `kotlin("wasmJs")` y dependencia `project(":shared")`.
- Entry point Wasm básico y cliente de red (`WebClient.kt`, `Network.kt`) usando `fetch` nativo como puente temporal hacia F2 (Ktor Client compartido).

### 2.4 Módulo `:server` (BFF Ktor)
- Endpoints `/tutor`, `/tts`, `/health` implementados.
- Custodia de claves en variables de entorno, CORS restringido, cuotas por IP/sesión, validación de esquemas, observabilidad sin PII.
- Pruebas `HealthEndpointTest` y `TutorTtsRoutingTest` en verde.

### 2.5 Gobernanza y setup OpenCode
- `.opencode/`, `.agent/skills/`, `.antigravity/skills/` actualizados con 5 skills disponibles: `api-gateway`, `devops-infrastructure`, `multiplatform-migration`, `repository-deep-analysis`, `web-platform`.
- `AGENTS.md` actualizado con regla de informe de conocimiento obligatorio (sección 5) y roles `@software_architect` y `@systems_analyst` de solo lectura.
- `.antigravity/multiplataforma.md` sección 10 actualizada reflejando estado parcial verificado de F1.

## 3. Verificación y enlaces

- Certificación QA de F1: `docs/qa/f1-linea-base.md` (conteos reales de pruebas y build certificados en `T-F1-01`).
- Etiqueta local de cierre: `f1-linea-base` (creada al finalizar `T-F1-04`; no se inventa hash ni commit futuro en este registro).
- ADR de actualización de stack: `docs/decisions/0002-actualizacion-kmp-cmp-ktor.md` permanece en `Estado: propuesto` a la espera de ratificación del usuario antes de F2/F3.

## 4. Estado de la línea base F1

La línea base F1 consolida `:shared` como único dueño del dominio, elimina duplicación en `:app`, y deja `:webApp` y `:server` compilando con pruebas base. Próxima fase F2 requiere ratificar ADR-0002 y migrar a Kotlin 2.x / Compose Multiplatform / Ktor 3.x.