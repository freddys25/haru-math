# Cierre de certificacion P0 de compilacion (F3)

- Fecha: 2026-12-10
- Rol: `@qa_engineer`
- Alcance: certificacion de la correccion del P0 de compilacion reportado por `@multiplatform_engineer`
  (`LessonScreen.kt` y `ExerciseScreen.kt` portados a `shared/commonMain` sobre `ExercisePresenter` /
  `ExerciseUiState` / `PedagogicalHighlightView`, eliminacion del duplicado
  `androidApp/src/main/java/com/haru/math/ui/screens/LessonScreen.kt`, ajuste de
  `androidApp/src/main/java/com/haru/math/ui/HaruMathApp.kt` y
  `androidApp/src/main/java/com/haru/math/state/ExerciseViewModel.kt`).
- Restriccion respetada: no se modifico codigo de produccion, build ni pruebas. Las unicas escrituras
  fueron este reporte y logs temporales de captura, eliminados al terminar.

## 1. Snapshot del repositorio

| Dato | Valor |
| --- | --- |
| Rama | `main` |
| HEAD al iniciar la certificacion | `9f08cd4 chore(qa): eliminar reportes diagnostico de raiz` |
| HEAD al cerrar la certificacion | `2fbbd85 refactor(ui): mover lesson screen a shared y usar presenter` |
| Cambios del ticket en HEAD | `androidApp/.../state/ExerciseViewModel.kt` (+7/-7), `androidApp/.../ui/HaruMathApp.kt` (+11/-11), `shared/.../ui/screens/ExerciseScreen.kt` (nuevo, 222 lineas), `shared/.../ui/screens/LessonScreen.kt` (renombrado y reescrito, 150 lineas), eliminacion de `androidApp/.../ui/screens/LessonScreen.kt` |
| Archivo sin seguimiento detectado | `shared/wasmJsMain/kotlin/com/haru/math/domain/ports/Uint8Array.kt` (ver hallazgo OBS-01) |

Nota: el commit `2fbbd85` lo creo `@multiplatform_engineer` durante la ventana de verificacion; la matriz
se ejecuto dos veces antes de ese commit y una vez despues, sin diferencias de resultado.

## 2. Comandos ejecutados

Matriz obligatoria (regla 2 del mandato de QA):

```powershell
.\gradlew.bat :shared:allTests :androidApp:assembleDebug :webApp:compileKotlinWasmJs :server:test --no-daemon --console=plain
```

Ejecuciones complementarias (no sustituyen a la matriz; solo refuerzan evidencia):

```powershell
# Cobertura Android del host (responsabilidad de QA, ausente de la matriz del mandato)
.\gradlew.bat :androidApp:testDebugUnitTest --no-daemon --console=plain

# Reejecucion forzada de la matriz completa y de compilaciones concretas
.\gradlew.bat :shared:allTests :androidApp:testDebugUnitTest :androidApp:assembleDebug :webApp:compileKotlinWasmJs :server:test --no-daemon --console=plain
.\gradlew.bat :shared:compileKotlinWasmJs --rerun --no-daemon --console=plain
.\gradlew.bat :shared:compileDebugKotlinAndroid --rerun-tasks --no-daemon --console=plain
.\gradlew.bat :androidApp:compileDebugKotlin --rerun --no-daemon --console=plain
```

Antes de la reejecucion forzada se eliminaron solo los directorios de resultados de prueba
(`shared/build/test-results`, `server/build/test-results`, `androidApp/build/test-results`), para
garantizar que los conteos provienen de una ejecucion real y no de artefactos en cache.

Nota sobre `:shared:compileKotlinAndroid`: esa tarea no existe (nombre ambiguo). El target Android de
`:shared` se verifico con `:shared:compileDebugKotlinAndroid`, forzada con `--rerun-tasks`.

Todos los comandos se lanzaron con captura de `$LASTEXITCODE`.

## 3. Resultado de la matriz por target

| Target | Resultado | Codigo de salida Gradle | Evidencia literal |
| --- | --- | --- | --- |
| `:shared:allTests` | PASS | 0 | `> Task :shared:testDebugUnitTest`, `> Task :shared:testReleaseUnitTest`, `> Task :shared:wasmJsBrowserTest`, `> Task :shared:allTests` |
| `:androidApp:assembleDebug` | PASS | 0 | `> Task :androidApp:assembleDebug`, `> Task :androidApp:packageDebug` |
| `:webApp:compileKotlinWasmJs` | PASS | 0 | `> Task :webApp:compileKotlinWasmJs` |
| `:server:test` | PASS | 0 | `> Task :server:test` |
| Complementaria `:androidApp:testDebugUnitTest` | PASS | 0 | `> Task :androidApp:testDebugUnitTest` |

