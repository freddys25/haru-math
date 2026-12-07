package com.haru.math.domain.ports

import java.security.SecureRandom

actual object CryptoRandom {
    actual fun nextInt(max: Int): Int = SecureRandom().nextInt(max)
    actual fun nextBytes(array: ByteArray) = SecureRandom().nextBytes(array)
}