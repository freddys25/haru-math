# Diseño: Modo de Prueba / Desbloqueo Temporal de Niveles (QA Mode)

Fecha: 2026-11-28
Estado: aprobado e implementado; verificado con `:app:testDebugUnitTest` y `:app:assembleDebug`

## Intento

Permitir a un adulto, desde el panel parental protegido por PIN, abrir cualquiera de
los 50 niveles en el dispositivo para probarlos sin borrar ni alterar el progreso
real del niño. Al apagar el modo, el mapa debe volver exactamente a su estado anterior.

## Hallazgos y restricciones

- No existe `highestCompletedLevel` en disco: el progreso real es
  `InMemoryProgressRepository`, un conjunto de ids completados.
- `MapViewModel` calcula hoy `LOCKED/CURRENT/COMPLETED` leyendo ese progreso.
- `ParentalSettingsDialog` ya pide PIN antes de mostrar `ParentalSettingsScreen`.
- `LevelMapScreen` solo permite tocar nodos cuyo estado visual no sea `LOCKED`.
- La navegación real usa `Screen.Exercise(levelIdRaw)`; internamente se traduce el
  número global N1–N50 a `LevelId.raw`.

## Goals

- Bandera `isDeveloperUnlockEnabled: StateFlow<Boolean>` en `ParentalSettingsStore`,
  `false` por defecto y sin persistencia en `SharedPreferences`.
- `CurriculumRepository.getLevelState(levelNumber)` devuelve `AVAILABLE_QA` para
  N1–N50 mientras la bandera esté activa.
- Al desactivarla, se recalcula el estado real desde el progreso existente.
- Tarjeta “Herramientas de Prueba (QA)” al final del panel parental con switch y
  salto directo a nivel.
- Píldora discreta en el mapa mientras QA esté activo.

## Non-goals / anti-goals

- No guardar el modo QA en disco.
- No borrar, reordenar ni reescribir el progreso real.
- No permitir el acceso al panel QA sin pasar por el PIN existente.
- No convertir los niveles QA en “completados” automáticamente.

## Approaches considerados

1. **Bandera temporal en memoria (elegido)**: `MutableStateFlow` en el store,
   inyectado en repositorio y view models. Cumple el contrato
   `getLevelState(levelNumber)` y se apaga al reiniciar la app.
2. **Bandera persistida**: sobrevive reinicios, pero puede dejar QA activo por
   accidente; contradice “desbloqueo temporal”.
3. **Estado local de UI**: menos cambios, pero no permite centralizar
   `AVAILABLE_QA` ni coordinar dialogo, mapa y salto directo de forma fiable.

## Diseño

### 1. Estado no destructivo

`ParentalSettingsStore`:

```kotlin
private val _isDeveloperUnlockEnabled = MutableStateFlow(false)
val isDeveloperUnlockEnabled: StateFlow<Boolean> = _isDeveloperUnlockEnabled.asStateFlow()

fun setDeveloperUnlockEnabled(enabled: Boolean) { _isDeveloperUnlockEnabled.value = enabled }
```

Sin entrada en `ParentalSettingsSnapshot` ni clave en preferencias: es memoria de
proceso. El progreso real sigue en `ProgressRepository` y no se modifica.

`CurriculumRepository` recibe `progress: ProgressRepository?` y la misma
`StateFlow<Boolean>`:

```kotlin
enum class LevelAccessState { LOCKED, AVAILABLE, COMPLETED, AVAILABLE_QA }

fun getLevelState(levelNumber: Int): LevelAccessState
```

Reglas:

- Si `isDeveloperUnlockEnabled.value == true` → `AVAILABLE_QA` para 1..50.
- Si no existe el nivel → `LOCKED`.
- Si el nodo correspondiente está completado → `COMPLETED`.
- Si no tiene predecesor, el predecesor no es lección, o el predecesor está
  completado → `AVAILABLE`.
- En cualquier otro caso → `LOCKED`.

Esto replica la lógica actual de desbloqueo sin duplicarla en el mapa.

### 2. Mapa

`NodeVisualState` gana `AVAILABLE_QA`. `MapViewModel`:

- Recibe la misma `StateFlow` y mantiene `MapUiState.qaUnlocked` actualizado.
- `nodeState(node)` traduce `LevelAccessState` → `NodeVisualState`.
- `isUnlocked(nodeId)` usa `getLevelState` para que el clic siga funcionando.

`LevelMapScreen`:

- Píldora superior: `MODO PRUEBA: 50 NIVELES ABIERTOS`, morada con texto blanco.
- Nodos `AVAILABLE_QA` en morada, con etiqueta corta `ABRIR QA`.
- Como `AVAILABLE_QA != LOCKED`, cualquier nodo gris se puede tocar.

### 3. Panel parental

`OnboardingUiState` gana `qaUnlocked`. `OnboardingViewModel`:

- Siembra el valor desde el store y lo observa.
- `setDeveloperUnlockEnabled(Boolean)` actualiza store y estado.

`ParentalSettingsScreen` recibe `levels`, `qaUnlocked`, `onQaUnlockChange` y
`onOpenLevelNow`. Añade al final:

- Tarjeta redondeada “Herramientas de Prueba (QA)”.
- `Switch` con etiqueta “Desbloquear los 50 niveles temporalmente”.
- Selector desplegable con `N1`–`N50`, mostrando unidad, título y
  `ScaffoldLevel`; valor inicial `N1`.
- Botón 3D “Abrir Nivel Ahora”.

`ParentalSettingsDialog` propaga los callbacks. `HaruMathApp` traduce el número
elegido a `LevelId.raw`, carga el ejercicio, navega a `Screen.Exercise` y cierra
el dialogo. No pasa por el mapa.

## Verificación

- Nuevo `QaModeTest`: estado inicial, QA abre 1..50, apagar restaura el progreso
  previo, y marcar un nodo como completado no se pierde.
- `./gradlew :app:testDebugUnitTest --no-daemon`
- `./gradlew :app:assembleDebug --no-daemon`

## Criterio de aceptación

Con PIN o sin él, desde ajustes se puede activar QA, tocar cualquier nodo del
mapa o saltar directamente a N1–N50; al desactivar QA el mapa vuelve a mostrar
exactamente el progreso anterior y la suite unitaria sigue en verde.
