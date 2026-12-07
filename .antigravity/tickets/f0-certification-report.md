# Ticket F0 - Certificación de Línea Base

## Veredicto: **APROBADO**

**Fecha:** 2026-12-04  
**Rol:** @qa_engineer  
**Ticket:** Certificación de línea base (Ola 3, depende de T-00 a T-04 cerrados)

### 1. Estado de la Matriz de Compilación y Pruebas
- `:app:testDebugUnitTest`: **PASS** (BUILD SUCCESSFUL)
- `:app:assembleDebug`: **PASS** (BUILD SUCCESSFUL)
- APK de depuración generado: `app/build/outputs/apk/debug/app-debug.apk` (58,805,118 bytes)
- **Resumen:** 12 suites, 68 tests, 0 failures, 0 errors, 0 skipped

### 2. Verificación de Contenido
- Currículo: 50 niveles correlativos, sin duplicados, divisiones exactas en niveles 41-46, nivel 27 negativo
- Dependencias GMS/Firebase: **Ninguna** (ML Kit Digital Ink y TFLite excluidos por defecto)
- Secrets/claves: **No encontrados** en el repositorio
- `local.properties`: **No versionado** por Git (ignorado en .gitignore)
- Pruebas desactivadas (@Ignore/@Disabled): **Ninguna encontrada**

### 3. Permisibles Notados
- JDK ejecuta con JBR 21 (documenta JDK 17 baseline); desviación registrada y compatible con AGP 8.5.2 / Gradle 8.7

### 4. Archivos Afectados
- `docs/qa/f0-linea-base.md`: Reporte formal de certificación
- `app/build/outputs/apk/debug/app-debug.apk`: APK de depuración generado
- `app/build/test-results/testDebugUnitTest/`: Resultados XML de ejecución de pruebas

### 5. Conclusión y Siguiente Paso
**F0 APROBADA** - El repositorio cuenta con una línea base compilable, probada y verificada de manera limpia.  
**Hand-off:** Proceder a la Fase F1 (migración KMP).

---
*Reporte generado por @qa_engineer para @orquestador. Sin emojis. Formato copy-pasteable.*