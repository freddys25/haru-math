# Certificacion QA - Vertical slice visual web (Compose Multiplatform)

- Fecha de ejecucion: 2026-12-09
- Rol: @qa_engineer
- Fase: F3 parcial (primer corte visual de UI compartida)
- Ticket: T-WEB-VISUAL-SLICE

## 1. Alcance

Primer corte vertical de interfaz compartida: se incorpora Compose Multiplatform a
`:shared` y `:webApp`, se monta `ComposeViewport` sobre `index.html` y se renderiza
en el navegador una pantalla raiz que consume `MapViewModel` con las cinco unidades
del curriculo y permite avanzar un nodo. El dominio matematico no cambia y sigue
siendo local y determinista.

## 2. Entorno

| Componente | Valor |
| --- | --- |
| Sistema operativo | Windows 11 (10.0 amd64) |
| JAVA_HOME | `C:\Program Files\Android\Android Studio\jbr` |
| Gradle wrapper | 8.7 |
| Kotlin | 2.0.21 |
| Compose Multiplatform | 1.7.1 |
| Ktor | 3.0.3 |
| Node | provisionado por el plugin Kotlin (`kotlinNodeJsSetup`) |
| Navegador de pruebas Wasm | Chrome Headless (Karma) |
| Navegador de verificacion manual | Chrome estable del sistema |

## 3. Cambios verificados

1. `shared/build.gradle.kts`: plugins `org.jetbrains.compose` y
   `org.jetbrains.kotlin.plugin.compose`; dependencias `compose.runtime`,
   `compose.foundation`, `compose.ui` y `compose.material3` en `commonMain`.
2. `shared/build.gradle.kts`: el target `wasmJs` pasa de `nodejs()` a
   `browser { testTask { useKarma { useChromeHeadless() } } }` porque el ejecutable
   de pruebas enlaza el runtime Skiko (Wasm) y Node no puede cargarlo.
3. `shared/commonMain/kotlin/com/haru/math/ui/HaruRootScreen.kt`: pantalla raiz
   compartida sin APIs de plataforma.
4. `webApp/src/wasmJsMain/kotlin/com/haru/math/webApp/Main.kt`: `ComposeViewport`
   con `@OptIn(ExperimentalComposeUiApi::class)` sobre el contenedor `composeTarget`.
5. `webApp/src/wasmJsMain/resources/index.html`: contenedor `#composeTarget` y
   carga de `webApp.js`.
6. `webApp/build.gradle.kts`: `outputFileName = "webApp.js"` para que el HTML
   referencie el bundle generado; plugins y dependencias Compose en `wasmJsMain`.

## 4. Comando ejecutado

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :shared:allTests :app:testDebugUnitTest :app:assembleDebug :webApp:compileKotlinWasmJs :server:test --console=plain
```

Resultado: `BUILD SUCCESSFUL`.

## 5. Resultados de pruebas

| Tarea | Pruebas | Fallos | Errores |
| --- | --- | --- | --- |
| `:shared:wasmJsBrowserTest` | 33 | 0 | 0 |
| `:app:testDebugUnitTest` | 110 | 0 | 0 |
| `:server:test` | 5 | 0 | 0 |

Detalle de `:shared:wasmJsBrowserTest`: `BffClientTest` (9),
`DomainParityCommonTest` (5), `ExerciseGeneratorTest` (2),
`SecureStoreCryptoTest` (4), `VoicePortsNodeSafetyTest` (5),
`PinHasherTest` (4), `Sha256Test` (4).

## 6. Verificacion en navegador

1. `./gradlew.bat :webApp:wasmJsBrowserDevelopmentRun` sirve en
   `http://localhost:8080/`.
2. `GET /` responde 200 con el `index.html` esperado.
3. `GET /webApp.js` responde 200 con el bundle generado (aprox. 4.1 MB en desarrollo).
4. Carga real en Chrome: canvas de Compose montado (826 x 766 px de buffer,
   551 x 511 px visibles), `#composeTarget` presente, sin errores de consola y sin
   peticiones con estado mayor o igual a 400. Recursos cargados: `webApp.js`,
   wasm de la aplicacion y wasm de Skiko.

## 7. Riesgos y notas

- La prueba Wasm requiere Chrome instalado en la maquina o en el agente de CI.
- `kotlin-js-store/` sigue ignorado por Git; el lock de npm se regenera en cada
  entorno y `kotlinStorePackageLock` puede exigir `kotlinUpgradePackageLock` tras
  cambiar dependencias npm.
- `:webApp` conserva `nodejs()` en su configuracion; hoy no tiene fuentes de prueba
  propias, pero un test futuro con Compose encontraria la misma limitacion de Skiko.
- El alcance cubre un corte visual; la paridad funcional de los 50 niveles, la PWA
  y la persistencia multiplataforma siguen en F3/F4.

## 8. Criterio de aceptacion

| Criterio | Estado |
| --- | --- |
| `:webApp:compileKotlinWasmJs` compila | Cumplido |
| El servidor de desarrollo sirve la pagina y el bundle | Cumplido |
| Compose renderiza UI real en el navegador | Cumplido |
| Matriz Android/web/servidor en verde | Cumplido |
| Sin emojis y sin APIs de plataforma en `commonMain` | Cumplido |
