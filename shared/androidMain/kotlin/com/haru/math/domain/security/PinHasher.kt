package com.haru.math.domain.security

import com.haru.math.domain.ports.CryptoRandom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import java.security.spec.KeySpec

/**
 * Implementacion Android de PinHasher.
 *
 * Comparte el SHA-256 comun con el resto de targets para garantizar hashes
 * identicos; la entropia de la sal proviene de SecureRandom via CryptoRandom.
 * El formato v2 usa PBKDF2-HMAC-SHA256 con prefijo "pbkdf2:" y se ejecuta
 * fuera del hilo llamante por ser CPU-bound.
 */
actual object PinHasher {

    private const val ITERATIONS = 100_000
    private const val PREFIX_V2 = "pbkdf2:"

    actual fun newSalt(): String {
        val salt = ByteArray(16)
        CryptoRandom.nextBytes(salt)
        return salt.toHex()
    }

    actual fun isPbkdf2(hash: String): Boolean = hash.startsWith(PREFIX_V2)

    actual fun hash(pin: String, saltHex: String): String {
        validatePin(pin)
        val salt = saltHex.hexToBytes()
        return Sha256.digest(salt + pin.encodeToByteArray()).toHex()
    }

    actual suspend fun hashV2(pin: String, saltHex: String): String =
        withContext(Dispatchers.Default) {
            validatePin(pin)
            val salt = saltHex.hexToBytes()
            val spec: KeySpec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256)
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val hash = factory.generateSecret(spec).encoded
            "$PREFIX_V2${hash.toHex()}"
        }

    actual fun verify(pin: String, saltHex: String, expectedHash: String): Boolean {
        if (isPbkdf2(expectedHash)) {
            throw IllegalStateException("Verificacion PBKDF2 requiere contexto asincrono (usar verifyAsync)")
        }

        val actual = runCatching { hash(pin, saltHex) }.getOrNull() ?: return false
        return constantTimeEquals(actual, expectedHash)
    }

    actual suspend fun verifyAsync(pin: String, saltHex: String, expectedHash: String): Boolean {
        if (isPbkdf2(expectedHash)) {
            val actual = runCatching { hashV2(pin, saltHex) }.getOrNull() ?: return false
            return constantTimeEquals(actual, expectedHash)
        } else {
            return verify(pin, saltHex, expectedHash)
        }
    }

    private fun validatePin(pin: String) {
        require(pin.length == 4 && pin.all { it.isDigit() }) { "El PIN debe tener 4 digitos." }
    }
}