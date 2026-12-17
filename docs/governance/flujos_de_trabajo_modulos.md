# Flujos de Trabajo y Reglas de Negocio por Módulo — Haru Math

Este documento es la especificación canónica de los módulos funcionales, sus flujos de extremo a extremo y las reglas de negocio (RN) del proyecto.

---

## Módulo 1: Onboarding y Ajustes Parentales (RF-01)

- **Propósito:** configurar claves opcionales, PIN parental y datos básicos del menor.
- **Rutas:** `ui/onboarding/OnboardingScreen.kt`, `ui/onboarding/ParentalSettingsScreen.kt`, `ui/onboarding/VoiceSettingsCard.kt`, `state/OnboardingViewModel.kt`, `data/settings/ParentalSettingsStore.kt`.
- **Flujo:**
  1. Primer arranque: solicita clave de Gemini (opcional), ofrece la tarjeta Voz de Haru (opcional) y permite crear un PIN de 4 dígitos.
  2. Los datos se guardan cifrados en `EncryptedSharedPreferences`.
  3. El acceso posterior a ajustes exige PIN mediante `ParentalSettingsDialog`.
- **Reglas:** RN-06, RN-07.
- **Criterio de aceptación:** sin clave de Gemini la app entra y funciona; el PIN se solicita antes de mostrar ajustes; las claves no aparecen en logs.

---

## Módulo 2: Currículo y Mapa de Niveles (RF-02)

- **Propósito:** presentar 5 unidades x 10 nodos = 50 niveles con estado de avance.
- **Rutas:** `domain/curriculum/CurriculumRepository.kt`, `CurriculumModels.kt`, `ui/map/LevelMapScreen.kt`, `state/MapViewModel.kt`.
- **Contrato:** `LevelSpec` único por nivel con `levelNumber` (1..50), `unitId` (1..5), `nodeType` (`LESSON`, `LAB`, `CHEST_BOSS`), objetivo pedagógico, `exercisesRequired`, ayuda visual y herramienta física.
- **Composición por unidad:** 8 lecciones + 1 laboratorio + 1 cofre.
- **Estados de nodo:** `LOCKED`, `AVAILABLE`, `COMPLETED`, `AVAILABLE_QA`.
- **Reglas:** RN-01, RN-05.
- **Criterio de aceptación:** 50 nodos únicos, sin duplicados ni huecos; el estado se deriva del progreso real salvo en modo QA.

---

## Módulo 3: Lección y Generación de Ejercicios (RF-03)

- **Propósito:** entregar la secuencia pedagógica exacta de cada nivel.
- **Rutas:** `domain/math/ExerciseGenerator.kt`, `domain/math/MathModels.kt`, `ui/screens/LessonScreen.kt`, `ui/exercise/ExerciseScreen.kt`, `state/ExerciseViewModel.kt`.
- **Contenido:** conteo, valor posicional, suma, resta, negativos, tablas de multiplicar, división y fracciones.
- **Flujo:** `LessonScreen` muestra la consigna literal -> `ExerciseViewModel` pide `LevelSpec` -> `ExerciseGenerator.generate(spec, attempt)` -> la UI presenta el ejercicio y la ayuda visual correspondiente.
- **Reglas:** RN-02, RN-03.
- **Criterio de aceptación:** mismo `(nivel, intento)` produce el mismo ejercicio; LAB y CHEST tienen generación propia; la pizarra soporta signo negativo y fracciones.

---

## Módulo 4: Evaluación y Diagnóstico (RF-04)

- **Propósito:** validar la respuesta y explicar el error con lenguaje infantil.
- **Rutas:** `domain/math/MathEvaluationEngine.kt`, `domain/math/PedagogicalExercisePayload.kt`, `domain/tutor/HaruPromptBuilder.kt`.
- **Flujo:** respuesta del menor -> evaluación local -> diagnóstico (`correcto`, `casi`, `incorrecto`, tipo de error) -> construcción de contexto pedagógico -> tutor (si hay red) o mensaje local.
- **Reglas:** RN-03. La respuesta correcta nunca se envía a Gemini.
- **Criterio de aceptación:** evaluación correcta para respuesta válida, vacía, negativa y fraccionaria; el prompt remoto no contiene la solución.

---

## Módulo 5: Laboratorio y Cofre (RF-05)

- **Propósito:** cerrar cada unidad con una actividad guiada y una recompensa.
- **Rutas:** `domain/lab/LabNarrator.kt`, `ui/lab/ContextualLabSheet.kt`, `state/LabViewModel.kt`, `domain/curriculum/CurriculumSpeechCatalog.kt`.
- **Flujo:** el nodo LAB abre una hoja contextual con narración local; el nodo CHEST cierra la unidad con emoción `celebracion_nivel`.
- **Reglas:** RN-01, RN-08.
- **Criterio de aceptación:** laboratorio y cofre no caen en una lección genérica; la narración funciona sin red.

---

## Módulo 6: Tutor, Voz y Conversación (RF-06)

