---
name: repository-deep-analysis
description: Metodologia de inspeccion profunda, auditoria arquitectonica, verificacion de capas Kotlin/KMP, seguridad y analisis de brechas sin modificar archivos de produccion.
---

# Metodologia de Analisis Profundo — Haru Math

## 1. Protocolo de Inspeccion

1. Cartografia de modulos (`settings.gradle.kts`, `gradle/libs.versions.toml`, `*/build.gradle.kts`, source sets reales).
2. Reglas de dependencia entre capas:
   - `domain/` y `shared/commonMain/kotlin/.../domain` no importan `android.*`, `androidx.*` de Android, `java.*`, `data/`, `ui/`, `graphics/` ni `state/`.
   - Detectar duplicacion entre `:app` y `:shared` o simbolos huerfanos.
3. Puertos `expect/actual`: verificar correspondencia real en `androidMain` y `wasmJsMain`.
4. Seguridad: manifiestos (`exported`, `allowBackup=false`), ausencia de GMS por defecto, custodia de claves en BFF, ausencia de secretos en codigo/logs.
5. Evidencia en vivo: nunca declarar un estado sin ejecutar pruebas reales y reportar conteos exactos.

## 2. Verificacion

```bash
./gradlew :shared:allTests :app:testDebugUnitTest :app:assembleDebug :webApp:compileKotlinWasmJs :server:test --no-daemon --console=plain
```

Al finalizar cualquier orden usando esta skill, emite el **Informe de conocimiento** obligatorio definido en `.antigravity/skills.md` seccion 5, sin emojis.
