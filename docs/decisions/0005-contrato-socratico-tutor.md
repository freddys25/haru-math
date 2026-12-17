# ADR-0005: Contrato socratico estructurado del tutor

- Fecha: 2026-12-09
- Estado: aprobado
- Decisores: propietario del proyecto, `@orquestador`, `@ai_voice_engineer`, `@backend_bff_engineer`, `@security_engineer`

## Contexto

El tutor remoto respondia con texto libre precedido por una etiqueta
`[EMOCION:...]`. Ese formato obligaba a la UI y al sintetizador de voz a
interpretar lenguaje natural para decidir tres cosas distintas: que emocion
mostrar, que decir y que hacer en pantalla. Ademas, cada intento fallido volvia
a pedir una respuesta sin saber en que escalon de andamiaje estaba el menor, de
modo que el modelo podia repetir la misma pista o adelantar la solucion.

La regla cero spoilers (RN-03) exige que la solucion nunca viaje al proveedor ni
vuelva de el. Un texto libre es dificil de validar de forma determinista.

## Decision

1. El BFF `POST /tutor` devuelve un objeto JSON con exactamente cuatro campos:

| Campo | Tipo | Valores |
| --- | --- | --- |
| `emocion_avatar` | enum | `celebrando`, `animando`, `pensando`, `explicando` |
| `texto_voz` | string | Maximo 2 frases y 30 palabras, sin emojis ni markdown |
| `accion_ui` | enum | `ninguna`, `resaltar_objetos`, `mostrar_recta_numerica`, `descomponer_numero`, `habilitar_siguiente` |
| `nivel_pista` | entero | `0..3` |

2. El dominio comparte el contrato en
   `shared/commonMain/kotlin/com/haru/math/domain/tutor/TutorModels.kt`
   (`TutorResponseSocratic`, `TutorAvatarEmotion`, `TutorUiAction`).
3. El prompt (`HaruPromptBuilder.buildSystemInstruction`) pide JSON estricto con
   seis reglas: formato, mapeo de acierto, mapeo de error, brevedad de voz,
   lenguaje amable ante el error y progresion de pistas por intentos fallidos.
4. El andamiaje no lo decide el modelo: `TutorReplyGuard.hintLevel` lo deriva de
   `TutorContext.intentos_fallidos` y el guard sobrescribe `nivel_pista`,
   `emocion_avatar` y `accion_ui` cuando contradicen el estado real.
5. El servidor no comparte codigo con `:shared` (para no arrastrar Compose al
   backend); replica las reglas de voz en `server/.../SocraticText.kt` y las
   valida con `TutorJsonSchemaTest`.
6. Compatibilidad: se conserva la lectura del formato heredado
   `[EMOCION:...]` en `HaruPromptBuilder.parseReply` y en el BFF
   (`legacySocratic`), de modo que un proveedor o un servidor antiguo no rompe
   la app durante la transicion.

## Alternativas consideradas

| Alternativa | Motivo de descarte |
| --- | --- |
| Mantener texto libre con etiqueta | No es validable de forma determinista y mezcla emocion, voz y accion en un solo string. |
| Devolver JSON con la solucion para que el cliente decida | Viola RN-03: la solucion nunca sale del dominio local. |
| Function calling nativo de Gemini | Ata el contrato a un proveedor y complica las pruebas sin red. |
| Compartir el modulo `:shared` desde `:server` | Arrastra Compose y el target web al backend; el servidor solo necesita el esquema. |

## Consecuencias

### Positivas

- La UI recibe una accion explicita y no interpreta lenguaje natural.
- El TTS valida longitud y limpieza antes de sintetizar.
- El andamiaje es determinista y reproducible en pruebas.
- El contrato no tiene campo para la solucion ni para datos del menor: lo que no
  existe en el esquema no puede filtrarse.

### Riesgos

- **Divergencia de reglas entre cliente y servidor.** Mitigacion: pruebas en
  ambos lados (`SocraticPromptTest`, `TutorJsonSchemaTest`) con los mismos
  limites de 30 palabras y 2 frases.
- **El modelo ignora el formato JSON.** Mitigacion: `responseMimeType`
  `application/json`, extraccion tolerante del objeto y respaldo socratico
  valido cuando no hay JSON utilizable.
- **Cambio de contrato para consumidores externos.** Mitigacion: lectura del
  formato heredado durante la transicion y actualizacion conjunta de
  `BffTutorClient`, `TutorTtsRoutingTest` y `BffClientTest` en el mismo cambio.

## Verificacion requerida

- `./gradlew.bat :shared:testDebugUnitTest :server:test :androidApp:testDebugUnitTest :androidApp:assembleDebug :webApp:compileKotlinWasmJs`
  en verde.
- `SocraticPromptTest` y `TutorJsonSchemaTest` sin fallos.
- Dictamen favorable de `@qa_engineer` y de `@security_engineer`.
