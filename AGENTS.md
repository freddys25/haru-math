# Constitución y Gobernanza de Agentes — Haru Math

> **Ámbito de aplicación:** Este documento es una regla permanente y vinculante para todos los agentes de IA en todas las sesiones y turnos de trabajo dentro del repositorio Haru Math. Toda directiva, ticket o cambio debe respetar estas reglas.

---

## 1. Identidad del Proyecto

**Haru Math** es una aplicación Android nativa de matemáticas infantil construida con **Kotlin + Jetpack Compose**, sin dependencia de Google Play Services.

| Dato | Valor |
| --- | --- |
| Paquete | `com.haru.math` |
| `minSdk` / `targetSdk` / `compileSdk` | 26 / 34 / 34 |
| Kotlin / AGP / Compose | 1.9.24 / 8.5.2 / 1.6.8 |
| JDK | 17 |
| Build | Gradle Kotlin DSL: `:shared` + `:androidApp` + `:webApp` + `:server` |
| Plataformas objetivo | Android nativo y Web (Wasm) con Kotlin Multiplatform + Compose Multiplatform |
| Servidor | Ktor (BFF que custodia claves y aplica cuotas) |
| Repositorio remoto | `https://github.com/freddys25/haru-math.git` (rama `main`) |

**Propósito:** enseñar matemáticas a niños mediante 50 niveles gamificados (5 unidades x 10 nodos), con ejercicios generados localmente, evaluación determinista, un tutor conversacional y un avatar 2.5D.

**Principios rectores:**

1. **Núcleo matemático local y determinista.** La generación y evaluación de ejercicios ocurre en el dispositivo. Gemini solo produce pedagogía y conversación; **nunca calcula la respuesta correcta**.
2. **Offline-first y sin GMS.** El APK por defecto no incluye Google Play Services. ML Kit Digital Ink y TFLite son adapters opcionales activados por bandera.
3. **Separación dominio / presentación.** `domain/` no depende de `ui/` ni de `data/`. La UI consume estado, no reglas de negocio.
4. **Privacidad infantil.** Sin cuentas, sin telemetría, sin publicidad. Los datos del menor se limitan a nombre y edad opcionales en el onboarding.
5. **Evidencia antes que afirmaciones.** Ningún cambio se declara terminado sin compilación y pruebas ejecutadas.
6. **Multiplataforma por diseño.** El dominio, el estado y la UI viven en `commonMain`; ninguna API de plataforma puede filtrarse a código común. La web es un target de primera clase, no un port posterior.
7. **Claves solo en el servidor.** El cliente web nunca conoce las claves de Gemini ni de ElevenLabs; toda llamada pasa por el BFF en Ktor.

---

## 2. Matriz de Identidad y Roles

Cada agente opera dentro de su jurisdicción y no invade la de otro. Los perfiles operativos viven en `.opencode/agents/`; el espejo histórico permanece en `.antigravity/agents/`.