Salida literal de las tres ejecuciones de la matriz:

```text
# Ejecucion 1 (arbol previo al commit, tareas de prueba ejecutadas de verdad)
> Task :shared:testDebugUnitTest
> Task :shared:testReleaseUnitTest
> Task :shared:wasmJsBrowserTest
> Task :shared:allTests
> Task :webApp:compileKotlinWasmJs
> Task :server:test
BUILD SUCCESSFUL in 3m 11s
115 actionable tasks: 36 executed, 79 up-to-date

# Ejecucion 2 (confirmacion de codigo de salida)
> Task :shared:allTests UP-TO-DATE
> Task :androidApp:assembleDebug UP-TO-DATE
> Task :webApp:compileKotlinWasmJs UP-TO-DATE
> Task :server:test UP-TO-DATE
BUILD SUCCESSFUL in 23s
115 actionable tasks: 1 executed, 114 up-to-date
GRADLE_EXIT_CODE=0

# Ejecucion 3 (limpia, tras vaciar test-results y con el commit ya aplicado)
> Task :shared:testDebugUnitTest
> Task :shared:testReleaseUnitTest
> Task :shared:wasmJsBrowserTest
> Task :shared:allTests
> Task :androidApp:testDebugUnitTest
> Task :androidApp:assembleDebug UP-TO-DATE
> Task :webApp:compileKotlinWasmJs UP-TO-DATE
> Task :server:test
BUILD SUCCESSFUL in 46s
121 actionable tasks: 8 executed, 113 up-to-date
GRADLE_EXIT_CODE=0
```

Compilaciones forzadas (evidencia de que el codigo actual, no una cache previa, es el que compila):

```text
> Task :shared:compileKotlinWasmJs
BUILD SUCCESSFUL in 29s
GRADLE_EXIT_CODE=0

> Task :shared:compileDebugKotlinAndroid
BUILD SUCCESSFUL in 30s
6 actionable tasks: 6 executed
GRADLE_EXIT_CODE=0

> Task :androidApp:compileDebugKotlin
BUILD SUCCESSFUL in 34s
GRADLE_EXIT_CODE=0
```

Tras recompilar `:shared` de forma forzada, `:androidApp:assembleDebug` volvio a evaluarse y quedo
`UP-TO-DATE` con el APK sin cambios de bytes, lo que confirma que la salida de compilacion es
determinista y que el APK certificado corresponde al codigo actual.

## 4. Conteos literales de pruebas

Fuente: XML de resultados bajo `shared/build/test-results/*/TEST-*.xml`,
`androidApp/build/test-results/testDebugUnitTest/TEST-*.xml` y `server/build/test-results/test/TEST-*.xml`,
leidos despues de la ejecucion limpia (marcas de tiempo 2026-12-10 23:58:15 a 23:58:35).

| Grupo | Suites | Tests | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: | ---: |
| `shared:testDebugUnitTest` | 7 | 56 | 0 | 0 | 0 |
| `shared:testReleaseUnitTest` | 7 | 56 | 0 | 0 | 0 |
| `shared:wasmJsBrowserTest` | 9 | 65 | 0 | 0 | 0 |
| `androidApp:testDebugUnitTest` | 15 | 87 | 0 | 0 | 0 |
| `server:test` | 3 | 11 | 0 | 0 | 0 |
| **TOTAL** | **41** | **275** | **0** | **0** | **0** |

- `skipped = 0` en los cinco grupos. No existe ningun `@Ignore` ni `@Disabled` en
  `shared/commonTest`, `shared/wasmJsTest`, `androidApp/src/test` ni `server/src/test`
  (busqueda literal: sin coincidencias).
- El total coincide con la linea base registrada en `docs/qa/f3-consolidacion-verificacion.md`
  (41 suites / 275 tests / 0 fallos): no hay regresion ni perdida de cobertura por el cambio.
- Suites del target Wasm ejecutadas en navegador (`ChromeHeadless`): `BffClientTest`,
  `DomainParityCommonTest`, `ExerciseGeneratorTest`, `SecureStoreCryptoTest`,
  `VoicePortsNodeSafetyTest`, `PinHasherTest`, `Sha256Test`, `SocraticPromptTest`,
  `SpoilerDetectionTest`.
