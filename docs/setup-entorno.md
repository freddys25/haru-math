# Entorno de compilacion reproducible (F0)

Documento operativo para reproducir el build de Haru Math desde un clon limpio.
Aplica a la etapa actual de modulo unico `:app`; a partir de F1 se anadiran los
modulos `:shared`, `:androidApp`, `:webApp` y `:server`.

## 1. Requisitos

| Componente | Version | Fuente de verdad |
| --- | --- | --- |
| JDK | 17 (Android Studio JBR o Temurin 17) | `java -version` |
| Gradle | 8.7 (wrapper versionado) | `gradle/wrapper/gradle-wrapper.properties` |
| Android Gradle Plugin | 8.5.2 | `build.gradle.kts` |
| Kotlin | 1.9.24 | `build.gradle.kts` |
| Compose | 1.6.8 | `app/build.gradle.kts` |
| Compose Compiler | 1.5.14 | `app/build.gradle.kts` |
| Android SDK Platform | 34 | SDK Manager |
| Android Build-Tools | 34.0.0 | SDK Manager |
| minSdk / targetSdk / compileSdk | 26 / 34 / 34 | `app/build.gradle.kts` |

JDK 17 es la linea base. Gradle 8.7 y AGP 8.5.2 tambien pueden ejecutarse con
JDK 21, pero cualquier verificacion que se registre como F0 debe indicar la
version exacta de Java usada.

## 2. Instalacion del SDK

Instala Android Studio y, desde el SDK Manager, estos paquetes:

```text
platforms;android-34
build-tools;34.0.0
platform-tools
```

Tambien se pueden instalar por linea de comandos:

```bash
sdkmanager "platforms;android-34" "build-tools;34.0.0" "platform-tools"
```

Verifica que el SDK contiene la plataforma y las build-tools esperadas:

```bash
ls "$ANDROID_HOME/platforms"
ls "$ANDROID_HOME/build-tools"
```

## 3. Variables de entorno

El build necesita `JAVA_HOME` y `ANDROID_HOME`. `ANDROID_SDK_ROOT` se mantiene
como alias por compatibilidad con herramientas antiguas.

### Windows PowerShell

Para la sesion actual:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$env:Path = "$env:JAVA_HOME\bin;" + $env:Path
```

Para que persista en nuevas terminales:

```powershell
setx JAVA_HOME "C:\Program Files\Android\Android Studio\jbr"
setx ANDROID_HOME "%LOCALAPPDATA%\Android\Sdk"
setx ANDROID_SDK_ROOT "%LOCALAPPDATA%\Android\Sdk"
```

Agrega `%JAVA_HOME%\bin` al `Path` del usuario. Abre una terminal nueva y
comprueba:

```powershell
java -version
$env:ANDROID_HOME
```

### macOS

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
```

### Linux

```bash
export JAVA_HOME="$HOME/android-studio/jbr"
export ANDROID_HOME="$HOME/Android/Sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
```

### Alternativa: local.properties

Android Studio crea `local.properties` con la ruta del SDK. Si lo creas a mano:

```properties
sdk.dir=C:/Users/<usuario>/AppData/Local/Android/Sdk
```

`local.properties` esta ignorado por Git y no debe commitearse. La variable
`ANDROID_HOME` tiene prioridad operativa si el archivo no existe.

## 4. Secretos y claves

Las claves de Gemini y ElevenLabs son opcionales para compilar y para ejecutar
la app: sin ellas se usa la pedagogia local y el TTS del sistema.

Fuentes permitidas:

1. Onboarding o ajustes parentales de la app (**fuente recomendada**). Las
   claves se cifran con Android Keystore.
2. `local.properties` para desarrollo local, con estas propiedades:

```properties
HARU_GEMINI_API_KEY=
HARU_ELEVENLABS_API_KEY=
HARU_ELEVENLABS_VOICE_ID=
```

Advertencia: los valores de `local.properties` se embeben en `BuildConfig` y
quedan dentro del APK de debug. No uses esta fuente para releases ni para
distribuir el APK.

Reglas obligatorias:

- `local.properties`, `*.keystore`, `*.jks`, `keystore.properties`, `*.p12` y
  `*.pem` estan en `.gitignore`.
- No commits, documentos, capturas, issues ni logs con claves, tokens,
  cabeceras `x-goog-api-key` o `xi-api-key`.
- La firma de release vive fuera del repositorio y usa secretos de CI.
- Si una clave se expone, se considera comprometida y debe rotarse antes de
  continuar.

Verificacion de higiene antes de cada commit:

```bash
git check-ignore -v local.properties
git ls-files --error-unmatch local.properties
git status --short
git diff --cached
```

El primer comando debe mostrar la regla de `.gitignore`. El segundo debe fallar
con `did not match any file(s) known to git`. El estado debe contener solo
archivos intencionales.

## 5. Verificacion desde un clon limpio

```bash
git clone https://github.com/freddys25/haru-math.git
cd haru-math
git status --short
```

El estado debe estar vacio. Configura `JAVA_HOME` y `ANDROID_HOME` como se
indica en la seccion 3 y ejecuta:

```bash
./gradlew --version
./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon --console=plain
```

En Windows:

```powershell
.\gradlew.bat --version
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon --console=plain
```