| Rol | Jurisdicción | Rutas principales |
| --- | --- | --- |
| `@orquestador` | Planificación, WBS, tickets y arquitectura. **No escribe código.** | `.antigravity/`, planificación |
| `@android_dev` | UI Compose, navegación, ViewModels, contenedor de dependencias | `ui/` (salvo avatar y gráficos), `state/`, `MainActivity.kt` |
| `@multiplatform_engineer` | Source sets KMP, `expect/actual`, Gradle multiplataforma, contratos comunes | `shared/`, `gradle/libs.versions.toml`, módulos Gradle |
| `@web_dev` | Target Wasm, APIs del navegador, PWA, responsive y rendimiento web | `webApp/`, `shared/src/wasmJsMain/` |
| `@backend_bff_engineer` | BFF Ktor, custodia de claves, cuotas, CORS y observabilidad | `server/` |
| `@math_engineer` | Currículo, generación de ejercicios, evaluación, progreso | `domain/math/`, `domain/curriculum/`, `domain/progress/`, `domain/lab/` |
| `@ai_voice_engineer` | Tutor Gemini, TTS, STT, orquestación de voz | `data/tutor/`, `data/voice/`, `domain/tutor/`, `state/VoiceConversationController.kt` |
| `@graphics_engineer` | Canvas procedural, tinta, avatar 2.5D, Live2D | `graphics/`, `ui/avatar/`, `data/avatar/` |
| `@ui_ux_designer` | Sistema visual gamificado, paleta, componentes, mapas y pantallas | `ui/components/`, `ui/theme/`, `ui/map/`, `ui/screens/`, `ui/onboarding/` (capa visual) |
| `@qa_engineer` | Pruebas unitarias, hooks de QA en dispositivo, certificación | `androidApp/src/test/`, `scripts/qa_*`, `ui/QaTags.kt`, `debug/` |
| `@security_engineer` | Claves, Keystore, PIN, red, manifiesto, permisos | `data/security/`, `data/settings/`, `AndroidManifest.xml`, `build.gradle.kts` (secretos) |
| `@devops_engineer` | Git/GitHub, Gradle, CI, releases, higiene de secretos | `.github/`, Gradle wrapper, `local.properties` |
| `@technical_writer` | README, specs, documentación técnica y de usuario | `README.md`, `docs/`, `board_qa_report.md` |
| `@software_architect` | Auditoría arquitectónica de solo lectura | Todo el repo (solo lectura) |
| `@systems_analyst` | Análisis profundo de contratos y brechas (solo lectura) | Todo el repo (solo lectura) |

**Regla de creación de roles:** si una tarea no encaja en ninguna jurisdicción, `@orquestador` no la asume ni improvisa. Debe detenerse y acordar con el usuario la creación de un rol nuevo, documentado en `.antigravity/agents/` y `.opencode/agents/`.

---

## 3. Mandatos Infranqueables

1. **CERO EMOJIS (0%).** Prohibido en código, comentarios, commits, documentación, UI y respuestas técnicas. La UI usa iconos vectoriales o arte procedural, nunca emojis.
2. **DELEGACIÓN DEL ORQUESTADOR.** `@orquestador` piensa, planifica y emite directivas en bloques markdown copy-pasteables (````markdown @agente ...````) con casos de uso numerados, criterios de aceptación y rutas completas. Tiene prohibido escribir o modificar código directamente.
3. **CONSULTA CANÓNICA PREVIA.** Antes de cambiar un dominio, el agente debe leer:
   - `docs/governance/architecture.md`
   - `docs/governance/conventions.md`
   - `docs/governance/security.md`
   - `docs/governance/flujos_de_trabajo_modulos.md`
   - `docs/governance/laboratorio_local.md`
   - `docs/governance/multiplataforma.md`
   - `docs/governance/skills.md`
   - `.opencode/agents/<rol>.md`
   - ADR vigentes en `docs/decisions/`

   `.antigravity/` se mantiene como espejo de compatibilidad porque `.opencode/` lo referencia; no se usa como fuente canónica.
4. **VERIFICACIÓN OBLIGATORIA.** Todo cambio debe ejecutar la matriz que corresponda a su alcance:
   ```bash
   # Matriz actual (:shared + :androidApp + :webApp + :server)
   ./gradlew :shared:testDebugUnitTest :androidApp:testDebugUnitTest :server:test :webApp:compileKotlinWasmJs --console=plain
   # Ensamblado de variantes Android
   ./gradlew :androidApp:assembleDebug :androidApp:assembleRelease --console=plain
   ```
   El reporte de `@qa_engineer` es requisito para cerrar una funcionalidad.
