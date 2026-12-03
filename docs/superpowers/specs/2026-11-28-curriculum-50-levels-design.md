# Diseño: Auditoría y refactor del currículo de 50 niveles

Fecha: 2026-11-28
Estado: aprobado e implementado

## Contexto

`CurriculumRepository.kt` genera 50 nodos (5 unidades × 10 niveles), pero usa tres
modelos distintos (`LessonSpec`, `LabSpec`, `ChestSpec`) y no expone un contrato único
por nivel. No existe `ExerciseGenerator.kt`: la generación vive en
`MathEvaluationEngine.generate(lesson, attempt)` y no coincide con la secuencia
pedagógica exacta N1–N50. `ExerciseViewModel` solo llama a `curriculum.lesson(...)`,
por lo que LAB y CHEST no tienen generación propia. `TracingCanvas.kt` no soporta
signo negativo ni escritura de fracciones.

## Decisión

Refactor integral: un único contrato `LevelSpec`, un generador explícito por nivel,
y verificación automática de 1.000 ejercicios. Se conserva `MathEvaluationEngine`
como motor de evaluación/diagnóstico, pero la generación pasa a `ExerciseGenerator`.

## Bloque A — Contrato estricto

Nuevos tipos en `CurriculumModels.kt`:

```kotlin
enum class NodeType { LESSON, LAB, CHEST_BOSS }
enum class VisualAidType { COUNTING_OBJECTS, PLACE_VALUE_BLOCKS, BALANCE_SCALE, NUMBER_LINE, ARRAY_GRID, FRACTION_PIE, NONE }
enum class PhysicalToolHint { USE_FINGERS, USE_PAPER_AND_PENCIL, MENTAL_VISUAL }

data class LevelSpec(
    val levelNumber: Int,          // 1..50 correlativos
    val unitId: Int,               // 1..5
    val nodeType: NodeType,
    val title: String,
    val pedagogicalGoal: String,   // se envía a Gemini en el JSON de contexto
    val scaffoldLevel: ScaffoldLevel,
    val exercisesRequired: Int,    // 5 / 1 / 8
    val visualAidType: VisualAidType,
    val physicalToolHint: PhysicalToolHint,
    val operation: Operation       // campo auxiliar para el generador
)
```

`NodeKind` se sustituye por `NodeType` en todo el código. `Operation` se amplía si hace
falta para representar conteo, valor posicional, suma, resta, multiplicación, división
y fracción (ya existe).

`CurriculumRepository.getAllLevels(): List<LevelSpec>` devolverá 50 instancias
**escritas una por una**, sin `map`/`repeat` que pueda ocultar duplicados. Se mantienen
`lesson(...)` y `levelSpec(...)` como accesos de compatibilidad para el ViewModel.

## Bloque B — Reglas exactas por nivel

`ExerciseGenerator.kt` expone:

```kotlin
fun generate(spec: LevelSpec, attempt: Int): Exercise
```

Implementa un `when (spec.levelNumber)` con las 50 reglas del usuario. Cada regla
fija: rango numérico, operación, scaffold, ayuda visual, herramienta física y forma
de presentación (`÷`, `/`, negativo, fracción). Usa `Random(seed)` determinista por
nivel e intento para que las pruebas sean reproducibles.

`MathEvaluationEngine.generate(spec, attempt)` delegará al generador y conservará
`evaluate(exercise, userAnswer)` con sus diagnósticos actuales.

`ExerciseViewModel` pasará a cargar `LevelSpec` (incluidos LAB y CHEST) y usará
`spec.exercisesRequired` como total de la lección. La ruta LAB/CHEST dejará de caer
en una lección genérica.

## Bloque C — Trazos negativos y fracciones

`TracingCanvas.kt`:

- Botón rápido `±` junto a `Borrar` que prefija/altera el signo de la respuesta.
- Cuando la respuesta esperada contenga `/`, mostrar dos recuadros (numerador y
  denominador) con la raya ya dibujada; cada recuadro acepta un dígito o número y
  se compone como `"a/b"`.
- El reconocimiento deja de limitarse a un solo dígito: habilita `-` y `/` según
  el tipo de respuesta.

`ExerciseViewModel.onStrokes` actualizará `answer` con la composición resultante
para que `evaluate` reciba `-2`, `-4`, `3/4`, etc.

## Bloque D — Suite de verificación

Nuevo `app/src/test/java/com/haru/math/CurriculumVerificationTest.kt`:

1. `getAllLevels().size == 50`; `levelNumber` = 1..50 sin huecos ni duplicados.
2. Cada unidad tiene 10 niveles; LAB en 9/19/29/39/49; CHEST_BOSS en
   10/20/30/40/50; `exercisesRequired` = 5/1/8 según tipo; campos no vacíos.
3. Para cada nivel, intentos 0..19 (1.000 ejercicios):
   - sin excepciones, sin `NaN`, sin división por cero;
   - `evaluate(exercise, exercise.expectedAnswer).isCorrect == true`;
   - N1..N22 sin resultados `< 0`;
   - N27 siempre `< 0`;
   - N41..N46 divisiones exactas (residuo 0, sin decimal).

Ejecución: `./gradlew :app:testDebugUnitTest --no-daemon` desde `/home/savierjbeli/Documentos/profe haru`.

## Alcance y riesgos

- Se tocan: `CurriculumModels.kt`, `CurriculumRepository.kt`, `MathEvaluationEngine.kt`,
  nuevo `ExerciseGenerator.kt`, `ExerciseViewModel.kt`, `TracingCanvas.kt`,
  `LessonScreen.kt` (si hace falta pasar el modo de respuesta),_tests existentes_ y
  la nueva suite.
- Riesgo principal: cambiar la firma de `generate` rompe tests/VM; se mitiga con una
  sobrecarga temporal `generate(LessonSpec, Int)` que delega al nuevo `LevelSpec`.
- No se modifica voz/avatar: el JSON de Gemini seguirá recibiendo el
  `pedagogicalGoal` del nivel cargado.

## Criterio de aceptación

`./gradlew :app:testDebugUnitTest --no-daemon` termina en `BUILD SUCCESSFUL` y la
nueva suite reporta 50 niveles y 1.000 ejercicios verificados al 100 %.
