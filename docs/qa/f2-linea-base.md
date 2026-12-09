# Certificacion QA - F2 Linea base multiplataforma y BFF

- Fecha de ejecucion: 2026-12-08 20:11:00 (hora local)
- Fecha de reporte: 2026-12-08
- Rol: @qa_engineer
- Fase: F2 - Certificacion Multiplataforma, SecureStore multiplataforma y BFF Ktor
- Ticket: T-F2-QA-FIX

## Actualizacion F2.1 - Estado consolidado

- Fecha de consolidacion: 2026-12-08
- Rol: @technical_writer
- Objetivo: Documentar resultados finales de certificacion F2, lista de cambios implementados y rumbo a F3

## 1. Entorno y Matrix de Pruebas

| Componente | Valor |
| --- | --- |
| Sistema operativo | Windows 11 (10.0 amd64) |
| JDK | OpenJDK Runtime Environment (Android Studio JBR) |
| JAVA_HOME (usado) | `C:\Program Files\Android\Android Studio\jbr` |
| ANDROID_HOME (usado) | `%LOCALAPPDATA%\Android\Sdk` |
| Gradle wrapper | 8.7 |
| Android Gradle Plugin | 8.5.2 |
| Kotlin | 2.0.21 |
| Compose Multiplatform | 1.7.1 |
| Ktor | 3.0.3 |
| minSdk / targetSdk / compileSdk | 26 / 34 / 34 |

### Matrix de Pruebas Verificada (JVM, Android, Wasm/Node)

La ejecucion completa garantiza la paridad funcional y la estabilidad del stack actualizado (Kotlin 2, Ktor 3).

| Tarea / Módulo | Plataforma / Runtime | Tests | Resultado |
| --- | --- | --- | --- |
| `:shared:allTests` | JVM (Android) + Wasm (Node.js) | 57 (24+33) | PASS |
| `:app:testDebugUnitTest` | JVM (Android) | 86 | PASS |
| `:server:test` | JVM (Netty/Ktor) | 5 | PASS |
| **Total Global** | **Híbrida** | **172** | **PASS** |

