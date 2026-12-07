# Certificacion QA - F1 Linea base reparada

- Fecha de ejecucion: 2026-12-07 13:40:28 a 13:43:06 (hora local, corrida forzada final)
- Fecha de reporte: 2026-12-07
- Rol: @qa_engineer
- Fase: F1 - consolidacion de dominio en `:shared` y matriz multiplataforma
- Ticket: T-F1-01 - Certificacion de la linea base F1 reparada
- Alcance: certificacion independiente de la matriz completa. No se modifico codigo de produccion ni archivos de prueba.

## 1. Entorno

| Componente | Valor |
| --- | --- |
| Sistema operativo | Microsoft Windows NT 10.0.26300.0 (Windows 11, amd64) |
| JDK | JetBrains s.r.o. OpenJDK 21.0.10+ (JBR de Android Studio), archivo `release`: `JAVA_VERSION="21.0.10"` |
| JAVA_HOME al inicio de la sesion | Vacio (no definido en el entorno de PowerShell) |
| JAVA_HOME usado | `C:\Program Files\Android\Android Studio\jbr` (exportado explicitamente en cada corrida) |
| ANDROID_HOME al inicio de la sesion | Vacio; el SDK se resolvio por `sdk.dir` de `local.properties` |
| ANDROID_HOME usado | `%LOCALAPPDATA%\Android\Sdk` (exportado en cada corrida) |
| Gradle wrapper | 8.7 (`gradle-8.7-bin.zip`) |
| Android Gradle Plugin | 8.5.2 |
| Kotlin | 1.9.24 |
| Compose | 1.6.8 |
| Node.js | v22.23.4 del sistema (`kotlin.js.nodejs.download=false`, `kotlin.js.yarn=false`) |
| SDK Platform instalado | android-34, android-36.1 |
| Build-Tools instalado | 34.0.0, 36.0.0, 36.1.0, 37.0.0 |
| minSdk / targetSdk / compileSdk | 26 / 34 / 34 |
| Modulos en la matriz | `:shared`, `:app`, `:webApp`, `:server` |

`local.properties` no esta versionado (`git ls-files local.properties` sin salida); solo declara `sdk.dir` y no se modifico.

## 2. Comando ejecutado