- Suites Android del host que cubren dominio y contrato pedagogico: `CurriculumRepositoryTest`,
  `CurriculumVerificationTest`, `CurriculumPedagogyTest`, `MathEvaluationEngineTest`,
  `HaruPromptBuilderTest`, `QaModeTest`, `HintSpoilerTest`,
  `TransversalSpoilerCertificationTest`, `TutorReplyGuardTest`, entre otras.

## 5. Verificacion independiente de imports en `shared/commonMain`

Universo: 64 archivos `.kt` bajo `shared/commonMain/kotlin`.

| Verificacion | Comando (patron) | Resultado |
| --- | --- | --- |
| Imports `com.haru.math.state` | `^\s*import\s+com\.haru\.math\.state` | 0 coincidencias |
| Texto `com.haru.math.state` en cualquier posicion dentro de `shared` | `com\.haru\.math\.state` | 0 coincidencias |
| Imports `android.*` | `^\s*import\s+android\.` | 0 coincidencias |
| Imports `java.*` / `javax.*` | `^\s*import\s+java(x)?\.` | 0 coincidencias |
| Uso literal de `android.` / `java.` / `javax.` en cualquier posicion | `\bandroid\.\|\bjava\.\|\bjavax\.` | 4 coincidencias, todas dentro de comentarios KDoc, ninguna en codigo |
| Imports `androidx.*` que no sean `androidx.compose.*` | `^\s*import\s+androidx\.(?!compose\.)` | 0 coincidencias |
| Imports `androidx.compose.*` (permitidos, Compose Multiplatform) | `^\s*import\s+androidx\.compose\.` | 333 coincidencias |
| Paquete `state` dentro de `shared` (`commonMain`/`androidMain`/`wasmJsMain`) | directorio `state` | no existe |
| Dependencia de `domain` hacia capas superiores | `^\s*import\s+com\.haru\.math\.(ui\|graphics\|data\|state\|presentation)\.` en `shared/commonMain/.../domain` | 0 coincidencias |
| Dependencias GMS / `play-services` en Gradle | `play-services\|com\.google\.android\.gms` | 0 coincidencias |

Coincidencias de texto en comentarios (no son codigo, se listan para trazabilidad):

```text
shared/commonMain/kotlin/com/haru/math/domain/tutor/TutorModels.kt:23: comentario sobre la UI Android
shared/commonMain/kotlin/com/haru/math/graphics/InkRecognizer.kt:44: comentario sobre reflexion en JVM/Android
shared/commonMain/kotlin/com/haru/math/presentation/DebugLogger.kt:5: comentario sobre android.util.Log
shared/commonMain/kotlin/com/haru/math/ui/screens/LessonScreen.kt:209: comentario sobre PedagogicalCoach del host Android
```

`com.haru.math.state` sigue existiendo, pero solo en `:androidApp`
(`AppContainer`, `ExerciseViewModel`, `OnboardingViewModel`, `LabViewModel`, `AvatarControllerImpl`,
`SyntheticEnvelope`). Eso es correcto: la capa de estado del host no se filtro a `commonMain`.

Prueba indirecta adicional: el target `wasmJs` no resuelve `java.*` ni `android.*`. Que
`:shared:compileKotlinWasmJs` compile en verde es evidencia de que `commonMain` es portable.

## 6. Verificacion funcional del cambio

- `shared/commonMain/kotlin/com/haru/math/ui/screens/LessonScreen.kt` declara
  `fun LessonScreen(... presenter: ExercisePresenter ... state: ExerciseUiState ...)` y usa
  `PedagogicalHighlightView`; no importa nada de `com.haru.math.state`.
- `shared/commonMain/kotlin/com/haru/math/ui/screens/ExerciseScreen.kt` consume `ExercisePresenter` y
  Material3, sin dependencias de plataforma.
- `androidApp/src/main/java/com/haru/math/ui/HaruMathApp.kt` importa
  `com.haru.math.ui.screens.LessonScreen` (ahora provisto por `:shared`) y lo invoca en
  `is Screen.Exercise -> LessonScreen(...)`.
- El duplicado `androidApp/src/main/java/com/haru/math/ui/screens/LessonScreen.kt` ya no existe: el
  `git status` lo registra como renombrado hacia `:shared` y no queda ninguna referencia huerfana al
  archivo eliminado.
