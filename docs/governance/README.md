# Gobernanza consolidada

Copia canónica de la documentación de arquitectura, convenciones, seguridad,
multiplataforma, flujos por módulo, laboratorio local y skills. Estos archivos
son la referencia para lectores humanos y para la documentación viva del
repositorio.

| Documento | Contenido |
| --- | --- |
| `architecture.md` | Topología de capas, módulos, flujo de datos y persistencia |
| `conventions.md` | Nomenclatura, Kotlin, Compose, dependencias, pruebas y Git |
| `security.md` | Claves, cifrado, red, permisos, privacidad infantil y BFF |
| `multiplataforma.md` | Reglas KMP/CMP, puertos, BFF y fases F0 a F8 |
| `flujos_de_trabajo_modulos.md` | RF/RN por módulo y criterios de aceptación |
| `laboratorio_local.md` | Procedimiento del laboratorio local |
| `skills.md` | Catálogo de skills y plantilla del informe de conocimiento |

## Relación con `.antigravity/` y `.opencode/`

`.antigravity/` se conserva como espejo de compatibilidad: `.opencode/` lo
referencia en las instrucciones de agentes y skills, por lo que borrarlo
rompería la configuración operativa de OpenCode. `.opencode/` es la fuente
operativa y no se modifica. `.agent/` también se conserva porque algunos
agentes de `.opencode/` mantienen referencias a él.

Cuando se actualice una regla, modificar primero el archivo de este directorio
y sincronizar el espejo de `.antigravity/` en el mismo cambio, sin tocar
`.opencode/`.
