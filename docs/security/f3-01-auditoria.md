# Auditoria de Seguridad F3-01 - Haru Math

- Fecha: 2026-12-10
- Agente: @security_engineer
- Fase: F3 (consolidacion multiplataforma: :app -> :androidApp, UI portable en shared/commonMain)
- Rama: main
- Modo: solo lectura. Unica escritura: este reporte.
- Alcance: arbol de trabajo sin commit de F3 (renombrado de modulo, migracion de UI a shared/commonMain, clase GeminiTutorClient duplicada eliminada, firma release condicional).

## Dictamen

- Commit F3: APROBADO CON OBSERVACIONES (sin veto de commit). No se detectaron secretos en el codigo, en el bundle ni en el indice de Git, y los riesgos P0 previos (receptores de debug exportados en el manifiesto principal) estan corregidos.
- Release publicable: VETADO (NO APTO). El release actual no cumple los criterios de publicacion (firma release inactiva, ofuscacion desactivada, mecanismo BuildConfig.DEFAULT_* embebible).
- Condicion de commit: eliminar los artefactos verify_*.txt antes de confirmar (ver bloqueo B-1).

## Resumen por punto

| Punto | Tema | Resultado |
| --- | --- | --- |
| 1 | Archivos de firma/clave versionados | OK: cero coincidencias en git ls-files |
| 2 | haru_math_release.keystore | No rastreado, ignorado; reubicar fuera del repo |
| 3 | verify_*.txt | Sin rastrear y NO cubiertos por .gitignore (bloqueo B-1) |
| 4 | Manifiestos | OK: P0 resuelto; allowBackup=false; sin cleartext ni debuggable |
| 5 | Release | NO APTO: minify off, firma inactiva, BuildConfig embebible |
| 6 | Web/CSP y BFF | Directivas CSP presentes; connect-src con host de desarrollo http |
| 7 | Dependencias GMS | OK: ML Kit/TFLite tras bandera; sin GMS |
| 8 | Logs de clientes | OK sin claves ni PII; observaciones menores |

## Hallazgos por punto

### 1. Archivos de firma y claves versionados

Comando ejecutado:

    git ls-files | Select-String -Pattern 'keystore|jks|p12|pem|keystore\.properties|local\.properties'

Resultado: cero coincidencias. No hay *.keystore, *.jks, *.p12, *.pem, keystore.properties ni local.properties versionados.

Confirmacion explicita de la pregunta del ticket:

- haru_math_release.keystore: NO versionado (git ls-files --error-unmatch devuelve exit 1; git check-ignore -v lo reporta ignorado por .gitignore:3 *.keystore).
- keystore.properties: NO versionado y ausente en el arbol actual (Test-Path keystore.properties = ausente).
- keystore.properties.example: NO versionado y NO ignorado (.gitignore usa el patron exacto keystore.properties, que no cubre el sufijo .example). Contenido auditado: plantilla sin valores reales (storePassword y keyPassword vacios). Es apto para versionar.

### 2. Keystore de release

- Ruta: haru_math_release.keystore (raiz del repositorio).
- Tamano: 2774 bytes.
- Rastreado por Git: NO.
- Ignorado por .gitignore: SI (.gitignore:3 *.keystore).
- SHA-256: 8E0DD1C8E7F06F1CB23F0B8FAA8770EFF3844CB515ED302944F4BC1552160E00.

No se ha intentado leer ni extraer la contrasena (no se imprime ningun valor). Recomendacion: reubicar el keystore fuera del repositorio (por ejemplo, un directorio de secretos del usuario) y referenciarlo por la variable de entorno HARU_KEYSTORE_FILE. Ello evita que un git add -f accidental lo incorpore al historial.

### 3. Artefactos de verificacion sin rastrear

Archivos presentes, sin rastrear y no cubiertos por .gitignore (git check-ignore devuelve exit 1):

- verify_full.txt (34364 bytes)
- verify_out.txt (24218 bytes)
- verify_rel.txt (51300 bytes)
- verify_tests.txt (36554 bytes)

Escaneo de patrones de secreto (AIza..., x-goog-api-key, xi-api-key, HARU_*_API_KEY=..., sk-...) sobre los cuatro archivos: limpios, sin coincidencias. Aun asi, son artefactos de build que no deben entrar en el commit. Deben eliminarse antes de confirmar, o bien anadirse a .gitignore (accion de @devops_engineer; este reporte no modifica .gitignore).

Nota: en la primera inspeccion existia tambien f3_verify_matrix.txt (no rastreado). En la revision final ya no estaba presente en disco; se documenta como artefacto transitorio que tambien debe permanecer fuera del commit.

### 4. Manifiestos Android

Manifiesto principal androidApp/src/main/AndroidManifest.xml:

