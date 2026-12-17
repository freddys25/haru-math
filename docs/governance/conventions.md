# Convenciones de Código y Estándares Técnicos — Haru Math

## 1. Reglas Globales

1. **CERO EMOJIS (0%).** Prohibido en código, comentarios, commits, documentación, UI y respuestas. En la interfaz se usan iconos vectoriales (`Icons.*`) o arte procedural.
2. **Idioma.** Nombres de código en inglés; textos visibles al usuario, comentarios de negocio y documentación en español.
3. **Sin lógica de negocio en la UI.** Las pantallas Compose observan estado y emiten eventos; los cálculos viven en `domain/`.
4. **Sin dependencias nuevas sin justificación.** Toda librería añadida debe declarar motivo, tamaño y que no arrastra Google Play Services.
5. **Sin `TODO` sin ticket.** Todo pendiente debe referenciar un issue o quedar registrado en el reporte de QA.

---

## 2. Kotlin

### 2.1 Nomenclatura

| Elemento | Convención | Ejemplo |
| --- | --- | --- |
| Paquetes | `lowercase`, sin guiones | `com.haru.math.domain.math` |
| Clases, interfaces, objetos | `PascalCase` | `ExerciseGenerator`, `ProgressRepository` |
| Funciones y propiedades | `camelCase` | `generate`, `isComplete` |
| Constantes | `UPPER_SNAKE_CASE` | `MAX_ATTEMPTS`, `DEFAULT_VOICE_ID` |
| Composables | `PascalCase` | `HaruButton`, `LevelMapScreen` |
| Archivos | Igual al tipo principal | `MathEvaluationEngine.kt` |

### 2.2 Tipado y estado

- Prohibido `Any`, casts inseguros (`as`) y `!!` salvo invariante demostrable y comentada.
- Preferir `val` sobre `var`; inmutabilidad por defecto en modelos de dominio.
- Usar `data class` para modelos y `sealed interface`/`sealed class` para estados y resultados.
- Prohibido `GlobalScope`. El estado asíncrono usa `viewModelScope` o el `CoroutineScope` de `AppContainer`.
- Los flujos expuestos a la UI son `StateFlow`; las mutaciones quedan privadas (`MutableStateFlow`).

### 2.3 Dominio determinista

- La generación de ejercicios recibe semilla explícita: `Random(seed)`, derivada de nivel e intento.
- Prohibido `Random.Default`, `System.currentTimeMillis()` o `LocalDate.now()` dentro de `domain/math` y `domain/curriculum`.
- Las funciones de dominio deben ser puras y testeables sin Android.

---

## 3. Jetpack Compose

- Componentes funcionales con `@Composable`; sin herencia de vistas.
- Estado elevado: el composable recibe datos y callbacks, no instancia ViewModels salvo en el punto de entrada de pantalla.
- Usar `remember`/`rememberSaveable` solo para estado efímero de UI.
- Claves estables en listas (`key = { it.id }`) y `LazyColumn` para listas largas como el mapa.
- Sin `Modifier` duplicados ni cadenas de tamaño mágicas: los valores visuales recurrentes viven en `ui/theme/`.
- Accesibilidad mínima: `contentDescription` en iconos accionables y áreas táctiles de al menos 48.dp.

### 3.1 Sistema visual

- Paleta canónica: verde `#58CC02`, azul `#1CB0F6`, naranja `#FF9600`, amarillo `#FFC800`, coral `#FF4B4B`, púrpura `#CE82FF`, azul profundo `#2B70C9`, fondo `#F7F9FA`.
- Botón canónico: `Duolingo3DButton` (esquina 24.dp, sombra inferior sólida de 5.dp, hundimiento elástico). `HaruButton` es alias retrocompatible.
- Estados del nodo del mapa: `LOCKED` gris `#E5E5E5`, `CURRENT` color de unidad con anillo pulsante, `COMPLETED` dorado con corona.

---

## 4. Arquitectura y dependencias

- `domain/` no importa `android.*`, `androidx.*`, `data/`, `ui/`, `graphics/` ni `state/`.
- `data/` puede depender de `domain/`, nunca de `ui/`.
- `ui/` no accede directamente a clientes de red ni a `SharedPreferences`; pasa por ViewModels y `AppContainer`.
- Los contratos entre capas son interfaces Kotlin (`ProgressRepository`, `VoicePorts`), no clases concretas.
- Inyección de dependencias manual en `AppContainer`. No se introduce Hilt/Koin sin ticket de arquitectura.

---

## 5. Red y asincronía

- Toda llamada de red se ejecuta fuera del hilo principal (`Dispatchers.IO`).
- Tiempo de espera explícito y cancelación cooperativa; prohibido bloquear con `Thread.sleep`.
- Fallback silencioso y observable: si Gemini o ElevenLabs fallan, la app continúa y registra el motivo en un `StateFlow`, sin exponer detalles técnicos al menor.
- Prohibido registrar en `Log` claves, tokens, respuestas completas del tutor o datos del menor.

---

## 6. Pruebas

- Framework: JUnit 4 + `kotlinx-coroutines-test`.
- Ubicación: `androidApp/src/test/java/com/haru/math/` y `shared/src/commonTest/kotlin/`.
- Cobertura obligatoria por cambio de dominio:
  - Generación determinista: mismo `(nivel, intento)` produce el mismo ejercicio.
  - Evaluación: respuesta correcta, incorrecta, vacía y fuera de rango.
  - Currículo: 50 nodos únicos, 5 unidades, tipos y cantidades correctas.
  - Prompt: el contexto enviado a Gemini no contiene la respuesta correcta.
- Prohibidas pruebas dependientes de reloj, red o dispositivo. Para dispositivo se usan los hooks de `debug/` y `scripts/qa_device_loop_*.sh`.

Comando de verificación:

```bash
./gradlew :androidApp:testDebugUnitTest :androidApp:assembleDebug --console=plain
```

---

## 7. Git y commits

- Formato: `tipo(alcance): descripción en minúsculas`.
- Tipos permitidos: `feat`, `fix`, `refactor`, `test`, `docs`, `build`, `ci`, `chore`, `security`.
- Un commit debe compilar y pasar pruebas.
- Prohibido `git push --force` sobre `main`.
- Prohibido commitear `local.properties`, keystores, `build/` o capturas con datos del menor.

---

## 8. Documentación

- `README.md` describe instalación, configuración y módulos; se actualiza con cada cambio de comportamiento visible.
- Las decisiones de diseño nuevas se registran en `docs/superpowers/specs/` con fecha, estado y alternativas consideradas.
- `board_qa_report.md` y los `qa_*_report.txt` son evidencia de certificación, no documentación de producto.

---

## 9. Kotlin Multiplatform

1. `commonMain` es portable: prohibido `android.*`, `androidx.*` de Android, `java.*` y APIs del navegador.
2. Toda capacidad de plataforma se declara como `expect` en `commonMain` y se implementa en `androidMain` y `wasmJsMain`.
3. El dominio se comparte sin duplicación; prohibido bifurcar reglas por plataforma.
4. Red con **Ktor Client** y `kotlinx.serialization`; prohibido `HttpURLConnection`.
5. Persistencia con librería multiplataforma (DataStore KMP o SQLDelight), nunca con APIs Android en común.
6. Las pruebas de dominio viven en `commonTest`; las de UI, en el target correspondiente.
7. Cambios de versión de Kotlin, AGP o Compose Multiplatform requieren ADR en `docs/decisions/`.
