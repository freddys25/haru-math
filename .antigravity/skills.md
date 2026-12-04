# Catálogo de Skills y Comandos Autorizados — Haru Math

## 1. Principio de Mínimo Privilegio

Cada agente opera exclusivamente dentro de su jurisdicción (ver `AGENTS.md`). Ejecutar acciones fuera del alcance asignado requiere autorización explícita de `@orquestador` y del usuario.

---

## 2. Lista Negra (Blacklist)

Bajo ninguna circunstancia un agente debe solicitar o ejecutar:

1. **Destrucción de datos o código:**
   - Borrado recursivo fuera de `build/`, `app/build/`, `.gradle/` y cachés locales.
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
| `@android_dev` | Editar `ui/` (salvo avatar/gráficos), `state/`, `MainActivity.kt`; `./gradlew :app:assembleDebug` | Tocar dominio, voz, Keystore, manifiesto |
| `@math_engineer` | Editar `domain/math`, `domain/curriculum`, `domain/lab`, `domain/progress`; `:app:testDebugUnitTest` | Tocar UI, red, cifrado |
| `@ai_voice_engineer` | Editar `data/tutor`, `data/voice`, `domain/tutor`, `VoiceConversationController` | Tocar dominio matemático, UI de pantallas, Keystore |
| `@graphics_engineer` | Editar `graphics/`, `ui/avatar/`, `data/avatar/`; compilar | Tocar ViewModels ajenos, dominio, red |
| `@ui_ux_designer` | Editar `ui/components`, `ui/theme`, `ui/map`, `ui/screens`, capa visual de `ui/onboarding` | Lógica de negocio, red, persistencia |
| `@qa_engineer` | Editar `app/src/test/`, `scripts/qa_*`, `ui/QaTags.kt`, `debug/`; ejecutar pruebas y ADB | Modificar producción para "hacer pasar" pruebas |
| `@security_engineer` | Auditar todo; editar `data/security`, `data/settings`, manifiesto y reglas de secretos | Debilitar cifrado, PIN o `allowBackup` |
| `@devops_engineer` | Git, Gradle wrapper, `.github/`, releases; `adb install` | Force push, borrar historial, publicar sin auditoría |
| `@technical_writer` | Editar `README.md`, `docs/`, reportes | Editar código de producción |

---

## 4. Skills Disponibles

| Skill | Ubicación | Uso |
| --- | --- | --- |
| `repository-deep-analysis` | `.agent/skills/repository-deep-analysis/SKILL.md` | Auditoría e ingeniería inversa del repositorio |
| `devops-infrastructure` | `.agent/skills/devops-infrastructure/SKILL.md` | Git/GitHub, Gradle, CI y releases Android |

---

## 5. Comandos de Referencia

```bash
# Verificación mínima obligatoria
./gradlew :app:testDebugUnitTest :app:assembleDebug

# Estado del repositorio
git status --short
git diff --stat
git log --oneline -10

# Dispositivo
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -s HaruDebug:I

# QA automatizado
SKIP_INSTALL=1 bash scripts/qa_device_loop_v3.sh 1
```

---

## 6. Protocolo ante Duda

Si un agente no tiene certeza de si un comando o archivo está en su jurisdicción:

1. Detenerse.
2. Consultar `.antigravity/architecture.md` y este documento.
3. Escalar a `@orquestador` con la ruta exacta y la acción propuesta.
4. `@orquestador` consulta al usuario si la acción es destructiva o introduce un rol nuevo.
