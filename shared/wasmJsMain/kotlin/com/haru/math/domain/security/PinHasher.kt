package com.haru.math.domain.security

import com.haru.math.domain.ports.CryptoRandom

/**
 * Implementacion wasmJs de PinHasher.
 *
 * Usa Web Crypto para la sal y SHA-256 en Kotlin comun para el hash, de modo
 * que el contrato permanece sincrono y el resultado coincide con Android.
 */
actual object PinHasher {

    actual fun newSalt(): String {
        val salt = ByteArray(16)
        CryptoRandom.nextBytes(salt)
        return salt.toHex()
    }

    actual fun hash(pin: String, saltHex: String): String {
        require(pin.length == 4 && pin.all { it.isDigit() }) { "El PIN debe tener 4 digitos." }
        val salt = saltHex.hexToBytes()
        return Sha256.digest(salt + pin.encodeToByteArray()).toHex()
    }

    actual fun verify(pin: String, saltHex: String, expectedHash: String): Boolean {
        val actual = runCatching { hash(pin, saltHex) }.getOrNull() ?: return false
        return constantTimeEquals(actual, expectedHash)
    }
}