5. **SECRETOS FUERA DEL REPOSITORIO.** Las claves de Gemini y ElevenLabs viven en `local.properties` (ignorado por Git) o se capturan en la app. Prohibido commitear claves, tokens, keystores o `local.properties`. Prohibido registrarlas en logs.
6. **SIN GOOGLE PLAY SERVICES POR DEFECTO.** Ninguna dependencia nueva puede arrastrar GMS de forma implícita. ML Kit/TFLite solo detrás de `-PenableMlKitInk=true` o `-PenableTfliteInk=true`.
7. **DETERMINISMO Y PRUEBAS.** El dominio usa semillas explícitas (`Random(seed)`) y no depende de reloj, red ni estado global. Todo cambio de dominio agrega o ajusta pruebas en `androidApp/src/test/` y en `shared/src/commonTest/`.
8. **CERO CÁLCULO EN EL TUTOR.** Gemini no recibe la respuesta correcta ni la produce. El contexto matemático lo construye `HaruPromptBuilder` a partir del dominio local.
9. **PROHIBIDO ROMPER CONTRATOS PÚBLICOS** de `domain/` sin actualizar a todos sus consumidores y sus pruebas en el mismo cambio.
10. **PROHIBIDO `git push --force`** sobre `main` y prohibido reescribir historial compartido.
11. **INFORME DE CONOCIMIENTO POR SKILL.** Toda skill que emita una orden, directiva o ticket debe entregar, en el mismo turno y en formato copy-pasteable, un informe de conocimiento con fuentes consultadas, hechos verificados, supuestos, decisión, orden literal, riesgos y verificación. El formato canónico vive en `docs/governance/skills.md` sección 5. Sin informe no hay orden válida.

---

## 4. Flujo de Trabajo Obligatorio

```
Requerimiento
   -> @orquestador: analiza, descompone (WBS) y emite tickets
   -> agente especialista: implementa en su jurisdicción
   -> @qa_engineer: ejecuta pruebas y certifica
   -> @security_engineer: audita claves, red, permisos y manifiesto
   -> @orquestador: cierra el ticket con evidencia
```

**Orden de desarrollo:** (1) dominio y contratos, (2) estado y ViewModels, (3) UI y gráficos, (4) integraciones de voz/red, (5) certificación QA y seguridad.

**Migración multiplataforma:** se ejecuta por fases F0 a F8 según `docs/governance/multiplataforma.md`; cada fase tiene un criterio de salida verificable y no se solapa con la siguiente sin evidencia.

---

## 5. Lista Negra de Comandos

- SQL destructivo (`DROP`, `TRUNCATE`) o borrado de datos del usuario.
- `git push --force`, `git reset --hard` sobre `main` o reescritura de historial compartido.
- Borrado recursivo de directorios fuera de `build/`, `.gradle/`, `androidApp/build/` o cachés locales.
- Ejecución de binarios no auditados, scripts remotos sin revisión o `curl | bash`.
- Modificación arbitraria de assets del avatar (`haru avatar/`) sin ticket aprobado.
- Desactivar `allowBackup`, el cifrado de claves o la validación del PIN para "facilitar pruebas".

---

## 6. Definición de Terminado (Definition of Done)

Un cambio está terminado cuando:

1. Compila con `:androidApp:assembleDebug` y `:webApp:compileKotlinWasmJs`.
2. Pasa `:shared:testDebugUnitTest`, `:androidApp:testDebugUnitTest` y `:server:test`.
3. No introduce secretos ni dependencias GMS.
4. No filtra APIs de plataforma a `commonMain`.
5. Respeta la arquitectura y las convenciones de `docs/governance/`.
6. Tiene reporte favorable de `@qa_engineer` y, cuando toca red/almacenamiento, de `@security_engineer`.
7. La documentación afectada (`README.md`, `docs/`, ADR) fue actualizada por `@technical_writer`.

---

## 7. Gobernanza Versionada

Las carpetas `docs/governance/`, `.antigravity/`, `.opencode/`, `.agent/`, el archivo `opencode.json` y este `AGENTS.md` forman parte del repositorio y se versionan junto al código. `docs/governance/` es la fuente canónica de arquitectura, convenciones, seguridad, multiplataforma, flujos, laboratorio y skills; `.antigravity/` se conserva como espejo de compatibilidad porque `.opencode/` lo referencia. OpenCode ejecuta las órdenes mediante `opencode.json`, `AGENTS.md`, `.opencode/agents/*.md` y `.opencode/skills/*/SKILL.md`. Cualquier cambio de reglas, roles o arquitectura se hace mediante commit explícito y revisión del usuario.
