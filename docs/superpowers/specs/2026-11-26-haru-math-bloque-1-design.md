# Haru Math — Bloque 1: diseño

Fecha: 2026-11-26
Raíz del proyecto: `/home/savierjbeli/Documentos/profe haru/`

## Intención y por qué

App educativa infantil nativa de Android para practicar matemáticas con un flujo gamificado tipo Duolingo. Bloque 1 entrega la base completa y funcional: acceso parental, estética procedural, mapa de progresión, pizarra de trazo con andamiaje y avatar 2.5D flotante. El niño ve una app alegre y responsiva sin esperar a que el adulto importe modelos 3D ni descargas pesadas.

## Objetivos

- Proyecto Gradle nuevo, independiente, en la raíz indicada. Sin tocar `Atrium` ni `CensoApp`.
- Kotlin + Jetpack Compose, minSdk 26, targetSdk 34, **sin Google Play Services**.
- Arte 100 % procedural (Canvas / Path), sin imágenes externas en el bloque 1.
- Los cuatro módulos descritos, con separación real entre dominio, estado, UI y motores multimedia.
- Que arranque y se pueda usar sin API Key, sin modelo Live2D y sin modelo Vosk.

## No objetivos / anti-objetivos

- No implementar el bloque 2 (contenido curricular completo, servidor, progreso en la nube).
- No añadir dependencias de Google Play Services, ni aunque una librería las traiga de forma transitiva.
- No convertir la app en un juego con castigos: el rojo coral se usa como acento, nunca como error punitivo.
- No guardar el PIN en texto plano ni la API Key sin cifrar.

## Restricciones

- Java/Kotlin en el dispositivo: sin servidor propio en el bloque 1.
- La API Key de Gemini se introduce en el dispositivo; eso siempre es un riesgo si el APK se comparte. Se mitiga cifrándola con Android Keystore y documentando el riesgo.
- Live2D Cubism / Spine son runtimes propietarios; el usuario aportará modelos y SDK manualmente.
- El paquete `assets/avatar/avatar_engine.js` se entrega como contrato de puente, no como runtime propietario.

## Approaches considerados

### Raíz del proyecto

1. **Proyecto Gradle independiente en `profe haru/`** (elegido). Aísla versiones de Compose y no arriesga `CensoApp`.
2. Añadir un módulo dentro de `CensoApp/`. Descartado: acopla dos apps con dominios distintos.

### Reconocimiento de trazos

1. **Recognizer propio en Kotlin puro detrás de `StrokeRecognizer`** (elegido). Extrae features de los trazos normalizados (número de trazos, bucles, extremos, dirección, aspecto, posición relativa) y clasifica dígitos 0–9. Cero dependencias, funciona offline desde el primer arranque y es suficiente para trazos infantiles guiados. Precisión limitada: no reconoce caligrafía libre ni símbolos arbitrarios.
2. **TFLite empaquetado**: mejor precisión sin GMS, pero requiere un binario con licencia y rasterizar el trazo; además no hay modelo en el workspace. Queda como implementación futura del mismo puerto.
3. **ML Kit Digital Ink Recognition**: cumple el texto literal del encargo, pero `play-services-mlkit-digital-ink-recognition` **es Google Play Services** y descarga el recognizer. Incompatible con la restricción principal; se descarta.

### Render del avatar

1. **Engine procedural en Canvas + `AvatarModelAdapter`** (elegido). Siempre disponible, 60 FPS, sin assets. El adaptador permite enchufar Live2D/Spine después sin tocar la UI.
2. **WebView con `avatar_engine.js` gobernando un runtime Live2D/Spine**. Se conserva como adaptador opcional: el JS recibe parámetros (`ParamBreath`, `ParamEyeBallX/Y`, emociones, amplitud) mediante `evaluateJavascript`. No es la ruta por defecto porque requiere SDK/licencia y assets que aún no existen.
3. Rhino/J2V8 embebido. Descartado: peso y complejidad sin beneficio sobre WebView.

## Decisiones (calls del arquitecto, corregibles)

