package com.haru.math.data.settings

import com.haru.math.domain.security.PinHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Persistencia minima del PIN, desacoplada de Android para poder probarla. */
interface PinCredentialStore {
    val salt: String?
    val hash: String?
    fun save(salt: String, hash: String)
    fun clear()
}

/** Regla canonica: PIN parental de exactamente 4 digitos. */
object PinFormat {
    const val LENGTH = 4

    fun isValid(pin: String): Boolean =
        pin.length == LENGTH && pin.all { it in '0'..'9' }
}

/**
 * Creacion y verificacion del PIN con PBKDF2 v2.
 *
 * `setPin` crea o reemplaza el PIN validando solo el formato; no exige que
 * exista un PIN previo. `changePin` es el camino que exige el PIN actual.
 */
class PinCredentialManager(private val store: PinCredentialStore) {

    suspend fun setPin(pin: String): Boolean {
        if (!PinFormat.isValid(pin)) return false
        val salt = PinHasher.newSalt()
        val hashed = withContext(Dispatchers.Default) { PinHasher.hashV2(pin, salt) }
        store.save(salt, hashed)
        return true
    }

    suspend fun changePin(currentPin: String, newPin: String): Boolean {
        if (!verifyPinAsync(currentPin)) return false
        return setPin(newPin)
    }

    fun hasPin(): Boolean = store.salt != null && store.hash != null

    /** Verificacion asincrona con rehash-on-verify de hashes v1 a v2. */
    suspend fun verifyPinAsync(input: String, stored: String? = null): Boolean {
        val salt = store.salt ?: return false
        val storedHash = stored ?: store.hash ?: return false

        val verified = withContext(Dispatchers.Default) {
            when {
                PinHasher.isPbkdf2(storedHash) -> PinHasher.verifyAsync(input, salt, storedHash)
                else -> PinHasher.verify(input, salt, storedHash)
            }
        }

        if (verified && !PinHasher.isPbkdf2(storedHash)) {
            val newHash = withContext(Dispatchers.Default) { PinHasher.hashV2(input, salt) }
            store.save(salt, newHash)
        }
        return verified
    }

    /** Verificacion sincronica solo para hashes v1; rechaza PBKDF2. */
    fun verifyPin(pin: String): Boolean {
        val salt = store.salt ?: return false
        val storedHash = store.hash ?: return false
        if (PinHasher.isPbkdf2(storedHash)) return false
        return PinHasher.verify(pin, salt, storedHash)
    }
}
