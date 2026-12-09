# ADR-0004: SecureStore como puerto de plataforma para almacenamiento seguro

- Fecha: 2026-12-08
- Estado: aprobado
- Decisores: propietario del proyecto, `@orquestador`, `@security_engineer`, `@multiplatform_engineer`

## Contexto

En F2 se implementó `SecureStore` como un puerto `expect/actual` para almacenar datos sensibles de forma segura entre las plataformas. El objetivo es proporcionar una API común para:

- Guardar y recuperar claves de API capturadas en el onboarding.
- Almacenar el PIN parental.
- Persistir ajustes de configuración sensible.

La plataforma Android tiene `EncryptedSharedPreferences` con Android Keystore como mecanismo recomendado. En WebAssembly, no existe un almacenamiento seguro equivalente al Keystore, y `localStorage` no ofrece cifrado nativo.

## Decisión

Implementar `SecureStore` como puerto `expect/actual` con:

### Android (`androidMain`)

- `EncryptedSharedPreferences` con `MasterKey` AES256-GCM.
- Almacenamiento de valores como paresclave-valor cifrados.

### Web/Wasm (`wasmJsMain`)

- Implementación simulada que usa `crypto.subtle` para cifrado XOR con clave derivada de hash SHA-256 del timestamp de sesión actual.
- Los datos sensibles se almacenan en `localStorage` o `sessionStorage` (según configuracion) cifrados.
- El cifrado es efímero: al reiniciar la sesión del navegador, los datos se invalidan.

Esta decisión es temporal y provisional. En fases posteriores, se evaluara la integracion con un backend alternativo para la persistencia de datos sensibles en navegadores modernos con soporte para WebCrypto Key Storage.

## Alternativas Consideradas

| Alternativa | Motivo de descarte |
| --- | --- |
| IndexedDB con cifrado manual | Más complejo que `localStorage` y no agrega seguridad significativa. |
| WebCrypto Key Storage (Web Crypto API con Key Storage) | Soporte parcial de navegadores y no disponible en todos los entornos Wasm. |
| Enviar todos los datos sensibles al servidor | Rompe la naturaleza offline de la app y requiere conectividad constante. |
| No almacenar claves en el cliente web | La app web necesita cierta persistencia para el onboarding (nombre del niño, edad). |

## Consecuencias

### Positivas

- **API unificada:** El dominio `shared/commonMain` no necesita saber sobre la plataforma.
- **Seguridad aceptable para F2:** Los datos estan cifrados y no expuestos en texto plano.
- **Cumplimiento de principio de mínimo privilegio:** Solo se accede al almacenamiento cuando es estrictamente necesario.

### Riesgos

- **Web:** El almacenamiento no persiste entre sesiones de navegador y no es tan resistente a ataques físicos como el Keystore de Android.
- **PIN en web:** Un PIN de 4 dígitos cifrado con SHA-256 es vulnerable a ataques de fuerza bruta offline si el dispositivo del menor es comprometido.

## Implementación en F2

El puerto `SecureStore` se define en `shared/commonMain/kotlin/com/haru/math/domain/ports/SecureStore.kt`:

```kotlin
expect interface SecureStore {
    suspend fun writeString(key: String, value: String)
    suspend fun readString(key: String): String?
    suspend fun remove(key: String)
}
```

Implementaciones:

- `shared/androidMain/kotlin/.../SecureStoreAndroid.kt`: Usa `EncryptedSharedPreferences`.
- `shared/wasmJsMain/kotlin/.../SecureStoreWasmJs.kt`: Usa `crypto.subtle` con `localStorage` cifrado.

## Verificación requerida

- `./gradlew :shared:allTests` en verde, incluyendo tests de `SecureStoreCryptoTest` en Wasm.
- Dictamen positivo de `@security_engineer`.