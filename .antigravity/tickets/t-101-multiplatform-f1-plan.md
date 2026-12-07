# Ticket T-101: Planificación de Extracción de Dominio a Shared (Fase F1)

## Contexto y Objetivo
El objetivo de la fase F1 es extraer los componentes puros del dominio (`ExerciseGenerator.kt`, `MathEvaluationEngine.kt`, `PinHasher.kt`) desde el módulo `:app` hacia el módulo multiplatform `:shared` en `shared/commonMain/kotlin/com/haru/math/domain/...`, manteniendo el rigor determinista y la pureza de `commonMain` (sin dependencias de plataforma ni GMS).

## Análisis Técnico y Diagnóstico
1. **Configuración de Gradle actual:** 
   - El archivo `shared/build.gradle.kts` necesita los plugins y bloques KMP correctos (`kotlin("multiplatform")` y los source sets `commonMain`, `androidMain`, `wasmJsMain`).
   - El archivo `settings.gradle.kts` ya incluye `:shared`, pero el proyecto se compilaba temporalmente sin él para mantener la línea base verde F0.
2. **Archivos a extraer:**
   - `ExerciseGenerator.kt`: Puro Kotlin, usa `kotlin.random.Random`. Cero dependencias de plataforma. Va directo a `shared/commonMain/kotlin/com/haru/math/domain/math/`.
   - `MathEvaluationEngine.kt`: Puro Kotlin, usa clases de dominio. Cero dependencias de plataforma. Va directo a `shared/commonMain/kotlin/com/haru/math/domain/math/`.
   - `PinHasher.kt`: Usa `java.security.MessageDigest` y `java.security.SecureRandom`. Requiere declarar `expect object PinHasher` en `commonMain` y sus respectivos `actual` en `androidMain` y `wasmJsMain`, o extraer el algoritmo de hash a puro Kotlin si es posible, manteniendo la compatibilidad con hashes existentes.

## WBS y Asignación de Tareas
- **Tarea 1 (`@multiplatform_engineer`):** Corregir `shared/build.gradle.kts` con la configuración KMP válida para Android y Wasm JS.
- **Tarea 2 (`@multiplatform_engineer`):** Crear la estructura de directorios en `shared/commonMain/kotlin/com/haru/math/domain/math/` y `shared/commonMain/kotlin/com/haru/math/domain/security/`.
- **Tarea 3 (`@multiplatform_engineer`):** Mover `ExerciseGenerator.kt` y `MathEvaluationEngine.kt` a `shared/commonMain/...` ajustando sus paquetes.
- **Tarea 4 (`@multiplatform_engineer`):** Refactorizar `PinHasher.kt` usando `expect/actual` (o abstracción de digest/random) para cumplir la regla de oro: `commonMain` no importa `java.security`.
- **Tarea 5 (`@qa_engineer`):** Ejecutar y verificar la compilación del módulo compartido y la app:
  ```bash
  ./gradlew :shared:compileKotlin
  ./gradlew :app:compileDebugKotlin
  ./gradlew :app:testDebugUnitTest
  ```
- **Tarea 6 (`@security_engineer`):** Auditar que no se filtren claves ni APIs restringidas en `commonMain`.

## Criterios de Aceptación (Definition of Done)
1. `:shared:compileKotlin` compila sin errores.
2. `:app:compileDebugKotlin` y `:app:testDebugUnitTest` completan con éxito (mismo número de pruebas unitarias en verde).
3. Cero imports de `android.*`, `androidx.*`, `java.*` en `shared/commonMain`.
4. Semilla determinista `seedOf(levelNumber, attempt)` preservada exactamente.
5. Cero emojis en código, comentarios y documentación.