- `androidApp/src/main/java/com/haru/math/state/ExerciseViewModel.kt` adapta `ExercisePresenter` y
  `ExerciseUiState` de `com.haru.math.presentation`.

## 7. Hallazgos y observaciones (sin bloqueo de compilacion)

| ID | Severidad | Hallazgo | Evidencia | Accion recomendada |
| --- | --- | --- | --- | --- |
| OBS-01 | P3 (higiene, no bloquea) | `shared/wasmJsMain/kotlin/com/haru/math/domain/ports/Uint8Array.kt` esta sin seguimiento en Git, no declara `package` (queda en paquete raiz) y duplica `external class Uint8Array` y `convertToByteArray()` ya declarados en `AssetLocator.kt`. Ningun codigo lo referencia: es codigo muerto que no entra en el paquete `com.haru.math.domain.ports`. | `git status --short` lo lista como `??`; `git ls-files shared/wasmJsMain` no lo incluye; el archivo no tiene linea `package`; `convertToByteArray` solo se usa en `AssetLocator.kt:62` | `@multiplatform_engineer`: eliminar el archivo huerfano o consolidarlo con `AssetLocator.kt` en un commit explicito. Riesgo latente: si alguien le agrega `package com.haru.math.domain.ports`, la compilacion fallara por redeclaracion |
| OBS-02 | P3 | Advertencia del compilador Compose sobre dependencias con plugin de Compose mas antiguo en target no-JVM; marca `CurriculumRepository`, `ExerciseGenerator`, `MathEvaluationEngine` y `HaruPromptBuilder` como `Unstable`. | `w: Some of the dependencies were build using an older version of the Compose compiler plugin ... the following classes are considered 'Unstable'` | `@multiplatform_engineer`: alinear versiones del plugin Compose en `gradle/libs.versions.toml`. No afecta correctitud, solo posibles recomposiciones |
| OBS-03 | P3 | Advertencia de webpack durante `:shared:wasmJsBrowserTest`. | `Critical dependency: the request of a dependency is an expression` | Informativa; las 65 pruebas Wasm pasan. Vigilar si aparece un fallo de carga de modulo |
| OBS-04 | P3 | En la primera ejecucion de `:androidApp:testDebugUnitTest` el daemon de Kotlin no pudo borrar `androidApp/build/kotlin/compileDebugUnitTestKotlin/cacheable/dirty-sources.txt` (archivo en uso por otro proceso) y Gradle cayo al modo sin daemon. La tarea termino en `BUILD SUCCESSFUL`. | `Caused by: java.nio.file.FileSystemException: ...dirty-sources.txt: El proceso no tiene acceso al archivo porque esta siendo utilizado por otro proceso` seguido de `Using fallback strategy: Compile without Kotlin daemon` | `@devops_engineer`: no lanzar dos invocaciones Gradle concurrentes en el mismo arbol. No es defecto de codigo |
| OBS-05 | Informativa | La matriz del mandato no incluye `:androidApp:testDebugUnitTest`; se ejecuto aparte para no perder la cobertura de dominio del host (87 pruebas). | Salida complementaria de Gradle y XML de resultados | `@orquestador`: decidir si la matriz F3 anade esa tarea de forma permanente |
| OBS-06 | Informativa | Advertencia de API deprecada `quadraticBezierTo` en `ProceduralArtCanvas.kt` y `ProceduralGraphics.kt`. | `w: ... 'fun quadraticBezierTo(...)' is deprecated. Use quadraticTo()` | `@graphics_engineer`: migrar a `quadraticTo` cuando toque ese archivo |

## 8. APK certificado

- Ruta: `androidApp/build/outputs/apk/debug/androidApp-debug.apk`
- Tamano: `62,270,081` bytes
- Marca de tiempo: `2026-12-10 23:47:51`
- Estado tras recompilar `:shared` de forma forzada: `:androidApp:assembleDebug` `UP-TO-DATE` y APK sin
  cambios de bytes.

## 9. Veredicto

**FAVORABLE.** La matriz de certificacion esta en verde de punta a punta, con codigo de salida Gradle 0 en
las tres ejecuciones, y sin fallos, errores ni pruebas omitidas. No queda ningun bloqueador residual de
compilacion:

- `:shared:allTests` PASS (23 suites, 177 tests: 56 debug Android + 56 release Android + 65 Wasm, 0 fallos).
- `:androidApp:assembleDebug` PASS.
- `:webApp:compileKotlinWasmJs` PASS.
- `:server:test` PASS (3 suites, 11 tests).
- Complementaria `:androidApp:testDebugUnitTest` PASS (15 suites, 87 tests).
- `shared/commonMain` sin imports de `com.haru.math.state`, `android.*` ni `java.*`.

