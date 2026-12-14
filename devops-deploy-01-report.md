## Informe de conocimiento

- Skill: devops-infrastructure
- Agente que la invoca: @devops_engineer
- Fase: F7 (CI matriz y despliegue)
- Fecha: 2026-12-13
- Motivo: Implementar Dockerfile para el servidor Ktor y Workflow de GitHub Actions para desplegar la web en Vercel

## Fuentes consultadas
- `server/build.gradle.kts`: verificación de plugin `application` y `mainClass` configurada como `com.haru.math.server.ApplicationKt`
- `server/src/main/kotlin/com/haru/math/server/Application.kt`: confirmación de que el puerto se lee de variable de entorno `PORT` con fallback a 8080
- `webApp/build.gradle.kts`: confirmación de tarea `wasmJsBrowserDistribution` disponible
- `.antigravity/agents/devops_engineer.md`: jurisdicción y reglas de CI/secrets
- `.antigravity/laboratorio_local.md`: sección 9.2 comandos multiplataforma y variables del BFF
- `.antigravity/skills.md`: plantilla canónica de informe de conocimiento (sección 5.2)

## Hechos verificados
1. El módulo `server` usa el plugin Gradle `application` y define `mainClass = "com.haru.math.server.ApplicationKt"`, lo que genera el script de arranque en `build/install/server/bin/server` tras `installDist`.
2. La aplicación Ktor lee el puerto desde `System.getenv("PORT")` con fallback a 8080, compatible con Render y otros proveedores.
3. El módulo `webApp` expone la tarea `wasmJsBrowserDistribution` para generar la distribución estática Wasm lista para hosting.
4. El repositorio no tiene directorio `.github/workflows/` previo; se crea ahora.
5. Los secretos requeridos por la acción de Vercel (`VERCEL_TOKEN`, `VERCEL_ORG_ID`, `VERCEL_PROJECT_ID`) se referencian exclusivamente mediante `${{ secrets.* }}`; no hay valores hardcoded.

## Supuestos y dudas
1. Se asume que la imagen base `eclipse-temurin:17-jdk` y `eclipse-temurin:17-jre` están disponibles en Docker Hub y son compatibles con la arquitectura del runner (linux/amd64).
2. No se ha probado la construcción local de la imagen Docker por ausencia de Docker en el entorno de trabajo; la sintaxis del Dockerfile sigue prácticas estándar multi-stage.
3. La acción `amondnet/vercel-action@v25` es la versión estable recomendada en la documentación de Vercel para GitHub Actions al momento de la escritura.

## Decisión
Se crean dos archivos:
- `server/Dockerfile`: build multi-stage que compila la distribución del servidor con Gradle y la ejecuta en una imagen JRE ligera, exponiendo puerto 8080 y respetando variable `PORT`.
- `.github/workflows/deploy-web-vercel.yml`: workflow disparado en push a `main` y manual (`workflow_dispatch`), que compila la distribución Wasm y la publica en Vercel producción usando secretos de GitHub Actions.

## Orden emitida
Se han creado los siguientes archivos en el repositorio:
1. `server/Dockerfile` (contenido completo según especificación del ticket).
2. `.github/workflows/deploy-web-vercel.yml` (contenido completo según especificación del ticket).

No se ha ejecutado `git push`, `git commit` ni ninguna operación de control de versiones; los archivos quedan listos para revisión y commit por el usuario.

## Riesgos
- Riesgo: La imagen Docker no se ha validado en entorno local por falta de Docker. Mitigación: Probar `docker build -t haru-server ./server` y `docker run -p 8080:8080 haru-server` antes de usar en producción.
- Riesgo: Los secretos de Vercel deben configurarse en GitHub Actions antes del primer disparo del workflow. Mitigación: Documentar pasos de configuración en el informe.
- Riesgo: El workflow usa `amondnet/vercel-action@v25` que es una acción de terceros. Mitigación: Revisar changelog de la acción periódicamente y fijar versión por hash si se requiere supply-chain hardening.

## Verificación
- Comando: `cat server/Dockerfile` y `cat .github/workflows/deploy-web-vercel.yml`
- Criterio de aceptación: Ambos archivos existen, no contienen secretos ni claves hardcoded, usan sintaxis válida (Dockerfile multi-stage, YAML GitHub Actions), y referencian secretos exclusivamente vía `${{ secrets.* }}`.

## Siguiente paso
@orquestador: Revisar archivos, configurar los 3 secretos en GitHub Actions (Settings > Secrets and variables > Actions) y commitear cuando se apruebe. @qa_engineer: Validar que el workflow pase en CI tras commit. @security_engineer: Auditar que la imagen Docker y el workflow no introduzcan superficie de ataque.
