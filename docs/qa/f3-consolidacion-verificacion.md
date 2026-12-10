# Verificacion de consolidacion F3

- Fecha: 2026-12-10
- Rol: @qa_engineer
- Alcance: certificacion de consolidacion F3 (renombre :app -> :androidApp, UI portable en :shared/commonMain, limpieza de duplicados FQN en :androidApp, entrada web con ComposeViewport)
- Restriccion: no se modifico codigo de produccion, build ni tests; unica escritura permitida este reporte.

## Snapshot antes

- Rama: `main`
- Commit: `50c3296 feat(tutor): migrate GeminiTutorClient to shared/commonMain with Ktor 3.x`
- `git status --short` (resumen): arbol de trabajo sucio preexistente con eliminaciones rastreadas de `app/` (build.gradle.kts, manifests, assets avatar, codigo fuente y tests bajo `app/src/**`), modificacion de `settings.gradle.kts` y `webApp/src/wasmJsMain/resources/index.html`, y archivos sin seguimiento `androidApp/`, `keystore.properties.example`, `shared/*/ExternalLinks.kt`, archivos UI/graphics movidos a `shared/commonMain/kotlin/com/haru/math/**`, `shared/commonMain/kotlin/com/haru/math/ui/graphics/`, `shared/commonMain/kotlin/com/haru/math/ui/onboarding/`, y `verify_full.txt`, `verify_out.txt`, `verify_rel.txt`, `verify_tests.txt`.
- Conteo de lineas en `git status --short`: 262 entradas.

## Snapshot despues

- Rama: `main`
- Commit: `50c3296 feat(tutor): migrate GeminiTutorClient to shared/commonMain with Ktor 3.x`
- `git status --short`: identico al snapshot antes (262 entradas, mismas rutas).
- Diferencia de arbol: NINGUNA. No se detectaron cambios en el estado rastreado/no rastreado durante la verificacion.

## Comando ejecutado

```powershell
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$OutputEncoding = [System.Text.Encoding]::UTF8
./gradlew :shared:allTests :androidApp:testDebugUnitTest :androidApp:assembleDebug :webApp:compileKotlinWasmJs :server:test --console=plain 2>&1 | Out-File -FilePath f3_verify_matrix.txt -Encoding utf8
```

Nota: no se usaron redirecciones de PowerShell que generen UTF-16 por defecto; la salida se capturo con `Out-File -Encoding utf8`. El archivo temporal `f3_verify_matrix.txt` fue eliminado tras extraer la evidencia; no se borraron `verify_*.txt`.

- Codigo de salida: `EXIT_CODE=0`
- Resultado Gradle: `BUILD SUCCESSFUL in 11s`
- Tareas: `121 actionable tasks: 1 executed, 120 up-to-date`

## Resultados por tarea (matriz)

| Tarea | Resultado | Evidencia |
| --- | --- | --- |
| `:shared:allTests` | PASS | Incluye `:shared:testDebugUnitTest`, `:shared:testReleaseUnitTest`, `:shared:wasmJsBrowserTest` (todas UP-TO-DATE en esta corrida; resultados XML presentes) |
| `:androidApp:testDebugUnitTest` | PASS | `androidApp:testDebugUnitTest suites=15 tests=87 failures=0 errors=0 skipped=0` (UP-TO-DATE) |
| `:androidApp:assembleDebug` | PASS | `BUILD SUCCESSFUL`; APK generado |
| `:webApp:compileKotlinWasmJs` | PASS | `:webApp:compileKotlinWasmJs UP-TO-DATE`; parte de BUILD SUCCESSFUL |
| `:server:test` | PASS | `server:test suites=3 tests=11 failures=0 errors=0 skipped=0` (UP-TO-DATE) |

## Conteo literal de suites/tests (XML de resultados)

Fuente: `shared/build/test-results/*/TEST-*.xml`, `androidApp/build/test-results/testDebugUnitTest/TEST-*.xml`, `server/build/test-results/test/TEST-*.xml`.

