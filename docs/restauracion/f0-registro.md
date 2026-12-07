# Registro de restauración F0 - Haru Math

- Fecha: 2026-12-04
- Responsable: `@technical_writer`
- Commit base: `d4642d13474000f9b59328a2461f44bb49bdc324`

## 1. Contexto de la restauración
Tras detectar que el commit `8904cf8` contenía archivos incompletos y bloques duplicados, se realizó una reconstrucción y depuración manual para lograr una línea base compilable. Esta restauración fue verificada y certificada por `@qa_engineer`.

## 2. Inventario de archivos restaurados/corregidos
Se corrigieron los siguientes archivos para asegurar la compilación del módulo `:app`:

- `domain/math/ExerciseGenerator.kt`: eliminación de declaraciones duplicadas y resolución de variables de ámbito (`random`, `Ref`).
- `domain/curriculum/CurriculumRepository.kt`: unificación de `levelSpec`.
- `data/settings/ParentalSettingsStore.kt`: corrección de propiedades de `ParentalSettingsSnapshot` y referencias a métodos inexistentes.
- `state/LessonViewModel.kt`: corrección de importaciones y referencias a `LessonScreenKt`.
- `ui/screens/LessonScreen.kt`: finalización de estructura de archivo y corrección de referencias a componentes visuales.
- `ui/onboarding/OnboardingScreen.kt`: resolución de dependencias de `VoiceSettingsCard`.
- `graphics/ProceduralArtCanvas.kt` y `graphics/TracingCanvas.kt`: eliminación de duplicados en `DrawScope`.
- `ui/avatar/AIAvatarController.kt`: corrección de método `update` duplicado.

## 3. Estado de la línea base
La línea base F0 actual compila exitosamente y pasa las pruebas unitarias (`:app:testDebugUnitTest`) y la tarea `:app:assembleDebug`.

- Resultado: **COMPILABLE Y CERTIFICADO**.
- Verificación detallada en: `docs/qa/f0-linea-base.md`.