Comando exigido por el ticket, ejecutado literalmente desde la raiz del repositorio:

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :shared:allTests :app:testDebugUnitTest :app:assembleDebug :webApp:compileKotlinWasmJs :server:test --no-daemon --console=plain
```

Corridas realizadas:

| Corrida | Comando | Resultado | Duracion | Tareas |
| --- | --- | --- | --- | --- |
| A | Comando literal del ticket | BUILD SUCCESSFUL | 28 s | 114 tareas: 8 ejecutadas, 106 up-to-date |
| B | Comando literal + `--rerun-tasks` | BUILD SUCCESSFUL | 2 m 51 s | 114 tareas: 114 ejecutadas |
| C | Comando literal + `--rerun-tasks` (corrida oficial) | BUILD SUCCESSFUL | 2 m 38 s | 114 tareas: 114 ejecutadas |

Motivo de las corridas B y C: en la corrida A todas las tareas de prueba y `:app:assembleDebug` quedaron `UP-TO-DATE`, por lo que sus resultados XML procedian de una ejecucion anterior no certificada por este ticket. Para no certificar evidencia heredada, la matriz se reejecuto con `--rerun-tasks`, que obliga a recompilar y a volver a ejecutar todas las tareas sin borrar directorios ni alterar el arbol de trabajo. Los conteos oficiales de este informe provienen de la corrida C; la corrida B produjo conteos identicos.

## 3. Resultado de la matriz por tarea

| Tarea | Resultado | Detalle |
| --- | --- | --- |
| `:shared:testDebugUnitTest` | PASS | 4 suites, 15 tests, 0 fallos, 0 errores, 0 omitidos |
| `:shared:testReleaseUnitTest` | PASS | 4 suites, 15 tests, 0 fallos, 0 errores, 0 omitidos |
| `:shared:wasmJsNodeTest` | PASS | 5 suites, 19 tests, 0 fallos, 0 errores, 0 omitidos |
| `:shared:wasmJsTest` | PASS | agregador de `wasmJsNodeTest` |
| `:shared:allTests` | PASS | agrega debug, release y wasmJs |
| `:app:testDebugUnitTest` | PASS | 15 suites, 86 tests, 0 fallos, 0 errores, 0 omitidos |
| `:app:assembleDebug` | PASS | APK debug generado |
| `:webApp:compileKotlinWasmJs` | PASS | compilacion Wasm del entry point web |
| `:server:test` | PASS | 2 suites, 5 tests, 0 fallos, 0 errores, 0 omitidos |

Resultado global del comando: `BUILD SUCCESSFUL`, codigo de salida 0.

## 4. Conteos exactos por modulo y suite

Fuente: reportes XML `TEST-*.xml` regenerados por la corrida C.

### 4.1 Resumen por modulo/source set

| Reporte | Suites | Tests | Fallos | Errores | Omitidos |
| --- | --- | --- | --- | --- | --- |
| `shared/build/test-results/testDebugUnitTest` | 4 | 15 | 0 | 0 | 0 |
| `shared/build/test-results/testReleaseUnitTest` | 4 | 15 | 0 | 0 | 0 |
| `shared/build/test-results/wasmJsNodeTest` | 5 | 19 | 0 | 0 | 0 |
| `app/build/test-results/testDebugUnitTest` | 15 | 86 | 0 | 0 | 0 |
| `server/build/test-results/test` | 2 | 5 | 0 | 0 | 0 |
| **Total** | **30** | **140** | **0** | **0** | **0** |

### 4.2 `:shared` Android debug (15 tests)

| Suite | Tests | Fallos | Errores | Omitidos | Tiempo (s) |
| --- | --- | --- | --- | --- | --- |
| `com.haru.math.domain.DomainParityCommonTest` | 5 | 0 | 0 | 0 | 1.698 |
| `com.haru.math.domain.math.ExerciseGeneratorTest` | 2 | 0 | 0 | 0 | 0.060 |
| `com.haru.math.domain.security.PinHasherTest` | 4 | 0 | 0 | 0 | 0.014 |
| `com.haru.math.domain.security.Sha256Test` | 4 | 0 | 0 | 0 | 0.003 |

### 4.3 `:shared` Android release (15 tests)

| Suite | Tests | Fallos | Errores | Omitidos | Tiempo (s) |
| --- | --- | --- | --- | --- | --- |
| `com.haru.math.domain.DomainParityCommonTest` | 5 | 0 | 0 | 0 | 1.276 |
| `com.haru.math.domain.math.ExerciseGeneratorTest` | 2 | 0 | 0 | 0 | 0.035 |
| `com.haru.math.domain.security.PinHasherTest` | 4 | 0 | 0 | 0 | 0.013 |
| `com.haru.math.domain.security.Sha256Test` | 4 | 0 | 0 | 0 | 0.005 |

### 4.4 `:shared` Web Wasm/Node (19 tests)

| Suite | Tests | Fallos | Errores | Omitidos | Tiempo (s) |
| --- | --- | --- | --- | --- | --- |
| `com.haru.math.domain.DomainParityCommonTest` | 5 | 0 | 0 | 0 | 0.749 |
| `com.haru.math.domain.math.ExerciseGeneratorTest` | 2 | 0 | 0 | 0 | 0.004 |
| `com.haru.math.domain.ports.SecureStoreCryptoTest` | 4 | 0 | 0 | 0 | 0.052 |
| `com.haru.math.domain.security.PinHasherTest` | 4 | 0 | 0 | 0 | 0.011 |
| `com.haru.math.domain.security.Sha256Test` | 4 | 0 | 0 | 0 | 0.002 |

`SecureStoreCryptoTest` solo existe en `shared/wasmJsTest`; por eso el target Wasm reporta 19 tests y los targets Android 15.

### 4.5 `:app` Android debug (86 tests)

| Suite | Tests | Fallos | Errores | Omitidos | Tiempo (s) |
| --- | --- | --- | --- | --- | --- |
| `com.haru.math.AIAvatarControllerTest` | 6 | 0 | 0 | 0 | 0.222 |
| `com.haru.math.AvatarFrameMapperTest` | 5 | 0 | 0 | 0 | 0.023 |
| `com.haru.math.CurriculumPedagogyTest` | 6 | 0 | 0 | 0 | 0.449 |
| `com.haru.math.CurriculumRepositoryTest` | 6 | 0 | 0 | 0 | 0.025 |
| `com.haru.math.CurriculumVerificationTest` | 7 | 0 | 0 | 0 | 0.092 |
| `com.haru.math.DigitGuidanceTest` | 10 | 0 | 0 | 0 | 0.045 |
| `com.haru.math.DomainBasicsTest` | 4 | 0 | 0 | 0 | 0.024 |
| `com.haru.math.HaruPromptBuilderTest` | 6 | 0 | 0 | 0 | 0.077 |
| `com.haru.math.HintSpoilerTest` | 3 | 0 | 0 | 0 | 0.172 |
| `com.haru.math.LabPedagogyTest` | 8 | 0 | 0 | 0 | 0.023 |
| `com.haru.math.MathEvaluationEngineTest` | 8 | 0 | 0 | 0 | 0.008 |
| `com.haru.math.QaModeTest` | 3 | 0 | 0 | 0 | 0.004 |
| `com.haru.math.StrokeRecognizerTest` | 3 | 0 | 0 | 0 | 0.012 |
| `com.haru.math.TransversalSpoilerCertificationTest` | 1 | 0 | 0 | 0 | 0.331 |
| `com.haru.math.TutorReplyGuardTest` | 10 | 0 | 0 | 0 | 0.002 |

`TransversalSpoilerCertificationTest` (agregado por trabajo previo) se ejecuto completo: 1 test, PASS, sin fallos.

### 4.6 `:server` (5 tests)

| Suite | Tests | Fallos | Errores | Omitidos | Tiempo (s) |
| --- | --- | --- | --- | --- | --- |
| `com.haru.math.server.HealthEndpointTest` | 1 | 0 | 0 | 0 | 2.147 |
| `com.haru.math.server.TutorTtsRoutingTest` | 4 | 0 | 0 | 0 | 0.303 |

## 5. Artefacto APK debug

| Campo | Valor |
| --- | --- |
| Ruta | `app/build/outputs/apk/debug/app-debug.apk` |
| Existe | SI |
| Bytes | 59,788,963 |
| Tamano | 57.02 MiB |
| Fecha de modificacion | 2026-12-07T13:43:28 |
| SHA-256 | `AD42E2B01417492E493A11B749747D5A3C7950E4125E54010C8EB3E5BAB2B30F` |

La corrida B genero el APK con el mismo tamano exacto (59,788,963 bytes) y SHA-256 distinto (`40F81461A69D42FBA84357AD61042FF80BAF25AA80E1DBB8E834486EBB7D3ADC`). La diferencia de hash entre compilaciones es esperada por las marcas de tiempo internas del ZIP y no constituye defecto.

## 6. Verificacion de pruebas desactivadas

| Ambito | Patrones buscados | Coincidencias |
| --- | --- | --- |
| `shared/` (excluyendo `build/`) | `@Ignore`, `@Disabled` | 0 |
| `app/` (excluyendo `build/`) | `@Ignore`, `@Disabled` | 0 |
| `server/` (excluyendo `build/`) | `@Ignore`, `@Disabled` | 0 |
| Reportes XML (30 suites) | `skipped` | 0 |

Ninguna prueba fue relajada, omitida ni marcada como ignorada. Total ejecutado: 140 tests.

## 7. Salida literal de Gradle (extractos)

Corrida A, comando literal del ticket (final de la salida):

```text
> Task :server:test UP-TO-DATE

