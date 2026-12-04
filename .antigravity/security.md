# Modelo de Seguridad y Directrices DevSecOps — Haru Math

## 1. Principios

Haru Math maneja dos activos sensibles: **claves de API de terceros** (Gemini, ElevenLabs) y **datos de un menor** (nombre y edad opcionales). El modelo de seguridad se apoya en cinco pilares:

1. **Mínimo privilegio.** Solo los permisos estrictamente necesarios: `INTERNET` y `RECORD_AUDIO`.
2. **Secretos fuera del código y del repositorio.** Sin claves en Git, en logs ni en texto plano en disco.
3. **Cifrado en reposo.** Toda credencial y dato parental se guarda con Android Keystore.
4. **Superficie de ataque mínima.** Sin componentes exportados en release, sin GMS, sin telemetría.
5. **Degradación segura.** Si falta una clave o falla la red, la app pierde la función opcional, no la integridad ni la privacidad.

---

## 2. Gestión de Claves de API

### 2.1 Fuentes permitidas

| Fuente | Uso | Riesgo |
| --- | --- | --- |
| Onboarding / ajustes parentales | Fuente principal | Ninguno si se cifra |
| `local.properties` (`HARU_GEMINI_API_KEY`, `HARU_ELEVENLABS_API_KEY`, `HARU_ELEVENLABS_VOICE_ID`) | Comodidad de desarrollo | **La clave queda embebida en `BuildConfig` dentro del APK** |
| Variable de entorno del sistema | CI controlado | Debe sanitizarse en logs |

### 2.2 Reglas

1. `local.properties` está en `.gitignore` y **nunca** se commitea.
2. Las claves capturadas por el usuario se guardan en `EncryptedSharedPreferences` (`ParentalSettingsStore`). Prohibido `SharedPreferences` plano para secretos.
3. `BuildConfig.DEFAULT_*` solo es aceptable en builds locales de desarrollo. Antes de publicar un release, las claves deben provenir del usuario en tiempo de ejecución, no del APK.
4. Prohibido registrar claves, cabeceras `x-goog-api-key` o `xi-api-key` en `Log`, reportes de error o capturas.
5. Prohibido incluir claves en `README.md`, `docs/`, issues o commits.

### 2.3 Rotación

Si una clave se expone (commit, log, APK publicado, captura), se considera comprometida y debe rotarse en el proveedor antes de continuar.

---

## 3. Cifrado en Reposo

| Dato | Mecanismo | Archivo |
| --- | --- | --- |
| Claves de API y ajustes parentales | `EncryptedSharedPreferences` con `MasterKey` AES256-GCM y cifrado de claves AES256-SIV / valores AES256-GCM | `data/settings/ParentalSettingsStore.kt` |
| Migración heredada | `CryptoBox` con AES-GCM y Keystore | `data/security/CryptoBox.kt` |
| PIN parental | SHA-256 con sal (`PinHasher`) | `domain/security/PinHasher.kt` |

**Deuda de seguridad conocida:** SHA-256 con sal es rápido y resistente a fuerza bruta solo si el PIN es largo; un PIN de 4 dígitos es trivialmente enumerable offline. Se recomienda migrar a PBKDF2/HMAC-SHA256 con iteraciones altas o a `BiometricPrompt` como segundo factor. Cualquier cambio debe mantener compatibilidad de lectura del PIN existente.

---

## 4. Seguridad en Red

- Todo endpoint debe ser HTTPS con validación de certificado por defecto. Prohibido `usesCleartextTraffic="true"` y prohibido aceptar certificados arbitrarios (`TrustManager` inseguro).
- Los clientes (Gemini, ElevenLabs) deben usar tiempos de espera, cancelación y fallback silencioso.
- Prohibido enviar a Gemini datos identificables del menor (nombre completo, edad exacta, ubicación). El contexto se limita a nivel, operación, intento y diagnóstico pedagógico.
- Prohibido enviar la respuesta correcta al tutor remoto.
- Las peticiones se ejecutan en `Dispatchers.IO`; la UI nunca bloquea.

---

## 5. Superficie de Componentes Android

