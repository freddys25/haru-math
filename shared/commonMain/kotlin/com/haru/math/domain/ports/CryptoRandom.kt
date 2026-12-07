package com.haru.math.domain.ports

/**
 * Generacion segura de numeros aleatorios para criptografia local.
 */
expect object CryptoRandom {
    fun nextInt(max: Int): Int
    fun nextBytes(array: ByteArray)
}