| Grupo | Suites | Tests | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: | ---: |
| `androidApp:testDebugUnitTest` | 15 | 87 | 0 | 0 | 0 |
| `server:test` | 3 | 11 | 0 | 0 | 0 |
| `shared:testDebugUnitTest` | 7 | 56 | 0 | 0 | 0 |
| `shared:testReleaseUnitTest` | 7 | 56 | 0 | 0 | 0 |
| `shared:wasmJsBrowserTest` | 9 | 65 | 0 | 0 | 0 |
| **TOTAL** | **41** | **275** | **0** | **0** | **0** |

Nota: los totales suman ejecuciones por variante/target (debug + release + wasmJs para shared). No se relajo ni omitio ninguna prueba; `skipped=0` en todos los grupos.

## Verificacion APK

- Ruta: `androidApp/build/outputs/apk/debug/androidApp-debug.apk`
- Existe: SI
- Tamano: `62,253,638` bytes (59.37 MB)
- Marca de tiempo: `2026-12-10 01:12:08 p. m.` (hora local)

## Verificacion de duplicados (salida Gradle)

Busqueda en la salida de la matriz (UTF-8 capturada): `Duplicate class`, `Program type already present`, `is defined multiple times`, `BUILD FAILED`, `FAILED`.

- Coincidencias: **0**
- `BUILD SUCCESSFUL`: SI
- `BUILD FAILED`: NO

## Verificacion de ubicacion de archivos (sin FQN duplicado en androidApp)

Rutas que NO deben existir bajo `androidApp/src`:

| Ruta | Existe en androidApp/src |
| --- | --- |
| `androidApp/src/main/java/com/haru/math/ui/components/Duolingo3DButton.kt` | False |
| `androidApp/src/main/java/com/haru/math/ui/components/HaruButton.kt` | False |
| `androidApp/src/main/java/com/haru/math/ui/components/TopStatusBar.kt` | False |
| `androidApp/src/main/java/com/haru/math/ui/QaTags.kt` | False |
| `androidApp/src/main/java/com/haru/math/graphics/ProceduralArtCanvas.kt` | False |
| `androidApp/src/main/java/com/haru/math/graphics/TracingCanvas.kt` | False |
| `androidApp/src/main/java/com/haru/math/data/tutor/GeminiTutorClient.kt` | False |
| `androidApp/src/main/java/com/haru/math/ui/onboarding/ParentalSettingsScreen.kt` | False |
| `androidApp/src/main/java/com/haru/math/ui/onboarding/VoiceSettingsCard.kt` | False |

Rutas equivalentes que SI deben existir bajo `shared/commonMain/kotlin/com/haru/math/`:

| Ruta | Existe en shared/commonMain |
| --- | --- |
| `shared/commonMain/kotlin/com/haru/math/ui/components/Duolingo3DButton.kt` | True |
| `shared/commonMain/kotlin/com/haru/math/ui/components/HaruButton.kt` | True |
| `shared/commonMain/kotlin/com/haru/math/ui/components/TopStatusBar.kt` | True |
| `shared/commonMain/kotlin/com/haru/math/ui/QaTags.kt` | True |
| `shared/commonMain/kotlin/com/haru/math/graphics/ProceduralArtCanvas.kt` | True |
| `shared/commonMain/kotlin/com/haru/math/graphics/TracingCanvas.kt` | True |
| `shared/commonMain/kotlin/com/haru/math/data/tutor/GeminiTutorClient.kt` | True |
| `shared/commonMain/kotlin/com/haru/math/ui/onboarding/ParentalSettingsScreen.kt` | True |
| `shared/commonMain/kotlin/com/haru/math/ui/onboarding/VoiceSettingsCard.kt` | True |

Resultado: PASS (9/9 ausentes en androidApp, 9/9 presentes en shared/commonMain).

## Verificacion de fugas de plataforma en shared/commonMain

Busqueda: `^import android\.`, `^import java\.`, `^import androidx\.activity`, `^import androidx\.lifecycle` sobre `shared/commonMain/**/*.kt`.

- Coincidencias: **0**
- Resultado: PASS

## Higiene de secretos

