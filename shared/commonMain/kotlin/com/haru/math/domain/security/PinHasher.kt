package com.haru.math.domain.security

/**
 * PIN de 4 dígitos guardado como hash con sal; nunca en texto plano.
 * 
 * Soporta dos formatos de hash:
 * - SHA-256 (sin prefijo): usado por [hash] y [verify]. Verificación síncrona. Formato legado v1.
 * - PBKDF2 con 100,000 iteraciones (prefijo "pbkdf2:"): usado por [hashV2] y [verifyAsync]. Formato v2.
 *
 * expect/actual: las implementaciones específicas por plataforma (Android, Wasm)
 * proveen el comportamiento criptográfico; esta definición común solo declara
 * la firma de la API.
 */
expect object PinHasher {

    /**
     * Genera una nueva sal criptográfica aleatoria de 16 bytes en formato hexadecimal.
     */
    fun newSalt(): String

    /**
     * Hash SHA-256 del PIN usando la sal proporcionada.
     * Formatea: salHex + pin => SHA-256 => hex.
     */
    fun hash(pin: String, saltHex: String): String

    /**
     * Verifica un hash SHA-256 de forma síncrona.
     * Lanza [IllegalStateException] si el hash esperado tiene prefijo PBKDF2.
     */
    fun verify(pin: String, saltHex: String, expectedHash: String): Boolean

    /**
     * Genera un hash PBKDF2-HMAC-SHA256 (v2) con prefijo "pbkdf2:" a partir de la sal dada.
     *
     * Es una operación read-only: no persiste ni reemplaza el hash anterior.
     * Suspend por ser CPU-bound; no debe ejecutarse en el hilo principal.
     */
    suspend fun hashV2(pin: String, saltHex: String): String

    /**
     * Verifica un hash de forma asíncrona.
     * - Si [expectedHash] empieza con "pbkdf2:", usa PBKDF2 con Web Crypto (Wasm) o Java Crypto (Android).
     * - En otro caso, delega a [verify] (SHA-256).
     * 
     * Este método es el único soportado para hashes PBKDF2.
     */
    suspend fun verifyAsync(pin: String, saltHex: String, expectedHash: String): Boolean
    
    /**
     * Verifica si un hash tiene el prefijo PBKDF2 v2 ("pbkdf2:").
     */
    fun isPbkdf2(hash: String): Boolean
}