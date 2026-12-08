# ADR-0002: Actualización a Kotlin 2.x, Compose Multiplatform y Ktor 3.x para F2 y F3

- Fecha: 2026-12-07
- Estado: aprobado (2026-12-08, aprobación explícita del propietario del proyecto)
- Decisores: propietario del proyecto, `@orquestador`, `@multiplatform_engineer`

## Contexto

La línea base multiplataforma actual usa las versiones definidas en `gradle/libs.versions.toml` y `build.gradle.kts`:

- Kotlin `1.9.24`
- Android Gradle Plugin (AGP) `8.5.2`
- Jetpack Compose `1.6.8` con `kotlinCompilerExtensionVersion = "1.5.14"` solo en `:app`
- Ktor `2.3.12`
- `kotlinx-serialization` `1.6.3`
- `kotlinx-coroutines` `1.8.1`

Con estas versiones:

1. `:shared` compila dominio y puertos base para `androidTarget` y `wasmJs`, y `:app` consume `project(":shared")`.
2. Ktor Client `2.3.12` **no** publica artefactos `wasmJs` utilizables desde `commonMain`/`wasmJsMain` sin incompatibilidades de plataforma.
3. AGP `8.5.2` supera el máximo probado por el plugin Kotlin Multiplatform `1.9.24` (aviso `Maximum tested Android Gradle Plugin version: 8.2`), y Jetpack Compose `1.6.8` está acoplado exclusivamente a `:app`.
4. Para ejecutar **F2** (cliente HTTP compartido con BFF en Ktor), **F3** (mover ViewModels y UI Compose a `:shared/commonMain` creando `:androidApp`) y **F4** (UI Compose completa en `:webApp` `wasmJs`), se necesita un salto coordinado de cadena de herramientas.

## Decisión Propuesta

Aprobar la actualización controlada del stack multiplataforma antes de iniciar F2/F3:

1. **Kotlin 2.0.21+** (o Kotlin `2.1.x` compatible con KMP + Wasm y plugin oficial `org.jetbrains.kotlin.plugin.compose`).
2. **Compose Multiplatform `1.7.x+`** en `:shared` (`commonMain`) y `:webApp` (`wasmJsMain`), retirando `kotlinCompilerExtensionVersion` de Android al migrar al plugin Compose Compiler integrado en Kotlin 2.
3. **Ktor `3.0.x+`** en cliente compartido (`:shared`) y servidor BFF (`:server`), habilitando `io.ktor:ktor-client-core`, `ktor-client-content-negotiation` y engines multiplataforma (Android/OkHttp y WasmJs/Js) desde `commonMain`.
4. **`kotlinx-serialization` `1.7.x+`** y **`kotlinx-coroutines` `1.9.x+`** alineados con Kotlin 2.x y `wasmJs`.
5. Mantener **Java 17** (`compileSdk = 34`, `minSdk = 26`) y la política de **cero Google Play Services por defecto**.

## Alternativas Consideradas

| Alternativa | Motivo de descarte |
| --- | --- |
| Seguir indefinidamente en Kotlin `1.9.24` + Ktor `2.3.12` | Bloquea Ktor Client en `wasmJs` y obliga a duplicar lógica HTTP y UI fuera de `:shared` |
| Implementar `fetch` manual en `wasmJsMain` sin compartir red ni UI | Sirve solo como puente temporal para F1; duplica UI completa si no se migra a Compose Multiplatform |
| Actualizar dependencias ad-hoc sin ADR | Viola la gobernanza del repositorio (`AGENTS.md`) y aumenta el riesgo de incompatibilidad entre AGP, Kotlin Wasm y Compose |

## Consecuencias

### Positivas

- Cliente Ktor unificado en `:shared/commonMain` hacia `POST /tutor` y `POST /tts`.
- Habilita mover ViewModels y pantallas Compose (onboarding, mapa de 50 niveles, lección, laboratorio, avatar) a `:shared/commonMain` en F3 y reutilizarlas en `:webApp` en F4.
- Elimina la advertencia de compatibilidad AGP `8.5.2` vs Kotlin Gradle Plugin `1.9.24`.

### Riesgos y Mitigaciones

- **Riesgo de regresiones en Compose Android o pruebas unitarias:** ejecutar la matriz completa antes y después del salto (`:shared:allTests`, `:app:testDebugUnitTest` / `:androidApp:assembleDebug`, `:webApp:compileKotlinWasmJs`, `:server:test`).
- **Riesgo en interop Wasm:** adaptar las funciones JS/Promise a las APIs de Kotlin `2.x` (`ExperimentalWasmInterop`) y validar con `:shared:wasmJsTest` y navegador real.
- **Riesgo de recursos/fuentes/assets en CMP:** probar carga de sprites PNG y assets del avatar tanto en APK como en navegador Wasm antes de retirar código Android heredado.

## Plan de Implementación

1. Ratificar este ADR con aprobación del usuario (`Estado: aprobado`).
2. En **F2**, actualizar `gradle/libs.versions.toml` y `build.gradle.kts`, agregar clientes Ktor compartidos y probar contra MockEngine y BFF local.
3. En **F3**, extraer estado y pantallas a `:shared/commonMain` y consolidar `:androidApp`.
4. En **F4**, renderizar la aplicación Compose Multiplatform completa en `:webApp`.

## Verificación Requerida para Aprobar el Cambio

- `./gradlew :shared:allTests` en verde (`android` y `wasmJs`).
- `./gradlew :app:testDebugUnitTest :app:assembleDebug` (o `:androidApp:assembleDebug` tras F3) en verde.
- `./gradlew :webApp:compileKotlinWasmJs` en verde.
- `./gradlew :server:test` en verde.
- Dictamen explícito de `@qa_engineer` y `@security_engineer`.