- Paquete base: `com.haru.math`. Un único `MainActivity` con `Navigation Compose`.
- Arquitectura por capas: `domain/` (modelos, interfaces de repositorio, casos de uso), `state/` (ViewModels + UiState inmutable), `ui/` (pantallas, componentes, tema), `graphics/` (arte procedural, motor de avatar, recognizer). Sin dependencias de `ui` hacia `graphics` salvo por interfaces.
- Persistencia: `androidx.datastore:datastore-preferences`. API Key cifrada con AES-GCM y clave en Android Keystore. PIN guardado como SHA-256 con sal aleatoria. Sin telemetría.
- Red: `HttpURLConnection` de JDK para el test de Gemini y ElevenLabs; sin OkHttp ni Retrofit en el bloque 1. Modelo de Gemini configurable por constante (por defecto `gemini-3.8-flash`).
- Voz: `TextToSpeech` nativo en español como fallback por defecto. Vosk se define detrás de `SpeechInput` con implementación noop hasta que se coloque un modelo en `assets/avatar/vosk/`.
- Gesto táctil del botón: `Modifier` propio con `graphicsLayer`/`drawBehind` que dibuja borde inferior de 4.dp y lo hunde al presionar.
- Animación: `AvatarEngine.tick(timeMillis, input)` produce un `AvatarFrame` inmutable; el Canvas solo dibuja. Esto mantiene la lógica testeable y desacoplada de Compose.
- Pruebas: JUnit locales para recognizer, PIN, progreso y motor de avatar. Sin tests de instrumentación en el bloque 1.

### Decisiones añadidas tras la revisión del diseño

- **Onboarding no es una jaula**: se muestra en el primer arranque y siempre que falte la API Key, pero incluye «Explorar sin clave». Así se cumple «sin API Key configurada → onboarding» y a la vez la app es usable offline; las lecciones de ejemplo se sirven desde `domain`. Motivo: no condenar al niño a una pantalla de adulto si el adulto no está.
- **Gemini se usa solo en «Probar Conexión con Haru»** en el bloque 1. «Pedir una Pista» entrega pistas locales por nivel y `ScaffoldLevel`. Motivo: el camino del niño sigue siendo offline y no hay que definir prompts con filtro de seguridad infantil todavía.
- **«Hablar con Haru» abre una hoja de escucha con `AudioRecord`** (amplitud real para lip-sync y feedback visual «Haru te escucha»). La transcripción aparece solo si hay modelo Vosk en `assets/avatar/vosk/`. Motivo: `android.speech.SpeechRecognizer` suele apoyarse en Google Play Services en muchos dispositivos y rompería la restricción principal.
- **ElevenLabs**: la configuración guarda API Key (con permiso `text_to_speech`) e ID de voz; endpoint `https://api.elevenlabs.io/v1/text-to-speech/{voiceId}`, modelo `eleven_flash_v2_5`, respuesta MP3 reproducida con `MediaPlayer`. Si falta clave, voz o hay error → `TextToSpeech` nativo en español. Motivo: define el contrato completo sin dejar un ajuste muerto.
- **Semántica de nodos**: una Lección se completa cuando «Comprobar» acepta el símbolo/cantidad interpretado frente al objetivo; el Laboratorio es práctica libre sin bloqueo; el Cofre se abre al completar la lección precedente; completar la lección desbloquea el siguiente nodo. Motivo: estas reglas son estructurales para `domain` y sus tests, aunque el temario concreto quede para el builder.
- **Lip-sync con TTS nativo**: `AvatarEngine.tick` recibe `mouthAmplitude: Float` en 0..1. Con TTS nativo se genera una envolvente determinista a partir del tiempo y la longitud del texto; la RMS real de PCM queda reservada para la ruta ElevenLabs. Motivo: `TextToSpeech` no expone amplitudes y el engine debe seguir siendo testeable.

## Estructura prevista

```
profe haru/
├── settings.gradle.kts, build.gradle.kts, gradle.properties
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/haru/math/
│       │   ├── MainActivity.kt
│       │   ├── domain/       (modelos, repositorios, casos de uso)
│       │   ├── state/        (ViewModels, UiState)
│       │   ├── ui/           (theme, onboarding, map, exercise, components)
│       │   └── graphics/     (ProceduralArt, TracingCanvas, StrokeRecognizer, AvatarEngine)
│       └── assets/avatar/    (avatar_engine.js; README de modelos opcionales)
└── docs/superpowers/specs/   (este documento)
```

