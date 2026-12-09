# Certificacion QA - Filtrado de seguridad y andamiaje pedagogico

- Fecha de ejecucion: 2026-12-09
- Rol: @qa_engineer
- Fase: Ola 2 / F2-F3
- Ticket: T-02-FILTRADO-SEGURIDAD-Y-ANDAMIAJE

## 1. Alcance

Se refuerza la ultima barrera anti-spoilers del tutor remoto. `TutorReplyGuard`
pasa de detectar solo numeros exactos y palabras numericas a una deteccion en
cuatro capas (numero, palabra reveladora, fraccion y similaridad de Levenshtein),
y expone una API tipada `sanitize` sobre el contrato socratico. `BffTutorClient`
la aplica antes de que la respuesta salga hacia `VoiceConversationController` o
la UI. El andamiaje por intentos fallidos de Ola 1 se conserva.

## 2. Cambios verificados

1. `shared/commonMain/kotlin/com/haru/math/domain/tutor/TutorReplyGuard.kt`
   - `sanitize(reply: TutorResponseSocratic, expected: String)` y sobrecarga con
     pista explicita.
   - `sanitize(reply: TutorResponseSocratic, context: TutorContext)` usa
     `pista_local` aprobada, respeta el acierto y degrada voz vacia.
   - `revealsSolution`: numero exacto, palabra numerica (`NumberWords`), frases
     reveladoras (`la respuesta es`, `el resultado es`, `la solucion es`,
     `la respuesta correcta`, `te doy la respuesta`, `te revelo`, `spoiler`),
     fracciones en cifra y en palabras (`tres cuartos`), y similaridad Levenshtein
     por ventanas de hasta cuatro palabras.
   - `guardSocratic` delega en `sanitize` (filtro unico e idempotente); `guard`
     (rama heredada) usa `revealsSolution`.
   - `MIN_SIMILARITY = 0.80` como umbral configurable en una constante.
2. `shared/commonMain/kotlin/com/haru/math/data/tutor/BffTutorClient.kt`
   - La respuesta socratica pasa por `TutorReplyGuard.sanitize(socratic, context)`
     antes de `guardSocratic` y antes de salir del cliente.
3. `shared/commonTest/kotlin/com/haru/math/domain/tutor/SpoilerDetectionTest.kt`
   - 15 pruebas nuevas.
4. `shared/build.gradle.kts`
   - Plugin `jacoco` y tarea `jacocoSharedUnitTestReport`, que mide
     `TutorReplyGuard` y `TutorVoiceRules`. Es herramienta de build: no agrega
     dependencias de runtime, permisos ni componentes.

