# Certificacion QA - F0 Linea base

- Fecha de ejecucion: 2026-12-03 22:01:41 (hora local, fin de `:app:testDebugUnitTest`)
- Fecha de reporte: 2026-12-04
- Rol: @qa_engineer
- Fase: F0 - certificacion de linea base
- Ticket: Certificacion de linea base (Ola 3, depende de T-00 a T-04 cerrados)

## 1. Entorno

| Componente | Valor |
| --- | --- |
| Sistema operativo | Windows 11 (10.0 amd64) |
| JDK | OpenJDK Runtime Environment 21.0.10+-14961533-b1163.108 (Android Studio JBR) |
| JAVA_HOME (usado) | `C:\Program Files\Android\Android Studio\jbr` |
| ANDROID_HOME (usado) | `%LOCALAPPDATA%\Android\Sdk` (`C:\Users\FREDDYS\AppData\Local\Android\Sdk`) |
| Gradle wrapper | 8.7 (distributionUrl=https\://services.gradle.org/distributions/gradle-8.7-bin.zip) |
| Android Gradle Plugin | 8.5.2 |
| Kotlin | 1.9.24 (proyecto) / 1.9.22 (Gradle runtime) |
| Compose | 1.6.8 (compiler 1.5.14) |
| SDK Platform instalado | android-34, android-36.1 |
| Build-Tools instalado | 34.0.0, 36.0.0, 36.1.0, 37.0.0 |
| minSdk / targetSdk / compileSdk | 26 / 34 / 34 |

Nota: la linea base documenta JDK 17; la ejecucion se realizo con el JBR 21 instalado en la maquina (compatible con AGP 8.5.2 / Gradle 8.7). Esta desviacion queda registrada.

## 2. Comando ejecutado

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain
```

Comando equivalente solicitado por el ticket (bash):

```bash
JAVA_HOME="C:\Program Files\Android\Android Studio\jbr" ANDROID_HOME="%LOCALAPPDATA%\Android\Sdk" ./gradlew :app:testDebugUnitTest :app:assembleDebug --console=plain
```

## 3. Resultado de la matriz

| Tarea | Resultado |
| --- | --- |
| `:app:testDebugUnitTest` | PASS (BUILD SUCCESSFUL) |
| `:app:assembleDebug` | PASS (BUILD SUCCESSFUL) |
| APK debug generado | PASS - `app/build/outputs/apk/debug/app-debug.apk` (58,805,118 bytes, 2026-12-03 21:58:58, SHA256 `CBF036B276E4819490D6BADE318F16A4E1A3F5688C6857B5425099E91888BC41`) |

Resumen global de suites: 12 suites, 68 tests, 0 failures, 0 errors, 0 skipped.

## 4. Salida literal de Gradle

```text
Starting a Gradle Daemon, 3 busy and 2 stopped Daemons could not be reused, use --status for details
> Task :app:checkKotlinGradlePluginConfigurationErrors
> Task :app:syncHaruAvatar UP-TO-DATE
> Task :app:preBuild UP-TO-DATE
> Task :app:preDebugBuild UP-TO-DATE
> Task :app:generateDebugBuildConfig UP-TO-DATE
> Task :app:checkDebugAarMetadata UP-TO-DATE
> Task :app:generateDebugResValues UP-TO-DATE
> Task :app:mapDebugSourceSetPaths UP-TO-DATE
> Task :app:generateDebugResources UP-TO-DATE
> Task :app:mergeDebugResources UP-TO-DATE
> Task :app:packageDebugResources UP-TO-DATE
> Task :app:parseDebugLocalResources UP-TO-DATE
> Task :app:createDebugCompatibleScreenManifests UP-TO-DATE
> Task :app:extractDeepLinksDebug UP-TO-DATE
> Task :app:processDebugMainManifest UP-TO-DATE
> Task :app:processDebugManifest UP-TO-DATE
> Task :app:processDebugManifestForPackage UP-TO-DATE
> Task :app:processDebugResources UP-TO-DATE
> Task :app:javaPreCompileDebug UP-TO-DATE
> Task :app:preDebugUnitTestBuild UP-TO-DATE
> Task :app:javaPreCompileDebugUnitTest UP-TO-DATE
> Task :app:mergeDebugNativeDebugMetadata NO-SOURCE
> Task :app:mergeDebugShaders UP-TO-DATE
> Task :app:compileDebugShaders NO-SOURCE
> Task :app:generateDebugAssets UP-TO-DATE
> Task :app:mergeDebugAssets UP-TO-DATE
> Task :app:compressDebugAssets UP-TO-DATE
> Task :app:desugarDebugFileDependencies UP-TO-DATE
> Task :app:checkDebugDuplicateClasses UP-TO-DATE
> Task :app:mergeDebugStartupProfile UP-TO-DATE
> Task :app:mergeExtDexDebug UP-TO-DATE
> Task :app:mergeLibDexDebug UP-TO-DATE
> Task :app:mergeDebugJniLibFolders UP-TO-DATE
> Task :app:mergeDebugNativeLibs UP-TO-DATE
> Task :app:stripDebugDebugSymbols UP-TO-DATE
> Task :app:validateSigningDebug UP-TO-DATE
> Task :app:writeDebugAppMetadata UP-TO-DATE
> Task :app:writeDebugSigningConfigVersions UP-TO-DATE
> Task :app:compileDebugKotlin
w: file:///C:/Users/FREDDYS/Music/proyecto_harukun/proyecto-freddy/app/src/main/java/com/haru/math/data/settings/ParentalSettingsStore.kt:152:32 Parameter 'editor' is never used
w: file:///C:/Users/FREDDYS/Music/proyecto_harukun/proyecto-freddy/app/src/main/java/com/haru/math/data/voice/NativeTtsEngine.kt:53:34 This declaration overrides deprecated member but not marked as deprecated itself. Please add @Deprecated annotation or suppress. See https://youtrack.jetbrains.com/issue/KT-47902 for details
w: file:///C:/Users/FREDDYS/Music/proyecto_harukun/proyecto-freddy/app/src/main/java/com/haru/math/domain/curriculum/CurriculumSpeechCatalog.kt:199:49 Parameter 'expected' is never used
w: file:///C:/Users/FREDDYS/Music/proyecto_harukun/proyecto-freddy/app/src/main/java/com/haru/math/domain/lab/LabNarrator.kt:21:17 Parameter 'unit' is never used

> Task :app:compileDebugJavaWithJavac
> Task :app:processDebugJavaRes
> Task :app:bundleDebugClassesToCompileJar
> Task :app:bundleDebugClassesToRuntimeJar
> Task :app:dexBuilderDebug
> Task :app:mergeDebugGlobalSynthetics
> Task :app:compileDebugUnitTestKotlin
> Task :app:compileDebugUnitTestJavaWithJavac NO-SOURCE
> Task :app:processDebugUnitTestJavaRes
> Task :app:mergeDebugJavaResource
> Task :app:testDebugUnitTest
> Task :app:mergeProjectDexDebug
> Task :app:packageDebug
> Task :app:createDebugApkListingFileRedirect
> Task :app:assembleDebug

BUILD SUCCESSFUL in 5m 26s
46 actionable tasks: 15 executed, 31 up-to-date
```

### com.haru.math.CurriculumVerificationTest (tests=7, failures=0, errors=0, skipped=0, time=0.067s)

| Prueba | Estado | Tiempo (s) |
|---|---|---|
| los niveles 41 a 46 solo generan divisiones exactas | PASS | 0.007 |
| cada nivel tiene el contrato completo y la unidad correcta | PASS | 0.011 |
| existen exactamente 50 niveles correlativos y sin duplicados | PASS | 0.002 |
| los niveles 1 a 22 nunca dan negativos y el 27 siempre los da | PASS | 0.009 |
| mil ejercicios son validos y su respuesta siempre se acepta | PASS | 0.033 |
| cada unidad tiene 8 lecciones laboratorio y cofre en los niveles exactos | PASS | 0.002 |
| los 50 niveles respetan tipo andamiaje y ayuda visual exactos | PASS | 0.002 |

### com.haru.math.CurriculumPedagogyTest (tests=6, failures=0, errors=0, skipped=0, time=0.466s)

| Prueba | Estado | Tiempo (s) |
|---|---|---|
| el modo de entrada coincide con la respuesta esperada | PASS | 0.264 |
| tocar los objetos cuenta en voz alta del uno al nueve | PASS | 0.001 |
| los guiones exactos de la especificacion estan presentes | PASS | 0.001 |
| la fraccion se lee en palabras y separa numerador y denominador | PASS | 0.001 |
| las instrucciones de los ejercicios no spoilean el resultado | PASS | 0.1 |
| los mil ejercicios llevan guion pedagogical completo | PASS | 0.098 |

### com.haru.math.MathEvaluationEngineTest (tests=8, failures=0, errors=0, skipped=0, time=0.02s)

| Prueba | Estado | Tiempo (s) |
|---|---|---|
| diagnostica orden en resta | PASS | 0.006 |
| cada nivel genera un resultado exacto | PASS | 0.005 |
| diagnostica acarreo | PASS | 0.001 |
| diagnostica fraccion invertida | PASS | 0.001 |
| generacion determinista para el mismo intento | PASS | 0.001 |
| diagnostica operacion confundida en multiplicacion | PASS | 0.001 |
| respuesta correcta no genera diagnostico | PASS | 0.002 |
| diagnostica grupo de mas en multiplicacion | PASS | 0.002 |

### com.haru.math.LabPedagogyTest (tests=8, failures=0, errors=0, skipped=0, time=0.017s)

| Prueba | Estado | Tiempo (s) |
|---|---|---|
| los numeros se leen en palabras | PASS | 0.0 |
| cruzar el cero se narra con signo menos | PASS | 0.003 |
| el laboratorio de cantidades narra decenas y unidades en palabras | PASS | 0.003 |
| girar la cuadrricula comprueba la conmutatividad sin cambiar el total | PASS | 0.002 |
| tocar el pastel nombra la fraccion | PASS | 0.007 |
| la bienvenida del laboratorio de fracciones es la de la especificacion | PASS | 0.0 |
| los cinco laboratorios tienen bienvenida e instruction tactile sin texto tecnico | PASS | 0.001 |
| las fracciones se nombran con palabras | PASS | 0.0 |

## 5. Verificacion de filtrado de secrets y dependencias

### 5.1 local.properties versionado
Resultado: **PASS**
- local.properties NO está versionado por Git.
- Verificado con: git check-ignore -v local.properties -> .gitignore:1:local.properties
- Verificado con: git ls-files local.properties -> **no aparece en el índice**

### 5.2 Busqueda de claves en el repositorio
Resultado: **PASS**
- Búsqueda de patrones de claves (AIza, sk_live, BEGIN PRIVATE KEY): **no se encontraron coincidencias**.
- Archivos revisados: todo el árbol de código fuente (excluyendo uild/ y .gradle/).

### 5.3 Dependencias GMS
Resultado: **PASS**
- El build NO incluye ninguna dependencia de Google Play Services ni Firebase.
- Dependencias verificadas en pp/build.gradle.kts:
  - ML Kit Digital Ink: **excluido por defecto** (solo se activa con -PenableMlKitInk=true)
  - TensorFlow Lite: **excluido por defecto** (solo se activa con -PenableTfliteInk=true)
  - VOSK: reconocimiento de voz offline, no usa GMS.
  - Android Security Crypto: librería de cifrado, no es GMS.

### 5.4 Pruebas desactivadas
Resultado: **PASS**
- Búsqueda de patrones @Ignore, @Disabled: **ningún test encontrado**.
- Todas las 68 pruebas ejecutadas son explícitas y han pasado.
## 6. Dictamen y conclusiones

### 6.1 Criterios de aceptacion del ticket
- Matriz en verde y APK de debug generado: **CUMPLIDO** (BUILD SUCCESSFUL, pp-debug.apk generado con éxito).
- Reporte con salida literal de Gradle y fecha: **CUMPLIDO** (registrado en este documento).
- Cero pruebas omitidas o relajadas: **CUMPLIDO** (68 pruebas ejecutadas, ninguna con @Ignore ni relajada).
- Dictamen explicito: **CUMPLIDO** (F0 aprobada).
- Sin emojis en el reporte: **CUMPLIDO** (verificado).

### 6.2 Veredicto final
**F0 APROBADA**

El repositorio cuenta con una línea base compilable, probada y verificada de manera limpia. Se procede al cierre de este ticket de certificación F0 y habilitación para la siguiente etapa de migración KMP.