- `git status --short` no lista `local.properties` ni archivos `.jks`/`.keystore`: PASS.
- `keystore.properties.example` aparece como no rastreado (`?? keystore.properties.example`) y no contiene valores reales (campos vacios para passwords/alias, solo nombre de archivo de keystore de ejemplo): PASS.
- `haru_math_release.keystore` existe localmente en la raiz del repo pero esta ignorado por `.gitignore` (`*.keystore`) y no esta rastreado por Git (`git ls-files --error-unmatch` confirma que no esta en git). No aparece en `git status`: PASS con observacion.
- `local.properties` esta ignorado por `.gitignore` y no esta rastreado: PASS.
- No se imprimieron secretos.

## Revision de logs previos `verify_*.txt` (UTF-16)

Lectura realizada con `Get-Content -Encoding Unicode`.

| Archivo | Observacion | Contradice corrida actual |
| --- | --- | --- |
| `verify_full.txt` | Muestra ejecucion previa con warnings de configuracion npm/wasmJs y tareas mayormente UP-TO-DATE; llega a `:shared:wasmJsTest` en compilacion. Fragmento leido no muestra `BUILD FAILED`. | No contradice (evidencia parcial por truncamiento de lectura; no hay fallo explicito). |
| `verify_out.txt` | Similar a `verify_full.txt` (misma secuencia de tareas UP-TO-DATE de shared). Fragmento leido sin `BUILD FAILED`. | No contradice. |
| `verify_rel.txt` | Muestra `:androidApp:assembleRelease`/debug en progreso y finaliza con `BUILD SUCCESSFUL in 1m 4s` (`144 actionable tasks: 21 executed, 123 up-to-date`). Incluye warning de deprecacion `quadraticBezierTo` en `androidApp/src/main/java/com/haru/math/ui/map/LevelMapScreen.kt:222` y mensaje previo de daemon/fallback en compilacion (no falla el build). | No contradice; confirma capacidad de build. |
| `verify_tests.txt` | Muestra fallo de compilacion con daemon (`Daemon compilation failed: null`) por bloqueo de archivo `androidApp\build\kotlin\compileDebugUnitTestKotlin\cacheable\dirty-sources.txt` ("El proceso no tiene acceso al archivo porque esta siendo utilizado por otro proceso"), luego fallback "Compile without Kotlin daemon" y finalmente `BUILD SUCCESSFUL in 21s` (`39 actionable tasks: 6 executed, 33 up-to-date`). | No contradice el resultado final; revela riesgo de concurrencia de daemons/locks en ejecuciones previas. |

Conclusion de logs previos: confirman builds exitosos previos (incluido tests con fallback). El unico incidente registrado es un lock de archivo del daemon Kotlin resuelto por fallback; la corrida actual no presento ese error.

## Riesgos residuales

1. Arbol de trabajo sucio y no consolidado en commit: hay 262 entradas en `git status --short` (eliminaciones masivas de `app/`, adicion de `androidApp/` y movimientos a `shared/`). La certificacion aplica al estado actual del working tree, no a un commit limpio.
2. Archivo `haru_math_release.keystore` presente localmente (ignorado, no rastreado). No debe commitearse; recomendado mantenerlo fuera del repo o confirmar higiene en CI.
3. Logs previos (`verify_tests.txt`) muestran condicion de carrera/bloqueo de cache de compilacion Kotlin (`dirty-sources.txt`) con daemon; se resolvio por fallback pero puede causar falsos negativos intermitentes en entornos con procesos paralelos.
4. Warning de API deprecada en build previo (`quadraticBezierTo` en `LevelMapScreen.kt:222`, registrado en `verify_rel.txt`); no bloquea build pero es deuda tecnica menor.
5. No se ejecuto validacion en dispositivo/emulador ni pruebas instrumentadas; certificacion limitada a matriz Gradle solicitada.
6. `shared:allTests` estuvo mayormente UP-TO-DATE (1 tarea ejecutada, 120 up-to-date); evidencia valida por resultados XML existentes y ausencia de fallos, pero no es una re-ejecucion limpia desde cero.

## Veredicto

**APTO**