- **Propósito:** acompañar al menor con pedagogía conversacional y voz.
- **Rutas:** `domain/tutor/HaruPromptBuilder.kt`, `TutorModels.kt`, `VoicePorts.kt`, `data/tutor/GeminiTutorClient.kt`, `data/voice/VoiceManager.kt`, `VoskVoiceListener.kt`, `ElevenLabsTtsClient.kt`, `NativeTtsEngine.kt`, `state/VoiceConversationController.kt`.
- **Flujo de salida:** texto pedagógico -> `VoiceManager` -> ElevenLabs si está configurado -> fallback silencioso a TTS nativo con `pitch`/`speechRate` según `[EMOCION:...]`.
- **Flujo de entrada:** micrófono radial o fin de pregunta -> Vosk (offline) -> texto + contexto matemático -> Gemini -> respuesta -> voz.
- **Reglas:** RN-03, RN-04, RN-09.
- **Criterio de aceptación:** sin clave, sin red o sin cuota la app sigue funcionando con TTS nativo; nunca se captura audio mientras el TTS habla; el audio no se persiste.

---

## Módulo 7: Avatar y Gráficos (RF-07)

- **Propósito:** dar identidad visual y retroalimentación emocional.
- **Rutas:** `ui/avatar/HaruAvatarCornerWidget.kt`, `HaruAvatar25D.kt`, `PaperdollAvatar.kt`, `data/avatar/AvatarAssetDiscovery.kt`, `CubismAvatarHost.kt`, `graphics/avatar/AvatarEngine.kt`, `AvatarFrameMapper.kt`, `graphics/ProceduralArtCanvas.kt`, `TracingCanvas.kt`.
- **Cascada de avatar:** (1) Live2D/Cubism si hay `*.model3.json` y runtime; (2) rig PNG por piezas en `avatar/piezas_rig/`; (3) Canvas procedural de emergencia.
- **Reglas:** RN-09, RN-10.
- **Criterio de aceptación:** la app nunca queda sin avatar; el lip-sync responde a la voz; el motor procedural mantiene 60 FPS como fallback.

---

## Módulo 8: Progreso y Modo QA (RF-08)

- **Propósito:** registrar avance y permitir pruebas controladas por un adulto.
- **Rutas:** `domain/progress/ProgressRepository.kt`, `data/settings/ParentalSettingsStore.kt`, `ui/screens/` (panel parental), `ui/QaTags.kt`.
- **Flujo real:** `InMemoryProgressRepository` guarda nodos completados en memoria; `MapViewModel` deriva `LOCKED`/`AVAILABLE`/`COMPLETED`.
- **Modo QA:** `isDeveloperUnlockEnabled` es `MutableStateFlow` de proceso; al activarlo, `CurriculumRepository` devuelve `AVAILABLE_QA` para N1-N50; al desactivarlo, se recalcula el estado real; al reiniciar, vuelve a `false`.
- **Reglas:** RN-05, RN-06, RN-10.
- **Criterio de aceptación:** activar y desactivar QA deja el progreso exactamente como estaba; QA no marca nodos como completados; sin PIN no se accede al modo QA.

---

## Reglas de Negocio

| Regla | Enunciado |
| --- | --- |
| RN-01 | El currículo tiene exactamente 50 niveles: 5 unidades x 10 nodos (8 lecciones + laboratorio + cofre). |
| RN-02 | La generación de ejercicios es local, determinista y reproducible por `(nivel, intento)`. |
| RN-03 | La evaluación y la respuesta correcta son locales; Gemini solo produce pedagogía y nunca calcula. |
| RN-04 | La voz degrada en silencio: ElevenLabs -> TTS nativo; sin red o sin clave la app sigue operativa. |
| RN-05 | El modo QA es efímero, no persistente y no altera el progreso real. |
| RN-06 | Los ajustes parentales y el modo QA exigen PIN. |
| RN-07 | Las claves de API se guardan cifradas y nunca se registran ni se commitean. |
| RN-08 | El APK por defecto no incluye Google Play Services. |
| RN-09 | El avatar siempre tiene un fallback: Live2D -> rig PNG -> Canvas procedural. |
| RN-10 | Ninguna función opcional (red, voz, avatar) puede impedir el uso del núcleo matemático. |

---

## Módulo 9: Web y BFF (RF-09, objetivo multiplataforma)

- **Propósito:** ofrecer la misma experiencia en navegador sin duplicar el dominio y sin exponer claves.
- **Rutas objetivo:** `webApp/`, `shared/src/wasmJsMain/`, `server/`.
- **Flujo:** navegador (Wasm) -> `POST /tutor` o `POST /tts` en el BFF -> proveedor -> respuesta -> UI.
- **Reglas:** RN-03, RN-07, RN-10 y las nuevas reglas web:
  - RNW-01: el cliente nunca conoce claves de proveedores.
  - RNW-02: CORS restringido y cuotas por IP/sesión.
  - RNW-03: sin datos del menor en logs, métricas o service worker.
  - RNW-04: el BFF no calcula matemáticas ni recibe la respuesta correcta.
- **Criterio de aceptación:** 50 niveles jugables en navegador, sin claves en el bundle, con voz y pizarra degradando de forma segura.
