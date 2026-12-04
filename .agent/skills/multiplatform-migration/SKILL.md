---
name: multiplatform-migration
description: Metodología para migrar Haru Math de un módulo Android único a Kotlin Multiplatform con Compose Multiplatform (Android + Web/Wasm), incluyendo source sets, expect/actual, Gradle y detección de fugas de plataforma.
---

# Metodología de Migración Multiplataforma — Haru Math

## 1. Principios

1. `commonMain` es portable: sin `android.*`, `androidx.*` de Android, `java.*` ni APIs del navegador.
2. Toda capacidad de plataforma se declara como `expect` y se implementa en `androidMain` y `wasmJsMain`.
3. El dominio se migra primero y se prueba en `commonTest`.
4. La UI se migra después; no se duplica por plataforma salvo el host de entrada.
5. Ninguna fase avanza sin la matriz de compilación en verde.

## 2. Estructura Objetivo

```
shared/
  src/commonMain/kotlin/com/haru/math/{domain,presentation,ui,ports}
  src/androidMain/kotlin/com/haru/math/...
  src/wasmJsMain/kotlin/com/haru/math/...
  src/commonTest/kotlin/com/haru/math/...
androidApp/
webApp/
server/
```

## 3. Procedimiento de Migración

1. Crear `:shared` y mover `domain/` a `commonMain`.
2. Ejecutar `:shared:compileKotlinMetadata` y corregir imports de plataforma.
3. Mover pruebas de dominio a `commonTest`.
4. Convertir APIs de plataforma en puertos `expect/actual`.
5. Mover ViewModels y UI a `commonMain`; dejar en `androidApp` solo el host.
6. Añadir el target `wasmJs` y `webApp`.
7. Verificar paridad funcional y de pruebas.

## 4. Puertos Obligatorios

`SecureStore`, `CryptoRandom`, `PinHasher`, `TtsEngine`, `SpeechInput`, `AssetLocator`, `AvatarHost`, `PlatformInfo`, `HttpClient`.

## 5. Detección de Fugas

```bash
# Imports prohibidos en commonMain
grep -RIn --include=*.kt -E "^import (android|androidx\.(?!compose)|java\.)" shared/src/commonMain || true

# Dependencias duplicadas o específicas mal ubicadas
./gradlew :shared:dependencies
```

## 6. Reglas de Gradle

- Version catalog único en `gradle/libs.versions.toml`.
- `androidTarget` con JDK 17 y `compileSdk 34`.
- `wasmJs` con `binaries.executable()`.
- Sin dependencias que arrastren Google Play Services.
- Cambios de versión de Kotlin/AGP/CMP requieren ADR.

## 7. Verificación

```bash
./gradlew :shared:allTests :androidApp:assembleDebug :webApp:compileKotlinWasmJs
```

## 8. Criterios de Salida

- Cero imports de plataforma en `commonMain`.
- `commonTest` en verde.
- Android con paridad funcional.
- Wasm compila y arranca.
- Documentación y ADR actualizados.
