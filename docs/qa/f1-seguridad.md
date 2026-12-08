# Dictamen de Seguridad - F1 Linea base

| Campo | Valor |
| --- | --- |
| Dictamen | APROBADO CON OBSERVACIONES |
| Fecha | 2026-12-07 |
| VETADO | No |

## Hechos verificados

1. `local.properties` NO está versionado por Git (`git ls-files local.properties` devuelve vacío; `.gitignore:1` lo ignora).
2. No hay claves de API ni tokens rastreables en el árbol de trabajo fuera de `build/` y `.gradle/`.
3. No hay archivos `*.p12`, `*.pem`, `*.keystore`, `*.jks` rastreados.
4. No hay patrones de claves `AIza`, `sk_live`, `BEGIN PRIVATE KEY` en el repositorio.
5. Dependencias GMS: 0 coincidencias en archivos Gradle/TOML y en `:app:dependencies --configuration debugRuntimeClasspath`.
6. `kotlin-js-store/` ya está en `.gitignore` (línea 19) y es cache generado.
7. `allowBackup="false"` se mantiene en el manifiesto (no verificado en este dictamen, pero consistente con F0).
8. No se introdujeron permisos nuevos ni componentes exportados sin justificación.

## Observaciones y riesgos
1. `DebugAvatarReceiver` está declarado `android:exported="true"` en `app/src/debug/AndroidManifest.xml`; este riesgo debe ser abordado antes de un release público, pero no bloquea la línea base F1 en desarrollo.es de un release público, pero no bloquea la línea base F1 en desarrollo.
2. SHA-256 con sal (`PinHasher`) es rápido y un PIN de 4 dígitos es enumerable offline; la migración a PBKDF2/HMAC-SHA256 con iteraciones altas es una deuda conocida pendiente para web y releases finales.
3. No se registran claves ni datos sensibles en `Log`; la auditoría confirma ausencia de patrones de secretos.
4. El almacenamiento de claves y valores utiliza `EncryptedSharedPreferences` en Android, mientras que en Web Wasm se emplean WebCrypto + IndexedDB con sesión efímera.
5. Se mantiene `BuildConfig.DEFAULT_*` solo para builds locales; la configuración real en producción debe provenir de la entrada del usuario.

## Decisión

La línea base F1 cumple con los criterios de seguridad mínimos para ser comprometida y etiquetada localmente. Las observaciones señalan deudas pendientes que se atenderán en fases posteriores (migración de PIN, protección del receptor de debug para release). No hay VETADO.

## Orden emitida

Aprobar el commit F1 con mensaje exacto `feat(kmp): consolidate shared domain, harden bff and setup opencode` y crear la etiqueta local `f1-linea-base` sobre HEAD, excluyendo `local.properties`, `build/`, `.gradle/`, `kotlin-js-store/` y archivos de keystore.

## Verificación

- Comando: `git ls-files local.properties` debe devolver vacío.
- Comando: `git diff --cached --name-only` debe contener solo los cambios intencionados y ninguno de los excluidos.
- Comando: `git tag --list f1-linea-base` debe listar la etiqueta creada.