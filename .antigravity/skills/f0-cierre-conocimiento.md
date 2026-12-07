## Informe de Conocimiento

### Hechos verificados

- F0 baseline certificación completada: 68/68 pruebas unitarias pasando con `:app:testDebugUnitTest :app:assembleDebug`.
- Git tag `f0-linea-base` creado en el commit `d4642d13474000f9b59328a2461f44bb49bdc324` y empujado a origin.
- `.antigravity/multiplataforma.md` sección 9 actualizada con detalles de verificación F0.
- `AGENTS.md` actualizado con regla de informe de conocimiento para agentes.
- `README.md` actualizado para reflejar el estado de la fase F0.
- Cambios de documentación confirmados en commit `2332017`.
- Verificación realizada: no hay emojis en los archivos de documentación.
- Verificación realizada: no hay referencias a roles eliminados (`backend_dev`/`frontend_dev`) en `.antigravity/multiplataforma.md`.
- Archivo `.fifteen.md` creado con directiva F1 y referencias de roles corregidas (`@multiplatform_engineer`, `@android_dev`/`@web_dev`).
- Parámetros del rol `@technical_writer` confirmados y retenidos: jurisdicción solo documentación, afirmaciones rastreables y verificadas, cero secretos, 0% emojis, formato canónico de decisiones.

### Supuestos

- La transición a F1 seguirá la directiva `.fifteen.md` como protocolo basado en archivo (el subagente `@orquestador` no está disponible).
- Los módulos `:shared` y `:androidApp` se extraerán manteniendo `commonMain` libre de imports de plataforma (`android.*`, `androidx.*`).
- Los comandos de Gradle `:shared:allTests`, `:androidApp:assembleDebug`, `:webApp:compileKotlinWasmJs` y `:server:test` serán la base de certificación.
- No se introducirán secretos ni dependencias de Google Play Services en la configuración multiplataforma.
- La documentación afectada (`README.md`, `docs/`, ADR) será actualizada por `@technical_writer` al cierre de cada fase.

### Decisión

- Cerrar la fase F0 y activar la directiva F1 mediante la creación y aplicación del archivo `.fifteen.md`, que sirve como protocolo copy-pasteable con objetivos, criterios de aceptación y actividades para la extracción de módulos y certificación multiplataforma.
- Mantener la jurisdicción del `@technical_writer` restringida a documentación técnica, evitando cualquier modificación de código, build o configuración de producción.
- Generar `docs/qa/f1-linea-base.md` como reporte QA tras ejecutar builds y pruebas en los módulos extraídos.

### Riesgos

- Si el `@orquestador` subagente no se recupera, la coordinación F0-F1 dependerá exclusivamente del archivo `.fifteen.md`, lo que podría generar falta de sincronización en futuras fases.
- La extracción de módulos `:shared` y `:androidApp` podría revelar dependencias implícitas de plataforma en `commonMain` que requieran refactorización antes de certificarse.
- La ausencia de `git push --force` sobre `main` está garantizada, pero cualquier rebase no planificado podría desplazar el tag `f0-linea-base`.
- Posible resistencia en el equipo ante la restricción de cero emojis en documentación técnica.

### Verificación

- Ejecutar `:app:compileDebugKotlin` y `:app:assembleDebug` para confirmar build limpio.
- Ejecutar `:app:testDebugUnitTest` y, en etapa multiplataforma, `:shared:allTests` y `:androidApp:assembleDebug`.
- Generar `docs/qa/f1-linea-base.md` con reporte certificación (68/68 pruebas passing).
- Confirmar ausencia de emojis y referencias a roles eliminados en todos los archivos de documentación modificados.
- Auditar `settings.gradle.kts` y `shared/` source set para validar que `commonMain` no contenga imports de plataforma.