## Módulos

### 1. Protocolo de inicio y control parental

`OnboardingScreen.kt`, `ParentalSettingsStore.kt`. Primera apertura o sin API Key → pantalla cálida: «¡Hola! Para despertar a Haru necesitas la ayuda de mamá, papá o un adulto». Botón grande que abre `https://aistudio.google.com/app/apikey` con `ACTION_VIEW`, guía visual de 3 pasos (abrir enlace → crear clave → pegarla), campo de clave, opción ElevenLabs con fallback a TTS nativo en español, botón «Probar Conexión con Haru» y PIN opcional de 4 dígitos que protege la configuración. Estados: `Idle`, `Validating`, `Connected`, `Error` con mensaje amable.

### 2. Estética procedural y mapa

`Theme.kt`, `ProceduralArtCanvas.kt`, `LevelMapScreen.kt`. Paleta exacta: verde `#58CC02`, azul `#1CB0F6`, naranja `#FF9600`, amarillo `#FFC800`, rojo coral `#FF4B4B`, fondos `#FFFFFF` / `#F7F7F7`. Esquinas 24–32.dp. Todo dibujado con `Path`/`draw*` (manzanas, estrellas, bloques de conteo, medallas, cofres, confeti, fondos). Mapa vertical sinuoso por unidades con banner de color; nodos circulares grandes: bloqueado gris, actual con halo pulsante, completado dorado; intercala Lección, Laboratorio del tema y Cofre. El estado de progreso viene de `domain`, no se dibuja a ojo.

### 3. Pizarra táctil con andamiaje

`TracingCanvas.kt`. Arriba el reto con objetos contables procedurales; centro pizarra amplia y redondeada. `ScaffoldLevel`: `FULL_TRACE` (silueta punteada + flechas direccionales en los primeros niveles), `FAINT_HINT` (sombra tenue / cajas de posición / raya de fracción), `FREE_DRAW` (pizarra limpia). Captura multitouch con `pointerInput`; burbuja discreta con el número interpretado en tiempo real; botones grandes «Borrar» y «Comprobar». `StrokeRecognizer` desacoplado del Composable.

### 4. Avatar 2.5D y motor de animaciones

`HaruAvatarWidget.kt`, `assets/avatar/avatar_engine.js`. Viewport fijo abajo a la derecha, recorte circular/flotante, transparente, sin tapar enunciado ni pizarra. Al tocar → menú radial con «Hablar con Haru», «Pedir una Pista», «Abrir Laboratorio». Engine procedural con capas parallax (torso, cabeza, cejas, ojos, boca), respiración `ParamBreath`, parpadeo natural, micro-balanceo, seguimiento ocular `ParamEyeBallX/Y` hacia el dedo del niño, emociones (euforia, `animo_curioso`, `empatia_suave`, `explicando`, `celebracion_nivel`) y lip-sync por amplitud. `avatar_engine.js` define el contrato de mensajes para el adaptador WebView opcional.

## Bloque 2 (añadido 2026-11-26)

El usuario confirmó la continuación con el bloque pedagógico. Se añaden cinco módulos sobre la misma arquitectura, sin cambiar las decisiones anteriores:

1. `CurriculumModels.kt` + `CurriculumRepository.kt`: 5 unidades, niveles 1.1–5.3 y laboratorios 1–5, con andamiaje FULL_TRACE → FAINT_HINT → FREE_DRAW y nodos de cofre intercalados.
2. `MathEvaluationEngine.kt`: generación determinista de ejercicios, `expectedResult`, `stepByStepBreakdown` y `ErrorDiagnosis` (CONFUSED_OPERATION, ORDER_OR_SIGN_ERROR, CARRY_OVER_ERROR, OFF_BY_ONE_GROUP, FRACTION_INVERTED, GENERAL_MISMATCH). Toda la aritmética es Kotlin local y exacta; Gemini nunca calcula.
3. `ContextualLabSheet.kt`: panel vinculado al tema del nivel actual, accesible desde el nodo del mapa y desde el menú radial del avatar; narración local determinista.
4. `HaruPromptBuilder.kt` + `GeminiTutorClient.kt`: system instruction con el estado en JSON, regla de cero spoilers, puente dedos/lápiz y respuestas de 2–3 frases con `[EMOCION:...]`.
5. `VoiceConversationController.kt`: pregunta por voz → Vosk (adaptador opcional con fallback) → Gemini → voz híbrida → lip-sync del avatar por amplitud.

