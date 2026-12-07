package com.haru.math.domain.ports

@JsFun(
    "(size) => { const a = new Uint8Array(size); crypto.getRandomValues(a); return Array.from(a).join(','); }"
)
private external fun secureRandomCsv(size: Int): String

/**
 * Implementacion wasmJs de CryptoRandom sobre Web Crypto API.
 * getRandomValues es sincrono, por lo que respeta el contrato sin suspenderse.
 */
actual object CryptoRandom {

    actual fun nextInt(max: Int): Int {
        require(max > 0) { "max debe ser positivo" }
        val bytes = randomBytes(4)
        val value = ((bytes[0].toInt() and 0xFF) shl 24) or
            ((bytes[1].toInt() and 0xFF) shl 16) or
            ((bytes[2].toInt() and 0xFF) shl 8) or
            (bytes[3].toInt() and 0xFF)
        return (value and 0x7FFFFFFF) % max
    }

    actual fun nextBytes(array: ByteArray) {
        val random = randomBytes(array.size)
        random.copyInto(array)
    }

    private fun randomBytes(size: Int): ByteArray {
        if (size == 0) return ByteArray(0)
        val parts = secureRandomCsv(size).split(',')
        return ByteArray(size) { index -> parts[index].trim().toInt().toByte() }
    }
}
