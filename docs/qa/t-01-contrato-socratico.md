# Certificacion QA - Contrato socratico estructurado del tutor

- Fecha de ejecucion: 2026-12-09
- Rol: @qa_engineer
- Fase: F2/F3 (contrato tutor compartido y BFF)
- Ticket: T-01-CONTRATO-Y-PROMPT-SOCRATICO (Ola 1)

## 1. Alcance

Se sustituye el formato de texto libre con etiqueta `[EMOCION:...]` por un
contrato JSON estructurado de cuatro campos (`emocion_avatar`, `texto_voz`,
`accion_ui`, `nivel_pista`) compartido entre dominio, cliente BFF y servidor. El
prompt pide JSON estricto, el andamiaje se deriva de los intentos fallidos y la
regla cero spoilers se refuerza en tres capas: prompt, guard del dominio y
normalizacion del BFF. La solucion sigue siendo local y nunca viaja al
proveedor.

## 2. Entorno

| Componente | Valor |
| --- | --- |
| Sistema operativo | Windows 11 (10.0 amd64) |
| JAVA_HOME | `C:\Program Files\Android\Android Studio\jbr` |
| Gradle wrapper | 8.7 |
| Kotlin | 2.0.21 |
| Compose Multiplatform | 1.7.1 |
| Ktor | 3.0.3 |
| Navegador de pruebas Wasm | Chrome Headless (Karma) |

## 3. Cambios verificados

1. `shared/commonMain/kotlin/com/haru/math/domain/tutor/TutorModels.kt`:
   `TutorResponseSocratic`, `TutorAvatarEmotion`, `TutorUiAction`,
   `toTutorReply()` y campo opcional `socratic` en `TutorReply`. El contrato no
   tiene campo para la solucion ni para datos del menor.
2. `shared/commonMain/kotlin/com/haru/math/domain/tutor/TutorVoiceRules.kt`:
   saneamiento de voz (markdown, emojis, 2 frases, 30 palabras).
3. `shared/commonMain/kotlin/com/haru/math/domain/tutor/TutorReplyGuard.kt`:
   `guardSocratic`, `hintLevel`, `actionForHint`, `fallbackSocratic` y bloqueo de
   spoilers sobre el texto socratico.
4. `shared/commonMain/kotlin/com/haru/math/domain/tutor/HaruPromptBuilder.kt`:
   prompt con las seis reglas socraticas, regla cero spoilers y parseo JSON con
   respaldo al formato heredado.
5. `shared/commonMain/kotlin/com/haru/math/data/tutor/BffTutorClient.kt`:
   solicitud con `intentos_fallidos` y `respuesta_aceptada`; respuesta tolerante
   al contrato socratico y al heredado `{emotion, text}`.
6. `server/src/main/kotlin/com/haru/math/server/SocraticText.kt`: reglas de voz
   del BFF con pruebas propias.
7. `server/src/main/kotlin/com/haru/math/server/Routing.kt`: validacion de
   solicitud, `responseMimeType` `application/json`, extraccion tolerante y
   normalizacion determinista de la respuesta.
8. Pruebas nuevas: `SocraticPromptTest` (14), `TutorJsonSchemaTest` (6).
   Pruebas actualizadas: `BffClientTest` (12), `TutorTtsRoutingTest` (4),
   `HaruPromptBuilderTest` (7).
9. Endurecimientos posteriores a la primera pasada de QA: `parseReply` descarta
   un JSON sin `texto_voz` utilizable en lugar de devolver las llaves al TTS; el
   BFF conserva el texto seguro del modelo cuando la respuesta ya fue aceptada;
   la rama heredada de `BffTutorClient` pasa por `TutorVoiceRules.sanitize`.

## 4. Comando ejecutado

```powershell
$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :shared:allTests :server:test :app:testDebugUnitTest :app:assembleDebug :webApp:compileKotlinWasmJs --console=plain --rerun-tasks
```

Resultado: `BUILD SUCCESSFUL in 3m 9s` con 121 tareas ejecutadas. La reejecucion
completa es obligatoria para la certificacion: una primera pasada sin
`--rerun-tasks` dejo 120 tareas `UP-TO-DATE` y no constituye evidencia.

## 5. Resultados de pruebas

| Directorio de resultados | Suites | Pruebas | Fallos | Errores |
| --- | --- | --- | --- | --- |
| `shared/build/test-results/testDebugUnitTest` | 6 | 41 | 0 | 0 |
| `shared/build/test-results/testReleaseUnitTest` | 6 | 41 | 0 | 0 |
| `shared/build/test-results/wasmJsBrowserTest` | 8 | 50 | 0 | 0 |
| `server/build/test-results/test` | 3 | 11 | 0 | 0 |
| `app/build/test-results/testDebugUnitTest` | 15 | 87 | 0 | 0 |

`:shared:allTests` agrega los targets Android (debug y release) y Wasm en
navegador. No existe `wasmJsNodeTest` en este arbol: el target `wasmJs` usa
Karma con Chrome Headless y `:shared:allTests` no ejecuta tareas de Node.

Detalle de suites compartidas: `BffClientTest` (12), `SocraticPromptTest` (14),
`DomainParityCommonTest` (5), `ExerciseGeneratorTest` (2), `PinHasherTest` (4),
`Sha256Test` (4), `SecureStoreCryptoTest` (4) y `VoicePortsNodeSafetyTest` (5).

Detalle de servidor: `TutorJsonSchemaTest` (6), `TutorTtsRoutingTest` (4),
`HealthEndpointTest` (1).

