package com.haru.math.domain.security

/**
 * PIN de 4 dígitos guardado como SHA-256 con sal; nunca en texto plano.
 * 
 * expect/actual: las implementaciones específicas por plataforma (Android, Wasm)
 * proveen el comportamiento criptográfico; esta definición común solo declara
 * la firma de la API.
 */
expect object PinHasher {

    fun newSalt(): String

    fun hash(pin: String, saltHex: String): String

    fun verify(pin: String, saltHex: String, expectedHash: String): Boolean
}