Decisiones adicionales: la persistencia usa SharedPreferences cifrado con Android Keystore (sin DataStore, para minimizar dependencias); la UI usa Compose Material 2 1.6.8 con versiones fijadas; el módulo `graphics/` no depende de Android en el recognizer ni en el motor matemático, para poder testearlos en JVM.

## Anexo (2026-11-26): avatar artesanal importado automáticamente

El usuario fijó la ruta exacta `haru avatar/` en la raíz del proyecto. La tarea `syncHaruAvatar` del
módulo `app` (dependencia de `preBuild`) sincroniza esa carpeta con `app/src/main/assets/avatar/`,
respetando los espacios del path mediante `rootProject.file(...)` y normalizando los nombres de
archivo con espacio. Se excluyen `avatar_engine.js` y `README.md` para no sobrescribir el contrato.

El descubrimiento es dinámico, no un nombre harcodeado:

- `AvatarAssetDiscovery.scan()` recorre `assets/avatar/` y devuelve `modelPath`, `modelCandidates`,
  `hasRig` y el mapa `nombre -> ruta` de las piezas PNG.
- `avatar_engine.js` expone `loadModel(path)`, `detectModel(candidates)` y `runtimeClass()`; emite
  `modelLoaded` / `modelLoadFailed` y aplica cada `AvatarFrame` a los parámetros del modelo.
- `CubismAvatarHost` inyecta la lista de rutas al bridge y avisa al Compose si el modelo falla.

Prioridad de render en `HaruAvatarWidget`:

1. `.model3.json` + runtime Cubism → WebView Live2D.
2. `piezas_rig/*.png` → `PaperdollAvatar` (mismo `AvatarFrame`: respiración, mirada, parpadeo,
   cejas, inclinación y apertura de boca para lip-sync).
3. Fallback de emergencia → `drawAvatarFrame` en Canvas procedural.

Inspección real de la carpeta: 114 archivos, 5,3 MB, 111 PNG bajo `piezas_rig/`. **No hay**
`.model3.json`, `.moc3`, `.physics3.json`, `.cdi3.json`, `.motion3.json` ni `.exp3.json`. Por eso la
ruta 1 queda armada pero inactiva, y la ruta 2 es la que se ve hoy. El APK de debug pasó de
7,3 MB a 13 MB al empaquetar los assets.

## Prompt maestro (2026-11-26): capa visual y currículum detallado

Se adoptan literalmente los colores y la progresión del prompt maestro. Cambios respecto al diseño anterior:

- `Duolingo3DButton.kt` sustituye al botón anterior como implementación canónica (24.dp,
  sombra de 5.dp, `spring` elástico); `HaruButton` queda como alias.
- `TopStatusBar.kt` añade racha, estrellas, regreso y ajustes con puerta PIN reutilizable
  (`ParentalSettingsDialog`).
- `LevelMapScreen.kt` pasa de `Column + verticalScroll` a `LazyColumn`; los nodos son de 76.dp,
  con relieve 3D, color de unidad, anillo pulsante, etiqueta «¡EMPEZAR!» y corona en completados.
  Cada banner incluye «Guía rápida».
- `LessonScreen.kt` es la pantalla de nivel y muestra la consigna pedagógica exacta de cada
  una de las 14 lecciones antes del `ExerciseScreen`.
- Las unidades 4 y 5 cambian a púrpura `#CE82FF` y azul profundo `#2B70C9`; se renombran los
  niveles para coincidir con el prompt.
- `HaruEmotion` incorpora `celebracion_nivel`, con mapeo en `AvatarEngine`, TTS nativo, prompt
  de Gemini y en `avatar_engine.js`.
- `HaruAvatarCornerWidget.kt` fija el avatar en 145 × 165.dp. El bridge JS ejecuta
  `requestAnimationFrame` a 60 FPS para idle vivo cuando el modelo Live2D está cargado, cediendo
  el control a los frames nativos mientras llegan.

## Queda para el builder