### 5.1 Nota sobre artefactos obsoletos

La primera certificacion se rechazo por ausencia de `SocraticPromptTest` y de dos
casos nuevos de `BffClientTest` en `shared/build/test-results/wasmJsNodeTest`.
Esos XML eran artefactos de las 03:12, anteriores a la migracion del target
`wasmJs` de Node a navegador y a la creacion de las pruebas del ticket; la tarea
`wasmJsNodeTest` ya no forma parte de `:shared:allTests`. Se elimino el directorio
obsoleto y se reejecuto la matriz completa con `--rerun-tasks`, de modo que toda
la evidencia certificada corresponde a esta ejecucion.

## 6. Cobertura del contrato socratico

| Garantia | Prueba |
| --- | --- |
| Esquema exacto de cuatro campos | `SocraticPromptTest.serialized_response_has_exactly_the_four_required_fields`, `TutorJsonSchemaTest` |
| Enums validos y valores desconocidos con respaldo | `SocraticPromptTest.parser_accepts_json_wrapped_in_markdown_fence`, `TutorJsonSchemaTest` |
| Brevedad de voz (2 frases, 30 palabras) | `SocraticPromptTest.voice_text_is_truncated_to_thirty_words`, `TutorJsonSchemaTest` |
| Sin emojis ni markdown | `SocraticPromptTest.voice_text_drops_markdown_and_emoji_and_keeps_two_sentences`, `TutorJsonSchemaTest` |
| `nivel_pista` derivado de intentos fallidos (1..3) | `SocraticPromptTest.hint_level_derives_from_failed_attempts`, `TutorJsonSchemaTest` |
| Acierto fuerza celebracion y habilitar siguiente | `SocraticPromptTest.correct_answer_forces_celebration_and_next_action`, `TutorJsonSchemaTest` |
| Pendiente bloquea celebracion, habilitar y spoiler | `SocraticPromptTest.pending_answer_rejects_celebration_and_solution`, `BffClientTest.tutor_socratic_reply_with_solution_is_replaced` |
| Respaldo valido ante basura o texto plano | `SocraticPromptTest.fallback_is_valid_schema_when_provider_returns_garbage`, `TutorJsonSchemaTest` |
| JSON sin `texto_voz` no llega a la voz ni a la UI | `SocraticPromptTest.unusable_json_never_reaches_voice_or_ui` |
| La rama heredada tambien se sanea para voz | `BffClientTest.tutor_legacy_reply_is_sanitized_before_voice` |
| El acierto conserva el texto seguro del modelo | `TutorJsonSchemaTest.tutor celebrates only when the answer was accepted` |
| Compatibilidad heredada `{emotion, text}` y `[EMOCION:...]` | `SocraticPromptTest.legacy_tag_reply_still_parses`, `BffClientTest` |
| Prompt sin `resultado_correcto_interno` ni solucion | `SocraticPromptTest.system_instruction_keeps_spoiler_rule_and_omits_the_solution`, `TransversalSpoilerCertificationTest` |
| Sin claves en solicitud ni respuesta del BFF | `TutorJsonSchemaTest.tutor_requests_json_mode_from_gemini_without_leaking_the_key` |

## 7. Riesgos y notas

- El servidor no depende de `:shared`; `SocraticText` replica las reglas de voz.
  Existe riesgo de divergencia: ambas copias se cubren con pruebas de los mismos
  limites (30 palabras, 2 frases, enums y rango de pista).
- El andamiaje coercitivo solo corrige lo critico (nivel, celebracion indebida y
  desbloqueo indebido). La accion concreta que propone el modelo se conserva si
  no contradice el estado, para no perder ayudas visuales utiles.
- La lectura del formato heredado se mantiene durante la transicion; su retiro
  requiere un ticket posterior que verifique que ningun consumidor lo usa.
- `:app:testDebugUnitTest` reporta 87 pruebas; los conteos anteriores de esta
  suite no se reproducen en este arbol, por lo que la cifra certificada es la
  medida hoy.
- La compilacion puede requerir el respaldo sin daemon de Kotlin en Windows
  cuando un proceso retiene `dirty-sources.txt`; el `--rerun-tasks` completo
  termino en verde con ese respaldo.

## 8. Criterio de aceptacion

| Criterio | Estado |
| --- | --- |
| El modelo compila en `commonMain` y en Android/Wasm | Cumplido |
| El prompt emite instrucciones del JSON socratico correcto | Cumplido |
| El BFF valida y devuelve el contrato de cuatro campos | Cumplido |
| Cero spoilers en prompt, guard y normalizacion | Cumplido |
| Compatibilidad con el formato heredado | Cumplido |
| Matriz Android/Wasm/servidor en verde | Cumplido |
| Sin emojis en codigo, pruebas y documentacion | Cumplido |

## 9. Dictamenes

| Rol | Dictamen | Notas |
| --- | --- | --- |
| `@qa_engineer` | Aprobado | Re-certificacion con XML frescos: 41/41/50/11/87 pruebas, 0 fallos, sin `wasmJsNodeTest` |
| `@security_engineer` | Aprobado con observaciones | Sin hallazgos P0/P1; P2 de duplicacion de reglas de voz y defensa anti-spoiler en cliente; P3 de mensaje tecnico en error de transporte |

Observaciones de seguimiento (no bloqueantes): crear una prueba de paridad o
fuente unica para `TutorVoiceRules` y `SocraticText`, y evitar mostrar al menor el
detalle tecnico de errores de transporte del cliente BFF.
