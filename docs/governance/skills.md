# Catálogo de Skills y Comandos Autorizados — Haru Math

## 1. Principio de Mínimo Privilegio

Cada agente opera exclusivamente dentro de su jurisdicción (ver `AGENTS.md`). Ejecutar acciones fuera del alcance asignado requiere autorización explícita de `@orquestador` y del usuario.

---

## 2. Lista Negra (Blacklist)

Bajo ninguna circunstancia un agente debe solicitar o ejecutar:

1. **Destrucción de datos o código:**
   - Borrado recursivo fuera de `build/`, `androidApp/build/`, `.gradle/` y cachés locales.
   - Eliminación de assets en `haru avatar/` sin ticket aprobado.
   - `git reset --hard`, `git clean -fdx` o `git checkout --` sobre trabajo no confirmado.
2. **Historial compartido:**
   - `git push --force` o `git push --force-with-lease` sobre `main`.
   - Rebases o enmiendas de commits ya publicados.
3. **Secretos:**
   - Commitear `local.properties`, keystores, tokens o claves.
   - Imprimir claves en logs, consolas o reportes.
4. **Dependencias y plataforma:**
   - Añadir librerías que arrastren Google Play Services sin bandera opt-in.
   - Cambiar `minSdk`, `targetSdk` o `namespace` sin ticket de arquitectura.
   - Modificar el Gradle wrapper sin justificación.
5. **Ejecución remota:** `curl | bash`, scripts descargados sin revisión o binarios no auditados.

---

## 3. Matriz de Permisos por Agente

| Agente | Puede ejecutar | No puede ejecutar |
| --- | --- | --- |
| `@orquestador` | Leer repo, `git log/status/diff`, proponer tickets | Editar archivos, compilar, commitear |
| `@android_dev` | Editar `ui/` (salvo avatar/gráficos), `state/`, `MainActivity.kt`; `./gradlew :androidApp:assembleDebug` | Tocar dominio, voz, Keystore, manifiesto |
| `@multiplatform_engineer` | Editar `shared/`, source sets, `libs.versions.toml`, Gradle KMP; compilar `:shared` y `:webApp` | Tocar reglas de negocio o secretos |
| `@web_dev` | Editar `webApp/` y `shared/src/wasmJsMain/`; APIs del navegador, PWA, assets web | Tocar BFF, dominio, claves o Android |
| `@backend_bff_engineer` | Editar `server/`; endpoints, cuotas, CORS, pruebas del BFF | Tocar app, dominio o exponer claves |
| `@math_engineer` | Editar `domain/math`, `domain/curriculum`, `domain/lab`, `domain/progress`; `:androidApp:testDebugUnitTest` | Tocar UI, red, cifrado |
| `@ai_voice_engineer` | Editar `data/tutor`, `data/voice`, `domain/tutor`, `VoiceConversationController` | Tocar dominio matemático, UI de pantallas, Keystore |
| `@graphics_engineer` | Editar `graphics/`, `ui/avatar/`, `data/avatar/`; compilar | Tocar ViewModels ajenos, dominio, red |
| `@ui_ux_designer` | Editar `ui/components`, `ui/theme`, `ui/map`, `ui/screens`, capa visual de `ui/onboarding` | Lógica de negocio, red, persistencia |
| `@qa_engineer` | Editar `androidApp/src/test/`, `scripts/qa_*`, `ui/QaTags.kt`, `debug/`; ejecutar pruebas y ADB | Modificar producción para "hacer pasar" pruebas |
| `@security_engineer` | Auditar todo; editar `data/security`, `data/settings`, manifiesto y reglas de secretos | Debilitar cifrado, PIN o `allowBackup` |
| `@devops_engineer` | Git, Gradle wrapper, `.github/`, releases; `adb install` | Force push, borrar historial, publicar sin auditoría |
| `@technical_writer` | Editar `README.md`, `docs/`, reportes | Editar código de producción |

---

## 4. Skills Disponibles

| Skill | Ubicación OpenCode (`mirror`) | Uso |
| --- | --- | --- |
| `repository-deep-analysis` | `.opencode/skills/repository-deep-analysis/SKILL.md` (`.agent/...`) | Auditoría e ingeniería inversa del repositorio |
| `devops-infrastructure` | `.opencode/skills/devops-infrastructure/SKILL.md` (`.agent/...`) | Git/GitHub, Gradle, CI y releases Android |
| `multiplatform-migration` | `.opencode/skills/multiplatform-migration/SKILL.md` (`.agent/...`) | Migración a KMP/CMP, source sets y `expect/actual` |
| `web-platform` | `.opencode/skills/web-platform/SKILL.md` (`.agent/...`) | Target Wasm, APIs del navegador, PWA y rendimiento |
| `api-gateway` | `.opencode/skills/api-gateway/SKILL.md` (`.agent/...`) | BFF Ktor, custodia de claves, cuotas y CORS |

### 4.1 Mapa de skills por rol

