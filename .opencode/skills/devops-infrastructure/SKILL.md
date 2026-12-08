---
name: devops-infrastructure
description: Metodologia para control de versiones en GitHub, build Gradle, integracion continua multiplataforma, higiene de secretos y releases seguros para Haru Math.
---

# Metodologia de DevOps e Infraestructura — Haru Math

## 1. Control de Versiones

- Commits semanticos (`tipo(alcance): descripcion`) sobre ramas cortas o PRs verificados.
- Prohibido `git push --force`, `git reset --hard` sobre `main` y reescritura de historial.
- Nunca commitear `local.properties`, keystores, `.env`, `build/`, `.gradle/` ni archivos temporales.

## 2. CI Multiplataforma

- Workflow en `.github/workflows/ci.yml` verificando sin secretos reales:
  - `./gradlew :shared:allTests`
  - `./gradlew :app:testDebugUnitTest :app:assembleDebug` (o `:androidApp:assembleDebug` tras F3)
  - `./gradlew :webApp:compileKotlinWasmJs`
  - `./gradlew :server:test`

## 3. Releases y Versiones

- No actualizar Kotlin, AGP o Compose Multiplatform sin ADR en `docs/decisions/`.
- Activar R8 (`isMinifyEnabled = true`) y firma externa antes de publicar release Android.
- Exigir certificacion de `@qa_engineer` y dictamen de `@security_engineer` antes de desplegar.

## 4. Entregable

Al finalizar cualquier orden usando esta skill, emite el **Informe de conocimiento** obligatorio definido en `.antigravity/skills.md` seccion 5, sin emojis.