Justificacion: la matriz solicitada completo con `BUILD SUCCESSFUL` (EXIT_CODE=0), 0 failures/errors/skipped en 41 suites y 275 tests contabilizados, APK debug generado (62,253,638 bytes), sin coincidencias de duplicados/FQN en androidApp, sin fugas de plataforma en `shared/commonMain`, sin secretos rastreados en git status, y sin cambios en el arbol de trabajo durante la verificacion. Los riesgos residuales quedan documentados y no bloquean la consolidacion F3 a nivel de compilacion/pruebas de la matriz ejecutada.

## Corrida limpia

- Fecha: 2026-12-10
- Motivo: segunda fase solicitada por orquestador para obtener evidencia desde limpio (la corrida anterior tuvo `121 actionable tasks: 1 executed, 120 up-to-date`).
- Restriccion: no se modifico codigo de produccion, build ni tests; unica escritura permitida este reporte.

### Snapshot antes (corrida limpia)

- Rama: `main`
- Commit: `50c3296 feat(tutor): migrate GeminiTutorClient to shared/commonMain with Ktor 3.x`
- `git status --short`: mismo arbol sucio preexistente de la corrida anterior, con cambios adicionales preexistentes observados antes de iniciar: `?? docs/qa/f3-consolidacion-verificacion.md` y `?? docs/security/` (no creados por esta corrida), y ausencia de `verify_full.txt`, `verify_out.txt`, `verify_rel.txt`, `verify_tests.txt` (eliminados por @devops_engineer antes de esta fase).

### Comandos ejecutados

```powershell
./gradlew clean --console=plain
```

```powershell
./gradlew :shared:allTests :androidApp:testDebugUnitTest :androidApp:assembleDebug :androidApp:assembleRelease :webApp:compileKotlinWasmJs :server:test --console=plain
```

Salida capturada en UTF-8 con `Out-File -Encoding utf8` (archivos temporales eliminados tras extraer evidencia).

### Tiempos

| Paso | Inicio (local) | Fin (local) | Duracion reportada por Gradle | Exit code |
| --- | --- | --- | --- | ---: |
| `clean` | 2026-12-10 13:57:56.119 -04:00 | 2026-12-10 13:58:28.080 -04:00 | `BUILD SUCCESSFUL in 31s` | 0 |
| Matriz limpia | 2026-12-10 13:58:39.238 -04:00 | 2026-12-10 14:02:57.301 -04:00 | `BUILD SUCCESSFUL in 4m 16s` | 0 |

### Resultado por tarea (ejecutadas vs up-to-date)

| Paso | Resultado | Executed | Up-to-date | Evidencia literal |
| --- | --- | ---: | ---: | --- |
| `clean` | PASS | 6 | 2 | `8 actionable tasks: 6 executed, 2 up-to-date` / `BUILD SUCCESSFUL in 31s` |
| Matriz limpia completa | PASS | 187 | 10 | `197 actionable tasks: 187 executed, 10 up-to-date` / `BUILD SUCCESSFUL in 4m 16s` |

Tareas solicitadas cubiertas por la matriz limpia: `:shared:allTests`, `:androidApp:testDebugUnitTest`, `:androidApp:assembleDebug`, `:androidApp:assembleRelease`, `:webApp:compileKotlinWasmJs`, `:server:test`.

### Conteos XML reales (regenerados tras clean)

Evidencia de regeneracion:
- `CLEAN_START_REF=2026-12-10 13:57:56`
- `TOTAL_XML=41`
- `OLDER_THAN_CLEAN_START=0`
- Earliest XML: `2026-12-10 14:00:17` (`shared/build/test-results/testReleaseUnitTest/TEST-*.xml`)

| Grupo | Suites | Tests | Failures | Errors | Skipped | Min timestamp | Max timestamp |
| --- | ---: | ---: | ---: | ---: | ---: | --- | --- |
| `androidApp:testDebugUnitTest` | 15 | 87 | 0 | 0 | 0 | 2026-12-10 14:01:06 | 2026-12-10 14:01:06 |
| `server:test` | 3 | 11 | 0 | 0 | 0 | 2026-12-10 14:02:10 | 2026-12-10 14:02:10 |
| `shared:testDebugUnitTest` | 7 | 56 | 0 | 0 | 0 | 2026-12-10 14:00:28 | 2026-12-10 14:00:28 |
| `shared:testReleaseUnitTest` | 7 | 56 | 0 | 0 | 0 | 2026-12-10 14:00:17 | 2026-12-10 14:00:17 |
| `shared:wasmJsBrowserTest` | 9 | 65 | 0 | 0 | 0 | 2026-12-10 14:02:53 | 2026-12-10 14:02:53 |
| **TOTAL** | **41** | **275** | **0** | **0** | **0** | 2026-12-10 14:00:17 | 2026-12-10 14:02:53 |