`./gradlew --version` debe informar Gradle 8.7 y la JVM configurada. El build
debe terminar con `BUILD SUCCESSFUL` y generar:

| Artefacto | Ruta |
| --- | --- |
| APK de debug | `app/build/outputs/apk/debug/app-debug.apk` |
| Reporte HTML de pruebas | `app/build/reports/tests/testDebugUnitTest/index.html` |
| Resultados XML de pruebas | `app/build/test-results/testDebugUnitTest/` |

La primera ejecucion descarga dependencias de Gradle y Maven. No requiere
claves reales de Gemini ni de ElevenLabs. Las dependencias opcionales de ML Kit
y TFLite siguen desactivadas por defecto.

## 6. Coherencia de versiones

| Combinacion | Estado | Evidencia |
| --- | --- | --- |
| Gradle 8.7 + AGP 8.5.2 | Coherente; AGP 8.5 exige Gradle 8.7 o superior y JDK 17 | `gradle-wrapper.properties`, `build.gradle.kts` |
| Kotlin 1.9.24 + Compose Compiler 1.5.14 | Coherente; es el compilador publicado para Kotlin 1.9.24 | `build.gradle.kts`, `app/build.gradle.kts` |
| Compose 1.6.8 (runtime, UI, material) | Coherente; version explicita sin BOM | `app/build.gradle.kts` |
| Java 17 source/target + jvmTarget 17 | Coherente con el JDK de la linea base | `app/build.gradle.kts` |
| SDK 34 + Build-Tools 34.0.0 | Coherente con `compileSdk 34` | `app/build.gradle.kts` |

No existe hoy `gradle/libs.versions.toml`: las versiones se declaran en los
archivos anteriores. Si se introduce un catalogo de versiones, debe conservar
estos valores y actualizar esta tabla en el mismo cambio. Un cambio de Kotlin,
AGP o Compose requiere ADR en `docs/decisions/` segun
`.antigravity/conventions.md`.

## 7. Etiqueta de linea base

La etiqueta `f0-linea-base` solo se crea sobre un commit que haya superado la
verificacion completa. Nunca sobre un arbol de trabajo sucio.

```bash
git status --short
git log -1 --format="%H %s"
./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon --console=plain
git tag -a f0-linea-base -m "F0: linea base verificada"
git show --no-patch --format="%H%n%d%n%s" f0-linea-base
git tag --list f0-linea-base
```

La etiqueta es local. No se publica con `git push` sin confirmacion explicita
del usuario. Prohibido `git push --force` sobre `main` y prohibido reescribir
historial compartido.

## 8. Problemas frecuentes

| Sintoma | Causa probable | Solucion |
| --- | --- | --- |
| `JAVA_HOME is not set` | Variable ausente en la terminal | Configurar y abrir terminal nueva |
| `SDK location not found` | `ANDROID_HOME` vacio y sin `local.properties` | Configurar `ANDROID_HOME` o crear `local.properties` |
| `Unsupported class file major version` | JVM distinta a la soportada | Usar JDK 17 |
| `Permission denied: ./gradlew` | Falta bit de ejecucion | `chmod +x gradlew` |
| Dependencias corruptas | Cache local inconsistente | `./gradlew --stop` y borrar solo `.gradle/` y `app/build/` |

## 9. Registro de verificacion

Este registro es una foto del 2026-12-03. Si el estado del build cambia, se
actualiza esta seccion y se repite la verificacion antes de etiquetar.

Fecha: 2026-12-03. Plataforma: Windows.

| Dato | Valor verificado |
| --- | --- |
| JDK | JetBrains Runtime 21.0.10 (Android Studio JBR). La linea base documentada es JDK 17; se uso 21 por ser el JBR instalado en la maquina de verificacion. |
| Android SDK | `platforms;android-34`, `build-tools;34.0.0`, `platform-tools` |
| Gradle wrapper | 8.7 |
| AGP / Kotlin / Compose | 8.5.2 / 1.9.24 / 1.6.8 |
| `local.properties` | Ausente del indice de Git y presente en `.gitignore` |
| Comando | `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon --console=plain` |
| Resultado | **FALLO** en `:app:compileDebugKotlin` |

Errores de compilacion vigentes al registrar este documento:

- `state/LessonViewModel.kt`: import dentro de una funcion, referencia a
  `LessonScreenKt.loadLessonState` y simbolos sin resolver (`generateExercise`,
  `promptBuilder`).
- `ui/onboarding/OnboardingScreen.kt`: imports rotos (`store`,
  `VoiceSettingsCard`) y APIs de Compose no disponibles.
- `ui/screens/LessonScreen.kt`: archivo truncado y referencias a
  `PedagogicalCoach`, `drawConfetti` y `ExerciseScreen` que no existen.

Consecuencia: no se crea la etiqueta `f0-linea-base` hasta que exista un commit
en verde. El detalle de la revision F0 vive en `.antigravity/multiplataforma.md`,
seccion 9.

## 10. Referencias

- `.antigravity/multiplataforma.md`: fases F0 a F8 y criterio de salida de F0.
- `.antigravity/security.md`: gestion de claves y secretos.
- `.antigravity/conventions.md`: versiones, Git y documentacion.
- `.antigravity/agents/devops_engineer.md`: jurisdiccion de build y CI.
