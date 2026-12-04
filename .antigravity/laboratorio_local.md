# Manual del Laboratorio Local — Haru Math

## 1. Requisitos

| Componente | Versión mínima | Verificación |
| --- | --- | --- |
| JDK | 17 | `java -version` |
| Android SDK Platform | 34 | Android Studio SDK Manager |
| Android Build Tools | 34.x | SDK Manager |
| Gradle | Wrapper incluido (AGP 8.5.2) | `./gradlew --version` |
| Dispositivo o emulador | Android 8.0 (API 26) o superior | `adb devices` |
| Bash (scripts QA) | Git Bash, WSL o Linux | `bash --version` |

Hoy no se requiere Node.js, Python, PostgreSQL ni Docker: el proyecto es Android nativo de módulo único. Desde la fase F1 se requiere además Node.js 20+ para servir el target web y, opcionalmente, Docker para el BFF (ver sección 9).

---

## 2. Configuración Inicial

### 2.1 Variables locales

Crear `local.properties` en la raíz (ignorado por Git):

```properties
sdk.dir=C\:\\Users\\<usuario>\\AppData\\Local\\Android\\Sdk
HARU_GEMINI_API_KEY=
HARU_ELEVENLABS_API_KEY=
HARU_ELEVENLABS_VOICE_ID=JBFqnCBsd6RMkjVDRZzb
```

- Las claves pueden dejarse vacías: se capturan en el onboarding de la app.
- Si se definen aquí, quedan embebidas en `BuildConfig` dentro del APK de desarrollo. No usar este mecanismo para builds de distribución.

### 2.2 Sincronización de Gradle

```bash
./gradlew --version
./gradlew :app:tasks
```

En Windows:

```powershell
.\gradlew.bat :app:tasks
```

---

## 3. Comandos Canónicos

| Objetivo | Comando |
| --- | --- |
| Compilar debug | `./gradlew :app:assembleDebug` |
| Pruebas unitarias | `./gradlew :app:testDebugUnitTest` |
| Verificación completa | `./gradlew :app:testDebugUnitTest :app:assembleDebug` |
| Limpiar | `./gradlew clean` |
| Instalar en dispositivo | `adb install -r app/build/outputs/apk/debug/app-debug.apk` |
| Ver logs de la app | `adb logcat -s HaruDebug:I` |
| Build con ML Kit Ink (opcional) | `./gradlew :app:assembleDebug -PenableMlKitInk=true` |
| Build con TFLite (opcional) | `./gradlew :app:assembleDebug -PenableTfliteInk=true` |

APK resultante: `app/build/outputs/apk/debug/app-debug.apk`.

---

## 4. Assets del Avatar

La tarea `syncHaruAvatar` se ejecuta antes de `preBuild` y copia el contenido de `haru avatar/` en `app/src/main/assets/avatar/`, normalizando espacios en los nombres (`text 1.png` -> `text_1.png`) porque `aapt2` no los admite.

- No editar `app/src/main/assets/avatar/` a mano: se sobrescribe en cada build.
- La fuente de verdad es `haru avatar/`.
- Un cambio de assets requiere ticket aprobado y verificación visual en dispositivo.

---

## 5. QA en Dispositivo

Los hooks de QA permiten recorrer los 50 niveles por ADB sin intervención manual.

| Script | Uso |
| --- | --- |
| `scripts/qa_device_loop.sh` | Recorrido base |
| `scripts/qa_device_loop_v2.sh` | Recorrido con capturas |
| `scripts/qa_device_loop_v3.sh` | Recorrido completo N1-N50 con reporte |

Ejemplo:

```bash
SKIP_INSTALL=1 bash scripts/qa_device_loop_v3.sh 1
```

Salidas: `qa_recheck_report.txt`, `qa_run_stdout.txt` y capturas `haru_recheck_level_*.png`.

**Requisitos del script:**

- Dispositivo conectado y autorizado (`adb devices`).
- El script usa una dirección de dispositivo configurada al inicio; ajustarla a la IP/puerto local antes de ejecutar.
- No ejecutar en un dispositivo con datos reales del menor: el recorrido modifica estado de sesión.
- Los `testTag` de `ui/QaTags.kt` deben permanecer estables; cambiarlos rompe la automatización.

---

## 6. Receptores de Depuración

La app expone receptores para forzar estados del avatar durante el desarrollo:

```bash
adb shell am broadcast -a com.haru.math.SET_AVATAR_STATE --es state celebracion_nivel
adb shell am broadcast -a com.haru.math.RESET_AVATAR_STATE
```

**Advertencia de seguridad:** estos receptores están exportados en el manifiesto principal. No distribuir builds con ellos activos. Su reubicación a un manifiesto de `debug` es deuda pendiente.

---

## 7. Diagnóstico de Problemas

| Síntoma | Causa probable | Acción |
| --- | --- | --- |
| `SDK location not found` | Falta `sdk.dir` | Crear `local.properties` |
| `Unsupported class file major version` | JDK distinto de 17 | Configurar Gradle JDK 17 |
| `aapt2` falla por nombres con espacios | Assets no sincronizados | Ejecutar `./gradlew :app:assembleDebug` y revisar `syncHaruAvatar` |
| La voz no suena | Sin clave ElevenLabs o sin TTS | Revisar tarjeta Voz de Haru; la app debe caer a TTS nativo |
| Gemini no responde | Clave ausente, red o cuota | La lección debe seguir funcionando; revisar `voiceError` |
| El micrófono no escucha | Permiso `RECORD_AUDIO` denegado | Conceder permiso desde ajustes del sistema |
| `adb` no ve el dispositivo | Depuración USB desactivada | Activar opciones de desarrollador y autorizar |

---

## 8. Higiene del Entorno

- No commitear `local.properties`, `.gradle/`, `build/`, `app/build/`, keystores ni capturas con datos del menor.
- Antes de cada commit: `git status --short` y revisar que no aparezcan secretos.
- Los reportes de QA pueden contener rutas locales; no incluirlos si exponen información del entorno.

---

## 9. Laboratorio Multiplataforma (objetivo)

> Disponible a partir de la fase F1. Mientras tanto, aplican los comandos de la sección 3.

### 9.1 Requisitos adicionales

| Componente | Uso |
| --- | --- |
| Node.js 20+ | Servir el target Wasm en desarrollo |
| Navegador Chromium/Firefox | Pruebas del target web |
| Docker (opcional) | BFF y pruebas de integración |

### 9.2 Comandos

```bash
# Dominio y pruebas comunes
./gradlew :shared:allTests

# Android
./gradlew :androidApp:assembleDebug

# Web (Wasm)
./gradlew :webApp:compileKotlinWasmJs
./gradlew :webApp:wasmJsBrowserDevelopmentRun

# BFF
./gradlew :server:test
./gradlew :server:run
```

### 9.3 Variables del BFF

```properties
GEMINI_API_KEY=
ELEVENLABS_API_KEY=
ELEVENLABS_VOICE_ID=JBFqnCBsd6RMkjVDRZzb
CORS_ALLOWED_ORIGINS=http://localhost:8080
```

Las claves del BFF nunca se comparten con el cliente ni se incluyen en `local.properties` del proyecto Android.
