package com.haru.math.domain.ports

/**
 * Almacenamiento de clave-valor multiplataforma para datos sensibles.
 *
 * Android: EncryptedSharedPreferences respaldado por Keystore.
 * Wasm: IndexedDB (asincrono por naturaleza).
 *
 * Las operaciones son suspendidas porque el backend web no expone API
 * sincrona; Android las resuelve conmutando al hilo de E/S.
 */
expect object SecureStore {
    suspend fun read(key: String): String?
    suspend fun write(key: String, value: String)
    suspend fun delete(key: String)
}
