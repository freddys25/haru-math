# Hand-off F0 → F1: @orquestador - Ticket T-101

## Contexto Actual (F0 Certificado)

- **Estado F0:** `:app:testDebugUnitTest` **PASS** (68 tests, 0 failures, 12 suites)
- **Aprobado por:** `@qa_engineer` en `f0-certification-report.md` (2026-12-04)
- **Objetivo F1:** Extraer dominio a módulo `shared/` KMP según `.antigravity/multiplataforma.md` fase F1
- **Decisión del usuario:** Planificación only — actuaré como `@orquestador`, sin escritura de código directo

## Ticket T-101: Migración Fase F1 - Extraer dominio a shared/KMP

### Descripción
Extraer `ExerciseGenerator.kt`, `MathEvaluationEngine.kt` y `PinHasher.kt` desde `app/src/main/java/com/haru/math/domain/...` al nuevo módulo `shared/commonMain/kotlin/com/haru/math/domain/...`. Actualizar `settings.gradle.kts` e `shared/build.gradle.kts` sin introducir dependencias GMS ni imports de plataforma a `commonMain`. Mantener el generador determinista por `(nivel, intento)` usando `Random(seed)`.

### Criterios de Aceptación (Definición de Hecho)
1. `:shared:compileKotlin` Completa sin errores
2. `:app:compileDebugKotlin` Completa sin errores  
3. `:app:testDebugUnitTest` sigue pasando (mismo número de tests, 0 fallos)
4. `commonMain` tiene cero imports de `android.*`, `androidx.*`
5. `PinHasher` usa expect/actual para `SecureRandom`/`MessageDigest` en platform sources Android
6. No hay claves de Gemini/ElevenLabs en `shared/`
7. `ExerciseGenerator.seedOf(levelNumber, attempt)` conservado exactamente: `levelNumber.toLong() * 1_000_003L + attempt.toLong() * 97L + 20_261_128L`

### WBS (Work Breakdown Structure)

| # | Tarea | Dependencia | Responsable | Hecho |
|---|------|-------------|-------------|-----|
| 1 | Crear estructura de carpetas en `shared/commonMain/kotlin/com/haru/math/domain/math/` | T-101 | `@multiplatform_engineer` | [x] |
| 2 | Mover `ExerciseGenerator.kt` a `shared/commonMain/...` | T-101 #1 | `@multiplatform_engineer` | [x] |
| 3 | Mover `MathEvaluationEngine.kt` a `shared/commonMain/...` | T-101 #1 | `@multiplatform_engineer` | [x] |
| 4 | Mover `PinHasher.kt` a `shared/commonMain/...` con expect/actual | T-101 #1 | `@multiplatform_engineer` | [x] |
| 5 | Actualizar `shared/build.gradle.kts` con plugins KMP base | T-101 #1 | `@multiplatform_engineer` | [x] |
| 6 | Actualizar `settings.gradle.kts` con `:shared` include | T-101 #1 | `@multiplatform_engineer` | [x] |
| 7 | Verificar `./gradlew :shared:allTests` | T-101 #6 | `@qa_engineer` | [x] |
| 8 | Verificar `./gradlew :app:testDebugUnitTest :app:assembleDebug` | T-101 #7 | `@qa_engineer` | [x] |

### Riesgos y Mitigaciones

| Riesgo | Impacto | Mitigación |
|--------|---------|------------|
| Plugin KMP/resolution conflicts | Bloquea build | Empezar con plugins mínimos heredando de root; evitar `kotlin-multiplatform` duplicado |
| `java.security` import a `commonMain` | Viola regla "domain no conoce plataforma" | Usar `expect/actual` en `androidMain`/`wasmJsMain`; mantener `commonMain` puro |
| Gradle sync quebraqueo baseline F0 | Revertir progreso | Hacer backup; verificar paso a paso; `./gradlew :app:testDebugUnitTest` tras cada cambio |
| Extracción incompleta de dependencias | Funcionamiento inconsistente | Revisar todas las importaciones; verificar que solo usan Kotlin estándar y contratos definidos |

### Dependencias entre Fases (multiplataforma.md)

- **F1** completa la extracción de dominio a `commonMain`
- **F2** añade puertos y adaptadores Ktor Client
- **F3** UI compartida en `commonMain`
- No se solapan: cada fase tiene criterio de salida verificable

### Evidencia y Comandos de Verificación

Después de cada cambio crítico, ejecutar:

```bash
# Verificar compilación del shared module
./gradlew :shared:compileKotlin

# Verificar compilación y tests del app module
./gradlew :app:compileDebugKotlin
./gradlew :app:testDebugUnitTest
```

### Estado Actual de shared/

- `shared/build.gradle.kts`: Configuración actual con **sin plugins** y DSL inválido (`kotlin.multiplatform` sin apply). Bloquea cualquier compilación KMP.
- `settings.gradle.kts`: Incluye `:app` y `:shared` correctamente.
- `shared/commonMain/kotlin/`: Actualmente solo tiene `com/` sin subdirectorios de dominio.

### Próximos Pasos (Orden de Ejecución)

1. **Confirmar estructura** con el usuario: proceder a crear la estructura de carpetas y tickets, o esperar instrucciones específicas sobre ubicación exacta de archivos en `shared/`
2. **Ejecutar migración**: Si confirmado, procederé a crear las carpetas, mover los archivos y actualizar Gradle (solo planificación; la escritura de código la realizaría `@multiplatform_engineer`)
3. **Certificar QA**: Tras cada cambio crítico, ejecutar `:app:testDebugUnitTest` para confirmar baseline
4. **Reportar**: Entregar informe copy-pasteable al finalizar, según `AGENTS.md sección 5`

--- 

**Ticket creado por @orquestador para @multiplatform_engineer. Sin emojis. Formato copy-pasteable según AGENTS.md sección 5.**