| Rol | Skills que debe aplicar | Qué debe cubrir en la etapa multiplataforma |
| --- | --- | --- |
| `@orquestador` | `repository-deep-analysis` | ADR, WBS por fase, reglas de dependencia entre módulos y criterios de cierre |
| `@multiplatform_engineer` | `multiplatform-migration` | Source sets, `expect/actual`, Gradle KMP, version catalog y detección de fugas |
| `@android_dev` | `multiplatform-migration` | Host Android, `actual` de plataforma y paridad funcional |
| `@web_dev` | `web-platform`, `multiplatform-migration` | Wasm, Web Speech, WebCrypto, IndexedDB, PWA, accesibilidad y rendimiento |
| `@backend_bff_engineer` | `api-gateway` | Proxy de claves, cuotas, CORS, validación y observabilidad sin PII |
| `@math_engineer` | `multiplatform-migration` | Dominio puro en `commonMain`, determinismo entre plataformas y `commonTest` |
| `@ai_voice_engineer` | `api-gateway`, `web-platform` | Puertos de tutor y voz, Ktor Client, degradación sin red ni clave |
| `@graphics_engineer` | `multiplatform-migration` | Canvas común, decodificación de imágenes, Live2D en WebView/iframe y assets |
| `@ui_ux_designer` | `web-platform` | Tokens compartidos, diseño adaptativo, accesibilidad y layout de escritorio |
| `@qa_engineer` | `repository-deep-analysis`, `web-platform` | Pirámide de pruebas, `commonTest`, pruebas de navegador y contratos del BFF |
| `@security_engineer` | `api-gateway`, `web-platform` | Amenaza web, CSP, custodia de claves, PIN en navegador y privacidad infantil |
| `@devops_engineer` | `devops-infrastructure`, `web-platform` | CI matriz, hosting estático, BFF, entornos, secretos y releases |
| `@technical_writer` | `repository-deep-analysis` | ADR, guía de migración y documentación trazable al código |

---

## 5. Informe de Conocimiento Obligatorio

Toda skill que emita una orden, ticket, directiva o recomendación accionable debe devolver, en el mismo turno, un **informe de conocimiento** en formato copy-pasteable. Sin informe, la orden no es válida y el agente receptor debe rechazarla.

### 5.1 Reglas

1. Se entrega junto con la orden, nunca después ni en un turno separado.
2. Va dentro de un bloque de código con cuatro comillas invertidas para que se copie sin perder formato.
3. Se escribe en español, con Cero Emojis, sin claves, tokens, PII ni rutas locales absolutas.
4. Separa siempre hechos verificados de supuestos. Lo no comprobado se declara como duda, no como certeza.
5. Incluye la orden completa y literal, no un resumen.
6. Cita las fuentes consultadas con ruta relativa al repositorio.
7. Declara el comando de verificación y su criterio de aceptación.
8. Si la skill solo investiga y no emite orden, el informe se rotula "sin orden" y puede omitirse.
9. `@orquestador` adjunta el informe al ticket y lo archiva en el cierre.

### 5.2 Plantilla canónica

````markdown
## Informe de conocimiento

- Skill: <nombre de la skill>
- Agente que la invoca: @<rol>
- Fase: <F0 a F8>
- Fecha: <AAAA-MM-DD>
- Motivo: <requerimiento del usuario en una frase>

## Fuentes consultadas
- `<ruta/relativa/archivo>`: <qué se verificó>
- `.antigravity/<documento>.md`: <regla aplicada>

## Hechos verificados
1. <hallazgo con evidencia: archivo, línea o comando>

## Supuestos y dudas
1. <lo que no se pudo comprobar y por qué>

## Decisión
<qué se ordena y por qué, en dos o tres frases>

## Orden emitida
<texto completo y literal del ticket o directiva>

## Riesgos
- <riesgo>: <mitigación>

## Verificación
- Comando: <comando exacto>
- Criterio de aceptación: <resultado esperado>

## Siguiente paso
<rol y ticket que continúa>
````

---

## 6. Comandos de Referencia

```bash
# Matriz actual verificada (:shared + :androidApp + :webApp + :server)
./gradlew :shared:testDebugUnitTest :androidApp:testDebugUnitTest :server:test :webApp:compileKotlinWasmJs --console=plain

# Ensamblado de variantes Android
./gradlew :androidApp:assembleDebug :androidApp:assembleRelease --console=plain

# Servir la web en desarrollo
./gradlew :webApp:wasmJsBrowserDevelopmentRun

# Estado del repositorio
git status --short
git diff --stat
git log --oneline -10

# Dispositivo
adb devices
adb install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
adb logcat -s HaruDebug:I

# QA automatizado
SKIP_INSTALL=1 bash scripts/qa_device_loop_v3.sh 1
```

### Variables de entorno del BFF

```properties
GEMINI_API_KEY=
ELEVENLABS_API_KEY=
ELEVENLABS_VOICE_ID=
CORS_ALLOWED_ORIGINS=
```

Nunca se commitean ni se exponen al cliente.

---

## 7. Protocolo ante Duda

Si un agente no tiene certeza de si un comando o archivo está en su jurisdicción:

1. Detenerse.
2. Consultar `.antigravity/architecture.md` y este documento.
3. Escalar a `@orquestador` con la ruta exacta y la acción propuesta.
4. `@orquestador` consulta al usuario si la acción es destructiva o introduce un rol nuevo.