Conclusion: los XML no son reciclados; todos tienen marca posterior al inicio del `clean`.

### APKs tras corrida limpia

| APK | Existe | Tamano (bytes) | Timestamp |
| --- | --- | ---: | --- |
| `androidApp/build/outputs/apk/debug/androidApp-debug.apk` | SI | 62,237,254 | 2026-12-10 14:00:57 |
| `androidApp/build/outputs/apk/release/androidApp-release.apk` | SI | 58,933,134 | 2026-12-10 14:01:43 |

### Firma release (apksigner)

- Herramienta: `C:\Users\FREDDYS\AppData\Local\Android\Sdk\build-tools\34.0.0\apksigner.bat`
- Comando: `apksigner verify --print-certs --verbose androidApp\build\outputs\apk\release\androidApp-release.apk`
- `APKSIGNER_EXIT=0`

Resultado literal relevante:
- `Verifies`
- `Verified using v1 scheme (JAR signing): false`
- `Verified using v2 scheme (APK Signature Scheme v2): true`
- `Verified using v3 scheme (APK Signature Scheme v3): false`
- `Number of signers: 1`
- `Signer #1 certificate DN: CN=Haru Math, OU=Release, O=Haru Math, C=CO`
- `Signer #1 certificate SHA-256 digest: 254cfe9bfbb2d31e6547c750c30c728bf4009e6b3489a29b6719109abf3a43f5`
- `Signer #1 certificate SHA-1 digest: 4416405959dae46dca4d70693faa49f17979c11e`
- `Signer #1 key algorithm: RSA`
- `Signer #1 key size (bits): 2048`

Validacion: DN coincide exactamente con `CN=Haru Math, OU=Release, O=Haru Math, C=CO`. PASS.

### Verificacion de duplicados/errores de build

Busqueda en salida UTF-8 de la matriz limpia: `Duplicate class`, `Program type already present`, `is defined multiple times`, `BUILD FAILED`.

- Coincidencias: **0**
- `BUILD SUCCESSFUL`: SI (`clean` y matriz)

### Higiene

- `git status --short` no lista `keystore.properties`: PASS.
- `git status --short` no lista `*.jks` ni `*.keystore`: PASS.
- `verify_full.txt`, `verify_out.txt`, `verify_rel.txt`, `verify_tests.txt` no reaparecieron: PASS.
- Archivos sensibles/temporales encontrados en raiz durante corrida: solo `f3_clean.txt` y `f3_clean_matrix.txt` (temporales de captura UTF-8), eliminados antes del snapshot final; no quedan presentes.

### Snapshot despues (corrida limpia)

- Rama: `main`
- Commit: `50c3296 feat(tutor): migrate GeminiTutorClient to shared/commonMain with Ktor 3.x`
- `git status --short`: igual al snapshot de inicio de esta fase (mismo conjunto de entradas; no reaparecieron `verify_*.txt` ni aparecieron `keystore.properties`/`*.jks`/`*.keystore`; no quedaron archivos temporales de captura).
- Cambio de arbol durante la corrida: **NO** (tolerable: nada).

### Veredicto corrida limpia

**APTO**

Justificacion: `clean` y matriz completa en verde desde limpio (`8 actionable tasks: 6 executed, 2 up-to-date` y `197 actionable tasks: 187 executed, 10 up-to-date`), 41 suites / 275 tests / 0 failures / 0 errors / 0 skipped regenerados tras el clean (0 XML anteriores al clean), APK debug y release generados, firma release verificada por apksigner con DN esperado, sin duplicados ni BUILD FAILED, y sin cambios en el arbol de trabajo durante la corrida.
