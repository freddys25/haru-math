package com.haru.math.domain.ports

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val DB_NAME = "haru_math_secure"
private const val DB_VERSION = 2
private const val VALUE_STORE_NAME = "secure"
private const val KEY_STORE_NAME = "secure_keys"
private const val KEY_RECORD_NAME = "aes-gcm"
private const val PAYLOAD_PREFIX = "v1:"

/**
 * Implementacion wasmJs de SecureStore sobre IndexedDB y Web Crypto.
 *
 * Los valores se cifran con AES-GCM antes de persistirse. IndexedDB guarda
 * unicamente `v1:` + base64(iv || ciphertext || tag). La clave AES es un
 * CryptoKey no extraible generado por el navegador y persistido como objeto
 * estructurado en un store separado; su material nunca pasa por Kotlin.
 *
 * Si un registro es invalido, proviene de la version sin cifrar o no se puede
 * descifrar, read devuelve null sin propagar el fallo a la UI.
 *
 * IndexedDB y crypto.subtle son asincronos; el contrato de commonMain es
 * suspendido y esta capa lo adapta con suspendCancellableCoroutine.
 */
actual object SecureStore {

    private var database: IdbDatabase? = null
    private var cachedKey: JsAny? = null
    private val keyMutex = Mutex()

    actual suspend fun read(key: String): String? {
        val stored = store(VALUE_STORE_NAME, "readonly").get(key).awaitStringResult() ?: return null
        if (!stored.startsWith(PAYLOAD_PREFIX)) return null
        val payload = stored.substring(PAYLOAD_PREFIX.length)
        return try {
            val cryptoKey = existingKey() ?: return null
            SecureStoreCrypto.decrypt(cryptoKey, payload)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            null
        }
    }

    actual suspend fun write(key: String, value: String) {
        val encrypted = SecureStoreCrypto.encrypt(loadOrCreateKey(), value)
        store(VALUE_STORE_NAME, "readwrite")
            .put(PAYLOAD_PREFIX + encrypted, key)
            .awaitCompletion()
    }

    actual suspend fun delete(key: String) {
        store(VALUE_STORE_NAME, "readwrite").delete(key).awaitCompletion()
    }

    private suspend fun loadOrCreateKey(): JsAny {
        cachedKey?.let { return it }
        return keyMutex.withLock {
            val existing = cachedKey
            if (existing != null) return@withLock existing
            val key = readStoredKey() ?: createAndStoreKey()
            cachedKey = key
            key
        }
    }

    private suspend fun existingKey(): JsAny? {
        cachedKey?.let { return it }
        return keyMutex.withLock {
            val current = cachedKey ?: readStoredKey()
            if (current != null) cachedKey = current
            current
        }
    }

    private suspend fun readStoredKey(): JsAny? {
        val transaction = currentDatabase().transaction(KEY_STORE_NAME, "readonly")
        return keyStoreGet(transaction, KEY_STORE_NAME, KEY_RECORD_NAME).awaitKeyResult()
    }

    private suspend fun createAndStoreKey(): JsAny {
        val key = SecureStoreCrypto.generateKey()
        val transaction = currentDatabase().transaction(KEY_STORE_NAME, "readwrite")
        keyStorePut(transaction, KEY_STORE_NAME, KEY_RECORD_NAME, key).awaitKeyCompletion()
        return key
    }

    private suspend fun store(storeName: String, mode: String): IdbObjectStore {
        return currentDatabase().transaction(storeName, mode).objectStore(storeName)
    }

    private suspend fun currentDatabase(): IdbDatabase {
        database?.let { return it }
        val opened = openDatabase()
        database = opened
        return opened
    }

    private suspend fun openDatabase(): IdbDatabase = suspendCancellableCoroutine { continuation ->
        val request = openIndexedDb(DB_NAME, DB_VERSION)
        request.onupgradeneeded = {
            val db = request.result
            if (db.objectStoreNames.contains(VALUE_STORE_NAME).not()) {
                db.createObjectStore(VALUE_STORE_NAME)
            }
            if (db.objectStoreNames.contains(KEY_STORE_NAME).not()) {
                db.createObjectStore(KEY_STORE_NAME)
            }
        }
        request.onsuccess = { continuation.resume(request.result) }
        request.onerror = {
            continuation.resumeWithException(IllegalStateException("No se pudo abrir IndexedDB"))
        }
    }

    private suspend fun IdbRequest.awaitStringResult(): String? =
        suspendCancellableCoroutine { continuation ->
            val request = this
            request.onsuccess = { continuation.resume(request.result) }
            request.onerror = {
                continuation.resumeWithException(IllegalStateException("Lectura IndexedDB fallida"))
            }
        }

    private suspend fun IdbRequest.awaitCompletion() =
        suspendCancellableCoroutine { continuation ->
            val request = this
            request.onsuccess = { continuation.resume(Unit) }
            request.onerror = {
                continuation.resumeWithException(IllegalStateException("Escritura IndexedDB fallida"))
            }
        }

    private suspend fun IdbKeyRequest.awaitKeyResult(): JsAny? =
        suspendCancellableCoroutine { continuation ->
            val request = this
            request.onsuccess = { continuation.resume(request.result) }
            request.onerror = {
                continuation.resumeWithException(IllegalStateException("Lectura de clave fallida"))
            }
        }

    private suspend fun IdbKeyRequest.awaitKeyCompletion() =
        suspendCancellableCoroutine { continuation ->
            val request = this
            request.onsuccess = { continuation.resume(Unit) }
            request.onerror = {
                continuation.resumeWithException(IllegalStateException("Escritura de clave fallida"))
            }
        }
}

@JsFun("(name, version) => indexedDB.open(name, version)")
private external fun openIndexedDb(name: String, version: Int): IdbOpenRequest

@JsFun("(transaction, storeName, key) => transaction.objectStore(storeName).get(key)")
private external fun keyStoreGet(
    transaction: IdbTransaction,
    storeName: String,
    key: String,
): IdbKeyRequest

@JsFun("(transaction, storeName, key, value) => transaction.objectStore(storeName).put(value, key)")
private external fun keyStorePut(
    transaction: IdbTransaction,
    storeName: String,
    key: String,
    value: JsAny,
): IdbKeyRequest

private external interface IdbOpenRequest {
    val result: IdbDatabase
    var onupgradeneeded: (() -> Unit)?
    var onsuccess: (() -> Unit)?
    var onerror: (() -> Unit)?
}

private external interface IdbDomStringList {
    fun contains(name: String): Boolean
}

private external interface IdbDatabase {
    val objectStoreNames: IdbDomStringList
    fun createObjectStore(name: String)
    fun transaction(storeName: String, mode: String): IdbTransaction
}

private external interface IdbTransaction {
    fun objectStore(name: String): IdbObjectStore
}

private external interface IdbObjectStore {
    fun get(key: String): IdbRequest
    fun put(value: String, key: String): IdbRequest
    fun delete(key: String): IdbRequest
}

private external interface IdbRequest {
    val result: String?
    var onsuccess: (() -> Unit)?
    var onerror: (() -> Unit)?
}

private external interface IdbKeyRequest {
    val result: JsAny?
    var onsuccess: (() -> Unit)?
    var onerror: (() -> Unit)?
}
