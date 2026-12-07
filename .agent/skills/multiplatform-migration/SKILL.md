---
name: multiplatform-migration
description: Metodologia para migrar Haru Math a Kotlin Multiplatform y Compose Multiplatform (Android + Web/Wasm), incluyendo source sets, expect/actual, Gradle y deteccion de fugas de plataforma.
---

# Metodologia de Migracion Multiplataforma — Haru Math

## 1. Principios

1. `commonMain` es portable: sin `android.*`, `androidx.*` de Android, `java.*` ni APIs del navegador.
2. Toda capacidad de plataforma se declara como `expect` y se implementa en `androidMain` y `wasmJsMain`.
3. El dominio se migra primero y se prueba en `commonTest`.
4. La UI se migra despues; no se duplica por plataforma salvo el host de entrada.
5. Ninguna fase avanza sin la matriz de compilacion en verde y sin ADR cuando cambie una version mayor.

## 2. Estructura Actual y Objetivo

```text
shared/
  commonMain/kotlin/com/haru/math/domain/...
  androidMain/kotlin/com/haru/math/...
  wasmJsMain/kotlin/com/haru/math/...
  commonTest/kotlin/com/haru/math/...
  wasmJsTest/kotlin/com/haru/math/...
app/ (futuro androidApp/ tras extraer UI a commonMain en F3)
webApp/
server/
```

## 3. Procedimiento de Migracion

1. Mantener una sola fuente de verdad en `:shared` (`commonMain`); `:app` consume `project(":shared")`.
2. Ejecutar `:shared:allTests` y confirmar cero imports de plataforma en `commonMain`.
3. Completar puertos `expect/actual`: `SecureStore`, `CryptoRandom`, `PinHasher`, `TtsEngine`, `SpeechInput`, `AssetLocator`, `AvatarHost`, `PlatformInfo`.
4. Tras aprobar ADR-0002 (Kotlin 2.x + Compose Multiplatform + Ktor 3.x), mover presentacion y UI a `commonMain` (F3) y conectar Ktor Client multiplataforma (F2).
5. Verificar paridad funcional y de pruebas entre Android y Web.

## 4. Deteccion de Fugas

```bash
# Imports prohibidos en commonMain
grep -RIn --include=*.kt -E "^import (android|androidx\.(?!compose)|java\.)" shared/commonMain || true
```

## 5. Verificacion y Entregable

```bash
./gradlew :shared:allTests :app:testDebugUnitTest :app:assembleDebug :webApp:compileKotlinWasmJs :server:test --no-daemon --console=plain
```

Al finalizar cualquier orden usando esta skill, emite el **Informe de conocimiento** obligatorio definido en `.antigravity/skills.md` seccion 5, sin emojis.
