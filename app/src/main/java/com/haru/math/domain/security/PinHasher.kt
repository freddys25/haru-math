package com.haru.math.domain.security

import java.security.MessageDigest
import java.security.SecureRandom

/** PIN de 4 dígitos guardado como SHA-256 con sal; nunca en texto plano. */
object PinHasher {

    private const val SALT_BYTES = 16

    fun newSalt(): String {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        return salt.joinToString("") { "%02x".format(it) }
    }

    fun hash(pin: String, saltHex: String): String {
        require(pin.length == 4 && pin.all { it.isDigit() }) { "El PIN debe tener 4 dígitos." }
        val salt = saltHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val digest = MessageDigest.getInstance("SHA-256").digest(salt + pin.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verify(pin: String, saltHex: String, expectedHash: String): Boolean {
        val actual = runCatching { hash(pin, saltHex) }.getOrElse { return false }
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8),
        )
    }
}