Los hallazgos OBS-01 a OBS-06 son de higiene, advertencia o proceso; ninguno impide compilar, probar ni
empaquetar. La certificacion del P0 de compilacion queda cerrada.

## 10. Reproduccion minima

```powershell
.\gradlew.bat :shared:allTests :androidApp:testDebugUnitTest :androidApp:assembleDebug :webApp:compileKotlinWasmJs :server:test --no-daemon --console=plain
```

Criterio de aceptacion: `BUILD SUCCESSFUL`, `$LASTEXITCODE = 0`, 41 suites / 275 tests / 0 fallos / 0
omitidos.

## Informe de conocimiento

- Skill: `repository-deep-analysis` + `web-platform`
- Agente que la invoca: `@qa_engineer`
- Fase: F3 (cierre del P0 de compilacion)
- Fecha: 2026-12-10 (ejecucion), cierre 2026-12-11
- Motivo: certificar de forma independiente que la correccion del P0 de compilacion mantiene la matriz
  completa en verde y que `shared/commonMain` sigue libre de plataforma y de `state`.

### Fuentes consultadas

- `AGENTS.md`: mandatos de verificacion obligatoria, cero emojis y prohibicion de modificar produccion para forzar pruebas.
- `.antigravity/architecture.md`: regla de dependencias `ui -> state -> domain` y prohibicion de `android.*`/`java.*` en `commonMain`.
- `.antigravity/conventions.md`: determinismo, pruebas y comando de verificacion.
- `.antigravity/multiplataforma.md`: layout de source sets (`shared`, `androidApp`, `webApp`, `server`) y reglas de capas.
- `.antigravity/skills.md`: matriz de permisos y plantilla del informe de conocimiento.
- `.antigravity/agents/qa_engineer.md`: jurisdiccion, matriz de certificacion y formato de reporte.
- `shared/build.gradle.kts`: layout heredado (`commonMain/kotlin`), targets `androidTarget` y `wasmJs` con `useChromeHeadless()`.
- `settings.gradle.kts`: modulos `:androidApp`, `:shared`, `:webApp`, `:server`.
- `docs/qa/f3-consolidacion-verificacion.md`: linea base 41 suites / 275 tests / 0 fallos.
- `androidApp/build/test-results/**/TEST-*.xml`, `shared/build/test-results/**/TEST-*.xml`, `server/build/test-results/test/TEST-*.xml`: conteos literales.

### Hechos verificados

1. `:shared:allTests :androidApp:assembleDebug :webApp:compileKotlinWasmJs :server:test` termina en
   `BUILD SUCCESSFUL` con codigo de salida 0 en tres ejecuciones (3m 11s con 36 tareas ejecutadas,
   23s, y 46s con los resultados de prueba vaciados previamente).
2. Conteo literal global: 41 suites, 275 tests, 0 failures, 0 errors, 0 skipped.
3. `shared/commonMain` (64 archivos `.kt`) no contiene imports `com.haru.math.state`, `android.*`,
   `java.*`, `javax.*` ni `androidx.*` fuera de `androidx.compose.*`.
4. `com.haru.math.state` solo aparece en `:androidApp`; no existe paquete `state` dentro de `shared`.
5. `shared/commonMain/.../domain` no importa `ui`, `graphics`, `data`, `state` ni `presentation`.
6. No hay `@Ignore`, `@Disabled` ni dependencias `play-services`/`com.google.android.gms`.
7. `:shared:compileDebugKotlinAndroid` y `:shared:compileKotlinWasmJs` recompilados de forma forzada
   (`--rerun-tasks` / `--rerun`) terminan en verde, por lo que el verde no depende de cache.
8. APK `androidApp/build/outputs/apk/debug/androidApp-debug.apk`, 62,270,081 bytes, sin cambios tras
   recompilar `:shared`.
9. `shared/wasmJsMain/kotlin/com/haru/math/domain/ports/Uint8Array.kt` esta sin seguimiento, sin
   declaracion `package` y duplica declaraciones de `AssetLocator.kt` (codigo muerto, OBS-01).

### Supuestos y dudas

1. La matriz del mandato no incluye `:androidApp:testDebugUnitTest`; se ejecuto como evidencia
   complementaria por responsabilidad de rol. No se asume que forme parte de la matriz F3 oficial.
