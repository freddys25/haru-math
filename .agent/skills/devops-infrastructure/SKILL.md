---
name: devops-infrastructure
description: Metodología estandarizada para control de versiones en GitHub, build de Android con Gradle, integración continua, gestión de secretos y publicación de artefactos para el proyecto Haru Math.
---

# Metodología de DevOps e Infraestructura — Haru Math

Esta skill define los protocolos para el control de versiones, la integración continua y la publicación de la app Android Haru Math.

Repositorio: `https://github.com/freddys25/haru-math.git` (rama `main`).

---

## 1. Control de Versiones

- Ramas cortas: `feat/<tema>`, `fix/<tema>`, `docs/<tema>`, `security/<tema>`.
- Commits semánticos: `tipo(alcance): descripción`.
- Integración por Pull Request hacia `main` con CI en verde.
- Prohibido `git push --force` y reescritura de historial compartido.

---

## 2. Build Local

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Requisitos: JDK 17, Android SDK 34, Gradle wrapper versionado.

APK: `app/build/outputs/apk/debug/app-debug.apk`.

---

## 3. Secretos

- `local.properties` está ignorado y nunca se commitea.
- Claves de Gemini y ElevenLabs se capturan en la app o se inyectan en CI como secretos.
- Prohibido incluir claves en `BuildConfig` para builds de distribución.
- Prohibido imprimir secretos en logs de CI.

---

## 4. Integración Continua

Pipeline mínimo en `.github/workflows/android-ci.yml`:

```yaml
name: android-ci
on:
  push:
    branches: [main]
  pull_request:
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'
      - name: Verificar
        run: ./gradlew :app:testDebugUnitTest :app:assembleDebug
```

El pipeline no requiere claves reales: la app debe compilar y pasar pruebas sin ellas.

---

## 5. Artefactos y Releases

- El APK de debug se publica como artefacto de CI para QA.
- El APK de release se firma fuera del repositorio; el keystore nunca se versiona.
- Antes de publicar: auditoría de `@security_engineer` y certificación de `@qa_engineer`.
- `isMinifyEnabled` debe activarse con reglas ProGuard antes de una distribución pública.

---

## 6. Higiene del Repositorio

- `git status --short` antes de cada commit.
- No commitear `build/`, `.gradle/`, `local.properties`, keystores, capturas con datos del menor ni binarios innecesarios.
- Mantener el wrapper y las versiones de AGP/Kotlin estables; actualizarlas solo con ticket de arquitectura.