BUILD SUCCESSFUL in 28s
114 actionable tasks: 8 executed, 106 up-to-date
```

Corrida B, incidencia de entorno registrada durante `:shared:compileReleaseKotlinAndroid` (extracto literal; la ruta de usuario se abrevia con `...`):

```text
gradlew.bat : e: Daemon compilation failed: null
...
Caused by: java.nio.file.FileSystemException: ...\shared\build\kotlin\compileReleaseKotlinAndroid\cacheable\dirty-sources.txt: El proceso no tiene acceso al archivo porque esta siendo utilizado por otro proceso
        at java.base/sun.nio.fs.WindowsException.translateToIOException(Unknown Source)
...
Failed to compile with Kotlin daemon: java.lang.Exception
...
BUILD SUCCESSFUL in 2m 51s
114 actionable tasks: 114 executed
```

La compilacion continuo por el mecanismo de respaldo de Gradle (compilacion en proceso) y termino en verde. La corrida C, ejecutada con la misma matriz y `--rerun-tasks`, no reprodujo la incidencia (0 lineas `Daemon compilation failed`) y finalizo asi:

```text
> Task :app:testDebugUnitTest
> Task :app:packageDebug
> Task :app:createDebugApkListingFileRedirect
> Task :app:assembleDebug

BUILD SUCCESSFUL in 2m 38s
114 actionable tasks: 114 executed
```

Advertencias de compilacion en la corrida B: 41 lineas `w:`, 0 lineas `e:` de error del compilador Kotlin. Categorias: `expect`/`actual` classes en Beta (KT-61573) en puertos de `shared`, parametros no usados y una sobreescritura de miembro deprecado en `NativeTtsEngine`.

## 8. Observaciones y riesgos detectados

1. Flake de bloqueo de archivo en Windows: el demonio de Kotlin no pudo borrar `shared\build\kotlin\compileReleaseKotlinAndroid\cacheable\dirty-sources.txt` porque otro proceso Java (demonio Gradle/Kotlin previamente activo) lo tenia abierto. El build se recupero por fallback y la corrida C fue limpia. Mitigacion para CI: entorno sin demonios concurrentes o `-Pkotlin.compiler.execution.strategy=in-process`. No requiere cambio de codigo.
2. Advertencia de compatibilidad KMP/AGP: Kotlin Gradle Plugin 1.9.24 declara AGP maximo probado 8.2 y el proyecto usa 8.5.2. Es advertencia de configuracion, no error, y no afecto la matriz.
3. `wasmJs` esta marcado por el toolchain como Work-in-Progress; las pruebas Wasm se ejecutaron y pasaron en Node.
4. Deriva documental menor: los source sets de `:shared` viven en `shared/commonMain`, `shared/androidMain`, `shared/wasmJsMain`, `shared/commonTest` y `shared/wasmJsTest` (sin prefijo `src/`), declarado explicitamente en `shared/build.gradle.kts`; el diagrama de `.antigravity/multiplataforma.md` seccion 2 muestra `shared/src/...`. No afecta la compilacion, pero conviene alinear la documentacion.
5. `:shared` Android no ejecuta `SecureStoreCryptoTest` porque vive en `wasmJsTest`; esta asimetria es intencional y explica 15 frente a 19 tests.
6. Sin Google Play Services: 0 coincidencias de `play-services`, `firebase` o `com.google.android.gms` en archivos Gradle/TOML y en `:app:dependencies --configuration debugRuntimeClasspath`.

## 9. Verificacion de cero emojis

Este documento se redacto solo con texto, tablas y bloques de codigo. La revision de rangos de emojis sobre el archivo devuelve 0 coincidencias. No se usaron iconos graficos ni caracteres decorativos.

## 10. Dictamen

### 10.1 Criterios de aceptacion del ticket

| Criterio | Resultado |
| --- | --- |
| Comando completo del ticket en `BUILD SUCCESSFUL` | CUMPLIDO (corridas A, B y C) |
| Conteos XML verificados por suite y modulo | CUMPLIDO (30 suites, 140 tests, 0 fallos, 0 errores, 0 omitidos) |
| Cero `@Ignore` / `@Disabled` | CUMPLIDO (0 coincidencias en `shared/`, `app/`, `server/`) |
| APK debug existente con ruta y tamano | CUMPLIDO (59,788,963 bytes, 57.02 MiB) |
| Sin cambios en produccion ni en pruebas | CUMPLIDO (solo se creo este documento) |
| Cero emojis en el reporte | CUMPLIDO |
| `TransversalSpoilerCertificationTest` ejecutado | CUMPLIDO (1 test, PASS) |

### 10.2 Veredicto final

**F1 APROBADA EN LO TECNICO**

La matriz multiplataforma completa (`:shared:allTests`, `:app:testDebugUnitTest`, `:app:assembleDebug`, `:webApp:compileKotlinWasmJs`, `:server:test`) compila, ejecuta 140 pruebas sin fallos, errores ni omisiones, y produce el APK de debug. La linea base F1 reparada queda certificada para el commit de F1.

Condiciones y seguimientos no bloqueantes:

1. El commit F1 debe incluir unicamente los cambios ya presentes en el arbol de trabajo; QA no modifico produccion ni pruebas.
2. Registrar el flake de bloqueo de archivo del demonio Kotlin como incidencia de entorno; si reaparece en CI, aplicar la estrategia de compilacion en proceso.
3. Alinear `.antigravity/multiplataforma.md` con el layout real de source sets de `:shared` mediante ticket de `@technical_writer`.