2. La tarea `:shared:compileKotlinAndroid` no existe en este build; se asume que la intencion era
   `:shared:compileDebugKotlinAndroid`, verificada por separado.
3. No se ejecuto QA en dispositivo ni en navegador interactivo (fuera del alcance de este ticket de
   compilacion). `wasmJsBrowserTest` corre en `ChromeHeadless`, no sustituye el recorrido manual N1-N50.

### Decision

Se certifica el cierre del P0 de compilacion en estado FAVORABLE: matriz en verde, sin fallos ni pruebas
omitidas, `commonMain` portable y sin `state`, y cambio correctamente cableado entre `:shared` y
`:androidApp`. Los hallazgos restantes son de higiene y se delegan sin bloquear.

### Orden emitida

```text
@multiplatform_engineer: resolver OBS-01 antes del siguiente cierre de fase.

1. Revisar shared/wasmJsMain/kotlin/com/haru/math/domain/ports/Uint8Array.kt (sin seguimiento en Git,
   sin declaracion package, duplica external class Uint8Array y convertToByteArray ya presentes en
   shared/wasmJsMain/kotlin/com/haru/math/domain/ports/AssetLocator.kt).
2. Eliminar el archivo huerfano o consolidar ambas declaraciones en AssetLocator.kt con un unico
   paquete com.haru.math.domain.ports, y agregar el resultado al control de versiones.
3. Verificar con:
   .\gradlew.bat :shared:allTests :shared:compileKotlinWasmJs :androidApp:assembleDebug :webApp:compileKotlinWasmJs :server:test --no-daemon --console=plain
4. No modificar pruebas ni relajar la matriz. Si el conteo de suites o tests cambia, notificar a
   @qa_engineer antes de commitear.

Criterio de aceptacion: BUILD SUCCESSFUL, exit code 0, 41 suites / 275 tests / 0 fallos / 0 omitidos,
y git status sin archivos .kt de produccion sin seguimiento.
```

### Riesgos

- OBS-01 (archivo huerfano en paquete raiz): si se le agrega `package com.haru.math.domain.ports`,
  la compilacion Wasm fallara por redeclaracion. Mitigacion: eliminarlo o consolidarlo.
- OBS-02 (plugin Compose desalineado en no-JVM): riesgo de recomposiciones innecesarias en Wasm. No
  afecta correctitud; mitigar alineando versiones.
- OBS-04 (bloqueo de archivo del daemon Kotlin): solo ocurre con invocaciones Gradle concurrentes;
  puede producir fallos espurios en CI. Mitigacion: serializar builds.
- Cobertura de dispositivo y navegador real no ejercitada en este ticket; el riesgo funcional de UI
  queda cubierto por `androidApp:testDebugUnitTest` y por el recorrido manual pendiente de F4.

### Verificacion

- Comando: `.\gradlew.bat :shared:allTests :androidApp:testDebugUnitTest :androidApp:assembleDebug :webApp:compileKotlinWasmJs :server:test --no-daemon --console=plain`
- Criterio de aceptacion: `BUILD SUCCESSFUL`, `$LASTEXITCODE = 0`, 41 suites, 275 tests, 0 fallos,
  0 errores, 0 omitidos, y 0 imports de `com.haru.math.state` / `android.*` / `java.*` en
  `shared/commonMain`.

### Siguiente paso

`@multiplatform_engineer` cierra OBS-01; `@devops_engineer` decide si incorpora
`:androidApp:testDebugUnitTest` a la matriz oficial (OBS-05); `@qa_engineer` retoma en F4 con QA de
navegador interactivo y el recorrido N1-N50 en dispositivos.

## Adenda de cierre

- Fecha de adenda: 2026-12-11.
- Matriz oficial: se incorpora `:androidApp:testDebugUnitTest` (87 tests) como tarea complementaria obligatoria de certificacion Android host, segun OBS-05. Este ajuste no modifica los resultados ya registrados en las secciones anteriores.
- Seguridad: `@security_engineer` emitio dictamen APROBADO CON OBSERVACIONES con veto de publicacion hasta resolver S-01, S-02 y S-03. Backlog y evidencia en [../security/auditoria-f3-backlog.md](../security/auditoria-f3-backlog.md).
- Veredicto QA: no cambia. El resultado FAVORABLE de compilacion/certificacion F3 se mantiene; la adenda solo agrega trazabilidad de cobertura y condicionantes de seguridad para publicacion.
