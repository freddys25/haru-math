package com.haru.math.domain.security

/**
 * SHA-256 en Kotlin comun, sin APIs de plataforma.
 *
 * Se usa como respaldo determinista del PIN en todos los targets: el mismo
 * pin con la misma sal produce exactamente el mismo hash en Android y en web,
 * en linea con el principio de determinismo del dominio.
 */
internal object Sha256 {

    private val K: IntArray = longArrayOf(
        0x428a2f98L, 0x71374491L, 0xb5c0fbcfL, 0xe9b5dba5L, 0x3956c25bL, 0x59f111f1L, 0x923f82a4L, 0xab1c5ed5L,
        0xd807aa98L, 0x12835b01L, 0x243185beL, 0x550c7dc3L, 0x72be5d74L, 0x80deb1feL, 0x9bdc06a7L, 0xc19bf174L,
        0xe49b69c1L, 0xefbe4786L, 0x0fc19dc6L, 0x240ca1ccL, 0x2de92c6fL, 0x4a7484aaL, 0x5cb0a9dcL, 0x76f988daL,
        0x983e5152L, 0xa831c66dL, 0xb00327c8L, 0xbf597fc7L, 0xc6e00bf3L, 0xd5a79147L, 0x06ca6351L, 0x14292967L,
        0x27b70a85L, 0x2e1b2138L, 0x4d2c6dfcL, 0x53380d13L, 0x650a7354L, 0x766a0abbL, 0x81c2c92eL, 0x92722c85L,
        0xa2bfe8a1L, 0xa81a664bL, 0xc24b8b70L, 0xc76c51a3L, 0xd192e819L, 0xd6990624L, 0xf40e3585L, 0x106aa070L,
        0x19a4c116L, 0x1e376c08L, 0x2748774cL, 0x34b0bcb5L, 0x391c0cb3L, 0x4ed8aa4aL, 0x5b9cca4fL, 0x682e6ff3L,
        0x748f82eeL, 0x78a5636fL, 0x84c87814L, 0x8cc70208L, 0x90befffaL, 0xa4506cebL, 0xbef9a3f7L, 0xc67178f2L
    ).map { it.toInt() }.toIntArray()

    fun digest(message: ByteArray): ByteArray {
        val bitLength = message.size.toLong() * 8L
        val totalLength = ((message.size + 9 + 63) / 64) * 64
        val padded = ByteArray(totalLength)
        message.copyInto(padded)
        padded[message.size] = 0x80.toByte()
        for (index in 0 until 8) {
            padded[totalLength - 1 - index] = ((bitLength ushr (8 * index)) and 0xFF).toByte()
        }

        var h0 = 0x6a09e667
        var h1 = 0xbb67ae85.toInt()
        var h2 = 0x3c6ef372
        var h3 = 0xa54ff53a.toInt()
        var h4 = 0x510e527f
        var h5 = 0x9b05688c.toInt()
        var h6 = 0x1f83d9ab
        var h7 = 0x5be0cd19

        val schedule = IntArray(64)
        var blockOffset = 0
        while (blockOffset < totalLength) {
            for (index in 0 until 16) {
                val base = blockOffset + index * 4
                schedule[index] = ((padded[base].toInt() and 0xFF) shl 24) or
                    ((padded[base + 1].toInt() and 0xFF) shl 16) or
                    ((padded[base + 2].toInt() and 0xFF) shl 8) or
                    (padded[base + 3].toInt() and 0xFF)
            }
            for (index in 16 until 64) {
                val s0 = schedule[index - 15].rotateRight(7) xor
                    schedule[index - 15].rotateRight(18) xor
                    (schedule[index - 15] ushr 3)
                val s1 = schedule[index - 2].rotateRight(17) xor
                    schedule[index - 2].rotateRight(19) xor
                    (schedule[index - 2] ushr 10)
                schedule[index] = schedule[index - 16] + s0 + schedule[index - 7] + s1
            }

            var a = h0
            var b = h1
            var c = h2
            var d = h3
            var e = h4
            var f = h5
            var g = h6
            var h = h7

            for (index in 0 until 64) {
                val s1 = e.rotateRight(6) xor e.rotateRight(11) xor e.rotateRight(25)
                val choice = (e and f) xor (e.inv() and g)
                val temp1 = h + s1 + choice + K[index] + schedule[index]
                val s0 = a.rotateRight(2) xor a.rotateRight(13) xor a.rotateRight(22)
                val majority = (a and b) xor (a and c) xor (b and c)
                val temp2 = s0 + majority

                h = g
                g = f
                f = e
                e = d + temp1
                d = c
                c = b
                b = a
                a = temp1 + temp2
            }

            h0 += a
            h1 += b
            h2 += c
            h3 += d
            h4 += e
            h5 += f
            h6 += g
            h7 += h

            blockOffset += 64
        }

        val output = ByteArray(32)
        val state = intArrayOf(h0, h1, h2, h3, h4, h5, h6, h7)
        for (wordIndex in state.indices) {
            val value = state[wordIndex]
            output[wordIndex * 4] = (value ushr 24).toByte()
            output[wordIndex * 4 + 1] = (value ushr 16).toByte()
            output[wordIndex * 4 + 2] = (value ushr 8).toByte()
            output[wordIndex * 4 + 3] = value.toByte()
        }
        return output
    }

    private fun Int.rotateRight(bits: Int): Int = (this ushr bits) or (this shl (32 - bits))
}

private const val HEX_DIGITS = "0123456789abcdef"

/** Convierte bytes a hexadecimal en minusculas, igual que el formato JVM previo. */
internal fun ByteArray.toHex(): String {
    val builder = StringBuilder(size * 2)
    for (byte in this) {
        val value = byte.toInt() and 0xFF
        builder.append(HEX_DIGITS[value ushr 4])
        builder.append(HEX_DIGITS[value and 0x0F])
    }
    return builder.toString()
}

/** Decodifica una cadena hexadecimal a bytes. */
internal fun String.hexToBytes(): ByteArray {
    require(length % 2 == 0) { "La cadena hexadecimal debe tener longitud par." }
    return ByteArray(length / 2) { index ->
        val high = this[index * 2].digitToInt(16)
        val low = this[index * 2 + 1].digitToInt(16)
        ((high shl 4) or low).toByte()
    }
}

/** Comparacion en tiempo constante para hashes hexadecimales. */
internal fun constantTimeEquals(a: String, b: String): Boolean {
    if (a.length != b.length) return false
    var diff = 0
    for (index in a.indices) {
        diff = diff or (a[index].code xor b[index].code)
    }
    return diff == 0
}
