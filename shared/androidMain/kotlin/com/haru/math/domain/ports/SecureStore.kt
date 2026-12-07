package com.haru.math.domain.ports

/**
 * Implementacion Android de SecureStore.
 *
 * Pendiente: sustituir el stub por EncryptedSharedPreferences respaldado por
 * Keystore cuando exista el target Android de :shared (fase F2). Mientras el
 * modulo solo compila wasmJs, esta implementacion conserva el contrato.
 */
actual object SecureStore {
    actual suspend fun read(key: String): String? = null
    actual suspend fun write(key: String, value: String) {}
    actual suspend fun delete(key: String) {}
}