## 3. Comandos ejecutados

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :shared:testDebugUnitTest :shared:jacocoSharedUnitTestReport --console=plain
.\gradlew.bat :shared:allTests :server:test :app:testDebugUnitTest :app:assembleDebug :webApp:compileKotlinWasmJs --console=plain --rerun-tasks
```

Resultado: `BUILD SUCCESSFUL in 1m 30s` (pruebas y cobertura) y
`BUILD SUCCESSFUL in 3m 42s` (matriz completa con 121 tareas reejecutadas).

## 4. Resultados de pruebas

| Directorio de resultados | Suites | Pruebas | Fallos | Errores |
| --- | --- | --- | --- | --- |
| `shared/build/test-results/testDebugUnitTest` | 7 | 56 | 0 | 0 |
| `shared/build/test-results/testReleaseUnitTest` | 7 | 56 | 0 | 0 |
| `shared/build/test-results/wasmJsBrowserTest` | 9 | 65 | 0 | 0 |
| `server/build/test-results/test` | 3 | 11 | 0 | 0 |
| `app/build/test-results/testDebugUnitTest` | 15 | 87 | 0 | 0 |

`SpoilerDetectionTest` ejecuta 15 pruebas con 0 fallos en Android debug, Android
release y Wasm en navegador. No existe `wasmJsNodeTest` en este arbol.

## 5. Cobertura JaCoCo

Reporte: `shared/build/reports/jacoco/jacocoSharedUnitTestReport/`.

| Metrica | Cubierto / Total | Porcentaje |
| --- | --- | --- |
| LINE | 215 / 243 | 88.5% |
| BRANCH | 219 / 330 | 66.4% |
| METHOD | 28 / 30 | 93.3% |
| CLASS | 2 / 2 | 100% |

| Clase | Lineas cubiertas |
| --- | --- |
| `TutorReplyGuard` | 172 / 200 (86.0%) |
| `TutorVoiceRules` | 43 / 43 (100%) |

## 6. Cobertura funcional del filtro

| Garantia | Prueba |
| --- | --- |
| Numero exacto revelado se reemplaza por `pista_local` | `exact_number_in_voice_is_replaced_with_local_hint` |
| Numero escrito en palabras se reemplaza | `number_in_words_is_replaced_with_local_hint` |
| Frase reveladora se reemplaza | `reveal_keyword_is_replaced_with_local_hint` |
| Texto limpio se conserva | `clean_voice_is_kept` |
| JSON malformado degrada sin soltar llaves a la voz | `malformed_json_falls_back_to_safe_reply` |
| Numero dentro de numero mayor no es spoiler | `number_inside_larger_number_is_not_a_spoiler` |
| Fraccion escrita en palabras se reemplaza | `fraction_written_in_words_is_replaced` |
| Variacion textual se detecta por similaridad | `similar_textual_answer_is_detected_by_similarity` |
| Texto corto no relacionado no se flaggea | `short_unrelated_text_is_not_flagged` |
| Acierto aceptado conserva el texto del modelo | `accepted_answer_keeps_model_text` |
| La emocion de reemplazo es `EMPATIA_SUAVE` (wire `animando`) | `replaced_reply_uses_empathy_emotion` |
| Voz vacia recibe la pista local | `blank_voice_receives_the_local_hint` |
| El cliente BFF filtra antes de la voz | `bff_client_filters_socratic_reply_before_voice` |
| El cliente BFF conserva una respuesta limpia | `bff_client_keeps_clean_socratic_reply` |
| Levenshtein y similaridad son coherentes | `levenshtein_similarity_and_distance_are_consistent` |

Sin regresion: `SocraticPromptTest`, `BffClientTest`, `HaruPromptBuilderTest` y
`TransversalSpoilerCertificationTest` siguen en verde y sin aserciones
debilitadas.

## 7. Decisiones de implementacion

1. **La directiva pedia `emocion_avatar = "empatia_suave"`.** Ese valor no
   pertenece al contrato socratico (`TutorAvatarEmotion` solo admite
   `celebrando`, `animando`, `pensando`, `explicando`). Se usa el wire `animando`,
   que traduce a `HaruEmotion.EMPATIA_SUAVE`; usar el literal habria producido un
   valor invalido en el JSON.
2. **La directiva pedia reemplazar por `pista_local`, pero la firma de dos
   argumentos no recibe contexto.** Se implementan tres formas: la literal de dos
   argumentos (pista generica segura), una con pista explicita y la de contexto,
   que es la que usa el cliente y aplica `pista_local`.
3. **Levenshtein se aplica por ventanas de palabras y no al texto completo.** Un
   objetivo textual como `cincuenta y seis` se compara con fragmentos del texto;
   comparar frases completas daria similaridades bajas y falsos negativos.
4. **El acierto no se filtra.** Cuando `respuesta_aceptada` es verdadero la
   solucion ya es publica para el menor, y el texto del modelo se conserva.

## 8. Riesgos y notas

- **Falso negativo (riesgo de seguridad).** Parafrasis muy alejadas de la
  respuesta o fracciones con denominadores fuera de 2..10 y numeradores fuera de
  0..99 pueden escapar. Mitigacion: el guard conserva el numero exacto y la
  palabra numerica, que son el caso mayoritario, y el prompt mantiene la regla
  cero spoilers. Cualquier ampliacion debe acompanarse de pruebas.
- **Falso positivo (riesgo de experiencia).** El umbral 0.80 puede reemplazar una
  pista que comparta muchas palabras con la respuesta textual. Mitigacion: el
  umbral es una constante publica y `short_unrelated_text_is_not_flagged` fija el
  comportamiento actual.
- **Complejidad.** La busqueda por ventanas es O(palabras del texto x tamano del
  objetivo), con objetivo limitado a cuatro palabras y voz limitada a 30 palabras
  por `TutorVoiceRules`; el costo es despreciable para el dispositivo objetivo.
- **Duplicacion de reglas con el BFF.** Persiste el riesgo P2 de Ola 1 entre
  `TutorVoiceRules` y `SocraticText`; este ticket no lo agrava y el seguimiento
  sigue pendiente.

## 9. Criterio de aceptacion

| Criterio | Estado |
| --- | --- |
| `TutorReplyGuard` parsea y valida el contrato estructurado | Cumplido |
| Cero spoilers en `texto_voz` en los escenarios probados | Cumplido |
| 15 pruebas nuevas, 0 fallos | Cumplido |
| Matriz Android/Wasm/servidor en verde | Cumplido |
| Reporte de cobertura generado | Cumplido |
| Sin emojis en codigo, pruebas y configuracion | Cumplido |
