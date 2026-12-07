## Informe de Conocimiento — Certificación F0 Finalizada

**Fecha:** 2026-12-04
**Rol agente:** @android_dev (por defecto) / @qa_engineer (certificación)
**Ticket origen:** F0 baseline certification para migración KMP F1

---

### 1. Hechos verificados

- **Compilación y pruebas:** Ejecución exitosa de `./gradlew :app:testDebugUnitTest :app:assembleDebug` con `BUILD SUCCESSFUL`. Se compilaron 68 pruebas unitarias en 12 suites con 0 fallos, 0 errores y 0 omisiones.
- **Veredicto de certificación:** APROBADO. El repositorio cumple con todos los criterios de calidad, seguridad y funcionalidad para Fase F1.
- **Auditoría de dependencias:** Cero dependencias de Google Play Services (GMS) o Firebase en el código o historial. ML Kit y TFLite solo están disponibles detrás de flags explícitos (`-PenableMlKitInk=true`, `-PenableTfliteInk=true`). `local.properties` está correctamente excluido por `.gitignore`.
- **Auditoría de seguridad:** No hay claves de API, tokens ni secretos expuestos en el repositorio, código o commits. El manifiesto y permisos respetan la política offline-first.
- **Verificación curricular:** Los 50 niveles gamificados (5 unidades x 10 nodos) están libres de duplicados. El nivel 27 incluye valores negativos como requisito pedagógico. Los niveles 41-46 realizan divisiones exactas según el diseño del dominio. El motor de generación usa semillas deterministas (`Random(seed)`).
- **Migración F0 → F1:** El estado actual permite la extracción de dominio y lógica compartida hacia `shared/` sin romper contratos existentes. No hay APIs de plataforma filtradas a `commonMain`.

---

### 2. Evidencia técnica

- **Resultados de pruebas:** `app/build/test-results/testDebugUnitTest/` — 68 tests pasados, reportes XML disponibles.
- **APK generado:** `app/build/outputs/apk/debug/app-debug.apk` (~58.8 MB).
- **Entorno de build:** JDK 21 (JBR Android Studio) usado como desviación permitida frente a JDK 17 documentado; compatible con AGP 8.5.2 / Gradle 8.7.
- **Estructura de carpetas:** Sin modificaciones en `domain/`, `data/`, `graphics/`, `ui/avatar/`, `AndroidManifest.xml`, `local.properties`.

---

### 3. Archivos y tickets generados

| Ruta | Descripción |
|---|---|
| `docs/qa/f0-linea-base.md` | Reporte formal de certificación F0 APROBADO |
| `.antigravity/tickets/f0-certification-report.md` | Ticket de cierre formal |
| `.antigravity/tickets/f0-orquestador-handoff.md` | Directiva de hand-off a F1 |
| `.antigravity/agents/qa_engineer.md` | Jurisdicción actualizada del agente QA |

---

### 4. Decisiones y suposiciones

- **Desviación JDK 21 → 17:** Registrada y verificada como compatible con AGP 8.5.2 y Gradle 8.7. No afecta funcionalidad ni artefactos.
- **Flags ML Kit/TFLite:** Mantenidos como opcionales detrás de flags de Gradle; no compilados por defecto.
- **Jurisdicción @android_dev:** A partir de este reporte, el agente operativo por defecto es `@android_dev` con límites de edición en `ui/`, `state/`, `MainActivity.kt` y `ui/QaTags.kt` (en coordinación con QA). `domain/`, `data/`, `graphics/`, `ui/avatar/` son inmodificables sin coordinación con `@orquestador`.

---

### 5. Orden de ejecución para cierre de ticket

```bash
# Verificación obligatoria (sección 8.3 AGENTS.md)
./gradlew :app:compileDebugKotlin
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

---

### 6. Riesgos y verificación

- **Riesgo bajo:** Compilación y tests pasan en todas las suites. No hay dependencias GMS/Firebase implícitas. No hay secretos expuestos.
- **Verificación pendiente en F1:** Al extraer dominio a `shared/`, confirmar que `commonMain` no filtre APIs de plataforma y que los ViewModel cumplan contrato `StateFlow` inmutable, eventos explícitos, sin `GlobalScope`, sin `TODO()` ni reflexión.

---

**Fin del informe de conocimiento.**