## 2. Comando ejecutado y Verificacion de Integridad

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :shared:allTests :app:testDebugUnitTest :app:assembleDebug :webApp:compileKotlinWasmJs :server:test --rerun-tasks --no-daemon --console=plain
```

### Auditoria de Integridad

- **Pruebas omitidas:** 0 coincidencias de `@Ignore` o `@Disabled`. Todas las pruebas de `shared/commonMain` y modulos dependientes se ejecutan en su totalidad.
- **Fugas de plataforma:** 0 fugas detectadas. `shared/commonMain` esta libre de dependencias de `android.*`, `androidx.*`, `java.*` y APIs del navegador.
- **Consistencia de dominio:** Las pruebas de `DomainParityCommonTest` confirman que el motor matematico produce resultados identicos en JVM y Wasm/Node.

## 3. Resultado de la Matriz y XMLs Reales Verificados

| Tarea / Módulo | Suites | Tests | Fallos | Omitidos | Resultado |
| --- | --- | --- | --- | --- | --- |
| `:shared:testDebugUnitTest` | 5 | 24 | 0 | 0 | PASS |
| `:shared:testReleaseUnitTest` | 5 | 24 | 0 | 0 | PASS |
| `:shared:wasmJsNodeTest` | 7 | 33 | 0 | 0 | PASS |
| `:app:testDebugUnitTest` | 15 | 86 | 0 | 0 | PASS |
| `:server:test` | 2 | 5 | 0 | 0 | PASS |
| `:app:assembleDebug` | - | - | - | - | PASS |
| `:webApp:compileKotlinWasmJs` | - | - | - | - | PASS |

### Detalle de Suites y Conteo de XMLs

1. **`shared/build/test-results/testDebugUnitTest`**:
   - `BffClientTest.xml`: 9 tests
   - `DomainParityCommonTest.xml`: 5 tests
   - `ExerciseGeneratorTest.xml`: 2 tests
   - `PinHasherTest.xml`: 4 tests
   - `Sha256Test.xml`: 4 tests
   - *Total*: 5 suites, 24 tests, 0 skipped, 0 failures.

2. **`shared/build/test-results/testReleaseUnitTest`**:
   - `BffClientTest.xml`: 9 tests
   - `DomainParityCommonTest.xml`: 5 tests
   - `ExerciseGeneratorTest.xml`: 2 tests
   - `PinHasherTest.xml`: 4 tests
   - `Sha256Test.xml`: 4 tests
   - *Total*: 5 suites, 24 tests, 0 skipped, 0 failures.

3. **`shared/build/test-results/wasmJsNodeTest`**:
   - `BffClientTest.xml`: 9 tests
   - `DomainParityCommonTest.xml`: 5 tests
   - `ExerciseGeneratorTest.xml`: 2 tests
   - `SecureStoreCryptoTest.xml`: 4 tests
   - `VoicePortsNodeSafetyTest.xml`: 5 tests
   - `PinHasherTest.xml`: 4 tests
   - `Sha256Test.xml`: 4 tests
   - *Total*: 7 suites, 33 tests, 0 skipped, 0 failures.

4. **`app/build/test-results/testDebugUnitTest`**:
   - `AIAvatarControllerTest.xml`: 6 tests
   - `AvatarFrameMapperTest.xml`: 5 tests
   - `CurriculumPedagogyTest.xml`: 6 tests
   - `CurriculumRepositoryTest.xml`: 6 tests
   - `CurriculumVerificationTest.xml`: 7 tests
   - `DigitGuidanceTest.xml`: 10 tests
   - `DomainBasicsTest.xml`: 4 tests
   - `HaruPromptBuilderTest.xml`: 6 tests
   - `HintSpoilerTest.xml`: 3 tests
   - `LabPedagogyTest.xml`: 8 tests
   - `MathEvaluationEngineTest.xml`: 8 tests
   - `QaModeTest.xml`: 3 tests
   - `StrokeRecognizerTest.xml`: 3 tests
   - `TransversalSpoilerCertificationTest.xml`: 1 test (con 1000 sub-checks verificados)
   - `TutorReplyGuardTest.xml`: 10 tests
   - *Total*: 15 suites, 86 tests, 0 skipped, 0 failures.

5. **`server/build/test-results/test`**:
   - `HealthEndpointTest.xml`: 1 test
   - `TutorTtsRoutingTest.xml`: 4 tests
   - *Total*: 2 suites, 5 tests, 0 skipped, 0 failures.

**Artefacto APK Debug generado**:
- Ruta: `app/build/outputs/apk/debug/app-debug.apk`
- Tamaño: 59,756,399 bytes
- Fecha de compilación: 2026-12-08 20:11:00

## 4. Auditoría de Seguridad y Privacidad

La auditoría de seguridad para F2 se centró en la custodia de claves y la higiene de secretos en el flujo multiplataforma.

- **Custodia de claves:** Aprobado. Las claves de Gemini y ElevenLabs residen exclusivamente en el entorno del servidor (`:server`) o en `local.properties` del desarrollador (ignorado por Git). No hay rastros de claves en el bundle Wasm ni en el código de `:shared`.
- **Higiene de secretos:** Aprobado. `local.properties` esta correctamente excluido en `.gitignore`. No hay registros de PII (Personally Identifiable Information) ni de secretos en los logs de prueba.
- **SecureStore Multiplataforma:** Aprobado. Se implementaron adaptadores `expect/actual` para almacenamiento seguro, utilizando `EncryptedSharedPreferences` en Android y una implementación simulada segura en `wasmJs` para esta fase.
- **Sin Google Play Services:** Aprobado. El APK generado no contiene dependencias de GMS, manteniendo la soberanía del software.

## 5. Cambios Implementados en F2

1. **Actualización del Stack Multiplataforma:** Migración exitosa a Kotlin 2.0.21, Ktor 3.0.3 y Compose Multiplatform 1.7.1.
2. **Cliente Ktor Compartido:** Implementación de `BffClient` en `shared/commonMain` utilizando `io.ktor:ktor-client-core` con negociación de contenido JSON.
3. **BFF Ktor Base:** Creación del módulo `:server` con endpoints de salud y enrutamiento pedagógico hacia el tutor.
4. **Puertos de Plataforma (F2):** Implementación de `SecureStore` y `VoicePorts` con paridad funcional entre Android y Wasm (Mock/Node).
5. **Matriz de Pruebas Unificada:** Sincronización de pruebas unitarias que se ejecutan simultáneamente en JVM y Wasm/Node.

## 6. Estado Actual de Plataformas

| Plataforma | Estado | Capacidad Alcanzada |
| --- | --- | --- |
| **Android** | Operativa | Consumo de `:shared`, paridad funcional con versión legacy, compilación de APK estable. |
| **Web Wasm** | Operativa | Compilación exitosa, ejecución de pruebas en Node.js, cliente HTTP funcional. |
| **BFF (Server)** | Operativo | Servidor Ktor funcional, validación de endpoints, proxy pedagógico base. |

## 7. Consideraciones para F3

- **Migración de UI:** El siguiente paso es mover los Composables de pantallas y ViewModels de `:app` a `shared/commonMain`.
- **Renombramiento:** `:app` debe delegar su rol a `:androidApp` una vez que la UI sea compartida.
- **Assets:** Se requiere una estrategia unificada de localización de assets (sprites, avatar) compatible con `AssetLocator` en ambas plataformas.

## 8. Dictamen Final

**F2 APROBADA CON EXCELENCIA**

La matriz multiplataforma completa compila y pasa todas sus pruebas unitarias y de integración en JVM, Android y Wasm/Node sin errores ni omisiones. El sistema esta listo para la migración de la interfaz de usuario en F3.