- android:allowBackup="false" presente en AndroidManifest.xml:12. OK.
- usesCleartextTraffic: ausente (comportamiento por defecto: sin cleartext). OK.
- android:debuggable: ausente. OK.
- Unica actividad exportada: MainActivity con android:exported="true" en AndroidManifest.xml:20 (necesario para el launcher). OK.
- Permiso de firma declarado: com.haru.math.permission.DEBUG_AVATAR con protectionLevel="signature" en AndroidManifest.xml:7-9.
- DebugAvatarReceiver y DebugTestReceiver: NO declarados en el manifiesto principal. P0 previo resuelto.

Manifiesto debug androidApp/src/debug/AndroidManifest.xml:

- DebugAvatarReceiver con android:exported="true" en AndroidManifest.xml:8, pero restringido por android:permission="com.haru.math.permission.DEBUG_AVATAR" (permiso de nivel signature, AndroidManifest.xml:9). Solo se fusiona en la variante debug. Correcto.

Registro dinamico en tiempo de ejecucion:

- MainActivity.kt:29-44: registerDebugReceiver() retorna sin registrar si !BuildConfig.DEBUG (MainActivity.kt:30). La llamada usa ContextCompat.RECEIVER_EXPORTED (MainActivity.kt:41) pero solo en debug.
- DebugTestReceiver.kt:13: if (!BuildConfig.DEBUG) return, defensa en profundidad.

Conclusion P0: la superficie de receptores exportados en release es nula.

### 5. Release

androidApp/build.gradle.kts:

- isMinifyEnabled = false en linea 75. Deuda de seguridad: no hay ofuscacion ni reduccion; facilita ingenieria inversa y expone nombres de clases.
- DEFAULT_GEMINI_API_KEY, DEFAULT_ELEVENLABS_API_KEY y DEFAULT_ELEVENLABS_VOICE_ID se inyectan en BuildConfig desde local.properties en lineas 57-59. Estado actual verificado (sin imprimir valores): las tres claves HARU_* estan ausentes o vacias en local.properties, por lo que hoy el APK no embebe claves reales. Riesgo: si se compila release con claves presentes, quedan embebidas en el APK y son extraibles. Debe restringirse a debug o eliminarse la inyeccion en release.
- Firma release condicional en lineas 62-71 y 77-79: si faltan keystore.properties o variables HARU_KEYSTORE_*, el APK release se genera sin firmar (keystore.properties ausente en el arbol actual). La logica no contiene contrasenas en el repositorio. Correcto como mecanismo, pero implica que el release actual no es distribuible.
- Dependencias sin Google Play Services (ver punto 7).

Dictamen de publicacion: NO APTO. Bloquean: firma release inactiva, isMinifyEnabled = false y el mecanismo de BuildConfig.DEFAULT_*.

### 6. Cliente web y BFF

webApp/src/wasmJsMain/resources/index.html:9 incluye las directivas exigidas:

- default-src 'self' - presente.
- object-src 'none' - presente.
- base-uri 'self' - presente.
- form-action 'self' - presente.
- frame-ancestors 'none' - presente.
- script-src 'self' 'wasm-unsafe-eval': wasm-unsafe-eval es necesario para Compose/Wasm; no es unsafe-eval (sin scripts de terceros). Aceptable.

Observacion O-1: connect-src 'self' http://localhost:8080 hardcodea un host de desarrollo con http (cleartext). En produccion debe eliminarse o sustituirse por el origen HTTPS del BFF.

webApp/src (Main.kt, Network.kt, WebClient.kt, index.html, manifest.json, iconos): sin claves ni cabeceras de proveedor (x-goog-api-key, xi-api-key, AIza, sk_). Sin service worker y sin cacheo de /tts o /tutor (grep vacio). manifest.json limpio.

shared/commonMain/kotlin/com/haru/math/data/BffHttpClient.kt:

- Sin claves; delega la custodia al BFF. HttpTimeout explicito 10/20/20 s (lineas 31-35). expectSuccess = false (linea 29). Cliente compartido reutilizable (linea 44).
- Observacion O-2: DEFAULT_BFF_BASE_URL = "http://localhost:8080" (linea 16) es un host de desarrollo en http. El comentario documenta la inyeccion de HTTPS en produccion; se acepta como valor por defecto de desarrollo, pero debe garantizarse HTTPS en el despliegue.

### 7. Dependencias y Google Play Services