- Nombre exacto del modelo de Gemini a usar en producción (el valor por defecto es una constante cambiable).
- Modelo `.tflite` si se decide activar esa ruta opcional.
- Licencia/SDK de Live2D o Spine y los assets `model3.json` / texturas que aportará el usuario.

## Actualización final (2026-11-26): 50 niveles, voz parental y Vosk offline

Las notas anteriores quedan matizadas por esta decisión final, que es la que rige el código actual:

- **Curriculum completo:** 5 unidades × 10 nodos = 50 niveles. Cada unidad tiene 8 lecciones,
  laboratorio en el nivel 9 y cofre en el 10. `LessonSpec.exerciseCount` fija 5–8 aciertos
  dinámicos antes de desbloquear el siguiente nodo. El mapa muestra la numeración global N1–N50.
- **Andamiaje exacto:** U1 N1–N5 `FULL_TRACE`, N6–N8 `FAINT_HINT`, N9–N10 `FREE_DRAW`;
  U2 N11–N13 `FULL_TRACE`, N14–N16 `FAINT_HINT`, N17–N20 `FREE_DRAW`; U3 N21–N22 `FULL_TRACE`,
  N23–N25 `FAINT_HINT`, N26–N30 `FREE_DRAW`; U4 N31–N32 `FAINT_HINT`, N33–N40 `FREE_DRAW`;
  U5 N41–N42 `FAINT_HINT`, N43–N50 `FREE_DRAW`.
- **Motor matemático:** `MathEvaluationEngine` genera las 40 lecciones de forma determinista
  (conteo, decenas, sumas, restas con llevada, negativos, tablas, reparto y fracciones). Gemini
  recibe el estado pero nunca el cálculo pendiente: solo pedagogía con `[EMOCION:...]`.
- **Onboarding y ajustes:** ya no existe «Explorar sin clave»; se exige `onboardingComplete`
  **y** clave de Gemini. `VoiceSettingsCard` se comparte entre el onboarding y
  `ParentalSettingsScreen` (dentro de `ParentalSettingsDialog` con PIN). Incluye selector
  `Voz del Sistema (Gratis)` / `Voz Neuronal ElevenLabs`, enlace a la consola de claves, campo
  `xi-api-key`, Voice ID con `JBFqnCBsd6RMkjVDRZzb` por defecto (modelo `eleven_flash_v2_5`
  aplicado por separado) y «Escuchar Prueba de Voz» con lip-sync del avatar.
- **`VoiceManager.kt`:** fachada de salida con fallback silencioso. Si no hay clave ElevenLabs,
  hay error de red o se agota la cuota, usa TTS nativo en español con `pitch` y `speechRate`
  derivados de la etiqueta emocional de Haru. Además expone `isSpeaking` para bloquear el micro.
- **Vosk offline:** se añade `com.alphacephei:vosk-android:0.3.47`. `VoskVoiceListener.kt`
  descomprime el modelo español desde assets o descarga `vosk-model-small-es-0.42.zip` en
  `Dispatchers.IO` y lo deja en `context.filesDir/vosk-model-es` mediante `StorageService.unpack`
  cuando el modelo viene empaquetado. Captura PCM 16-bit mono a 16 kHz solo por turnos
  (micrófono radial o tras la pregunta de Haru), nunca mientras `VoiceManager.isSpeaking`.
  Cierra a los 1.5 s de silencio, extrae `text` y lo envía con el contexto matemático a
  `GeminiTutorClient`. Si se deniega `RECORD_AUDIO`, solo se desactiva la voz; pizarra y pistas
  siguen igual.
- **Reconocimiento de tinta opcional:** los flags `-PenableMlKitInk=true` y
  `-PenableTfliteInk=true` son `false` por defecto. El APK normal no incluye Google Play
  Services; `InkRecognizers.optional(...)` usa reflexión y cae a `TemplateInkRecognizer`.
- **Avatar:** `HaruAvatarCornerWidget` mide 145 × 165.dp. Sigue sin haber `.model3.json`, así que
  la ruta jugable es el rig PNG de 111 piezas, con Live2D WebView lista para activarse cuando
  se aporten modelo y runtime.

Verificación final: `./gradlew :app:assembleDebug :app:testDebugUnitTest` → BUILD SUCCESSFUL
(24 tests). APK de debug: ~49 MB por las bibliotecas nativas de Vosk.