1. `MainActivity` es la única actividad exportada.
2. **Riesgo vigente:** `DebugAvatarReceiver` está declarado `android:exported="true"` en el manifiesto principal, con acciones `com.harumath.DEBUG_AVATAR_STATE`, `com.haru.math.SET_AVATAR_STATE` y `com.haru.math.RESET_AVATAR_STATE`. Cualquier app instalada puede dispararlo. Debe moverse a un manifiesto de `debug` o protegerse con permiso de firma antes de publicar.
3. `allowBackup="false"` es obligatorio: evita extraer preferencias cifradas por respaldo.
4. Prohibido `android:debuggable="true"` fuera de debug.
5. Prohibido exponer `ContentProvider`, servicios o receptores sin justificación y permiso.

---

## 6. Permisos

| Permiso | Justificación | Comportamiento si se deniega |
| --- | --- | --- |
| `INTERNET` | Gemini y ElevenLabs | La app funciona con pedagogía y voz locales |
| `RECORD_AUDIO` | Entrada por voz con Vosk | Se desactiva solo la voz; el resto de la app sigue |

Reglas:

- No solicitar `RECORD_AUDIO` al arrancar; solo tras una acción explícita del usuario (micrófono radial o fin de pregunta de Haru).
- No capturar audio mientras el TTS habla.
- No almacenar audio; el PCM se procesa en memoria y se descarta.
- Cualquier permiso nuevo requiere justificación en el ticket y aprobación de `@security_engineer`.

---

## 7. Datos del Menor

- Sin cuentas, sin identificadores publicitarios, sin analítica.
- El nombre y la edad son opcionales y se guardan cifrados.
- Prohibido incluir datos del menor en prompts remotos, logs, capturas de QA o commits.
- El modo QA y el PIN parental protegen la configuración; no deben debilitarse para pruebas.

---

## 8. Autenticación Parental

- El PIN se solicita antes de abrir ajustes parentales y antes de activar el modo QA.
- El PIN se almacena como hash con sal; nunca en texto plano.
- Prohibido un PIN por defecto conocido; si no hay PIN configurado, la app debe pedir crearlo o bloquear el acceso.
- El modo QA es efímero y no altera el progreso real.

---

## 9. Lista de Verificación para `@security_engineer`

Antes de aprobar un cambio:

- [ ] No hay claves ni tokens en el diff.
- [ ] No se añadieron permisos ni componentes exportados sin justificación.
- [ ] Las nuevas llamadas de red son HTTPS y tienen timeout y fallback.
- [ ] Los nuevos datos persistentes usan cifrado.
- [ ] No se registran datos sensibles en `Log`.
- [ ] `allowBackup` sigue en `false`.
- [ ] Las dependencias nuevas no arrastran Google Play Services.
- [ ] El build de release no incluye receptores de debug activos.

---

## 10. Seguridad Web y BFF

1. **Custodia de claves:** Gemini y ElevenLabs solo existen en el servidor. Prohibido incluirlas en el bundle, `localStorage`, cookies o código fuente.
2. **BFF obligatorio:** la web nunca llama a los proveedores directamente; usa `POST /tutor` y `POST /tts`.
3. **CORS:** lista blanca de dominios; prohibido `Access-Control-Allow-Origin: *` en producción.
4. **Cuotas:** límite por IP y sesión anónima, tamaño máximo y timeout para evitar abuso y costo descontrolado.
5. **CSP:** política estricta, sin `unsafe-eval`, sin scripts de terceros y con recursos del propio dominio.
6. **PIN en navegador:** WebCrypto con PBKDF2 y sesión efímera; prohibido persistir el PIN en claro. Sin Keystore, la protección es menor y debe documentarse.
7. **Privacidad:** sin cookies de seguimiento, sin analítica de terceros y sin datos del menor en logs, métricas o service worker.
8. **Service worker:** solo assets estáticos versionados; prohibido cachear respuestas del BFF o audio.
9. **Transporte:** HTTPS obligatorio en web y BFF; HSTS en producción.

---

## 11. Veto de Seguridad

`@security_engineer` tiene potestad de veto preventivo sobre cualquier commit o despliegue que exponga credenciales, debilite el cifrado, amplíe permisos sin justificación o introduzca componentes exportados inseguros.