- enableMlKitInk y enableTfliteInk por defecto false (androidApp/build.gradle.kts:15-16).
- ML Kit (com.google.mlkit:digital-ink-recognition) y TFLite solo dentro de if (enableMlKitInk) / if (enableTfliteInk) (lineas 133-138).
- Escaneo de settings.gradle.kts, build.gradle.kts, gradle/libs.versions.toml y modulos: sin google-services, play-services, firebase ni com.google.android.gms. La unica coincidencia com.google es ML Kit dentro del bloque condicional.
- Vosk (com.alphacephei:vosk-android) y androidx.security:security-crypto no arrastran GMS.

Resultado: OK.

### 8. Registro de logs

- Claves solo viajan en cabeceras, nunca en texto de log: x-goog-api-key (GeminiTutorClient.kt:189, :204), Authorization/Bearer (:203), xi-api-key (ElevenLabsTtsClient.kt:81, :137).
- GeminiTutorClient, BffTtsClient, VoiceManager, HybridVoiceOutput, NativeTtsEngine, VoskVoiceListener: sin claves ni datos del menor (nombre/edad) en logs.
- Observacion O-3: GeminiTutorClient.kt:82-85 (askDebug) registra QA_GEMINI con raw y text de la respuesta del tutor truncados a 180 caracteres. Es una ruta de QA; no contiene claves ni PII, pero conviene mantenerla tras bandera de depuracion.
- Observacion O-4: ElevenLabsTtsClient.kt:61 registra error.message, que incorpora el cuerpo de error del proveedor (hasta 300 caracteres). No incluye la clave ni PII.
- Observacion O-5: DebugLog no esta condicionado por bandera de debug (shared/androidMain/.../DebugLogger.kt:11-13, shared/wasmJsMain/.../DebugLogger.kt:9-11); emite siempre. El contenido actual no es sensible, pero se recomienda activarlo solo en debug.

## Bloqueos previos al commit

- B-1 (higiene, bloqueante): eliminar verify_full.txt, verify_out.txt, verify_rel.txt, verify_tests.txt (raiz del repositorio) antes de confirmar. Sin rastrear y no ignorados; un git add -A los incluiria. Evidencia: git check-ignore exit 1 sobre los cuatro.
- B-2 (recomendado, no bloqueante): no usar git add -A / git add .; confirmar solo los modulos androidApp/, shared/, webApp/, settings.gradle.kts y docs/.
- B-3 (recomendado): reubicar haru_math_release.keystore fuera del repositorio y referenciarlo por HARU_KEYSTORE_FILE.

## Veto de release publicable

- V-1: androidApp/build.gradle.kts:75 isMinifyEnabled = false - activar R8 y reglas ProGuard.
- V-2: androidApp/build.gradle.kts:57-59 BuildConfig.DEFAULT_GEMINI_API_KEY / DEFAULT_ELEVENLABS_API_KEY / DEFAULT_ELEVENLABS_VOICE_ID - restringir a debug; en release las claves deben provenir del usuario (almacen cifrado) y no embeber.
- V-3: firma release inactiva (sin keystore.properties/entorno) - configurar firma antes de publicar.

## Recomendaciones

1. Anadir a .gitignore los patrones verify_*.txt y f3_verify_matrix.txt (accion @devops_engineer).
2. Mover DebugTestReceiver, DebugTestBridge y DebugAvatarReceiver a androidApp/src/debug/ para no enviar codigo QA en release.
3. Retirar connect-src http://localhost:8080 del CSP de produccion y forzar HTTPS en DEFAULT_BFF_BASE_URL.
4. Condicionar DebugLog a compilacion debug.
5. Migrar el PIN de SHA-256 con sal a PBKDF2 con iteraciones o biometria (deuda vigente, fuera del alcance de F3).

## Lista de verificacion de seguridad

- [x] Sin claves ni tokens en el diff.
- [x] Sin componentes debug exportados en el manifiesto principal.
- [x] Llamadas de red HTTPS con timeout y fallback (Gemini/ElevenLabs HTTPS; BFF dev http documentado).
- [x] Nuevos datos persistentes con cifrado (sin cambios de persistencia en F3).
- [x] Sin datos sensibles en Log.
- [x] allowBackup="false" intacto.
- [x] Dependencias sin Google Play Services.
- [ ] Build de release sin receptores debug activos: receptores no declarados en release (cumple), pero release no publicable por V-1..V-3.

## Verificacion

- Comando de compilacion y pruebas de la matriz F3:

    ./gradlew :shared:allTests :androidApp:testDebugUnitTest :androidApp:assembleDebug :webApp:compileKotlinWasmJs :server:test

- Criterio de aceptacion: build y pruebas en verde; ausencia de verify_*.txt en git status; git ls-files sin coincidencias de firma/clave.

## Siguiente paso

@devops_engineer elimina los artefactos verify_*.txt y ajusta .gitignore; @orquestador registra el cierre del ticket y deriva las observaciones V-1..V-3 a un ticket de release para @android_dev y @security_engineer.