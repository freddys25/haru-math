package com.haru.math.domain.security

import com.haru.math.domain.ports.CryptoRandom

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Implementacion wasmJs de PinHasher.
 *
 * Usa Web Crypto para la sal y para PBKDF2 (v2), manteniendo compatibilidad
 * con el legado SHA-256 (v1).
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

    /**
     * Version sincrona de hash que usa SHA-256 (v1).
     * Se mantiene para el contrato actual de [PinHasher].
     */
    actual fun hash(pin: String, saltHex: String): String {
        validatePin(pin)
        val salt = saltHex.hexToBytes()
        return Sha256.digest(salt + pin.encodeToByteArray()).toHex()
    }

    /**
     * Version asincrona que usa PBKDF2 con 100,000 iteraciones (v2).
     * Implementa el contrato comun [PinHasher.hashV2] mediante Web Crypto.
     */
    actual suspend fun hashV2(pin: String, saltHex: String): String {
        validatePin(pin)
        val hashHex = awaitPromise(jsPbkdf2(pin, saltHex, ITERATIONS))
            ?: throw IllegalStateException("Web Crypto no devolvio el hash PBKDF2")
        return "$PREFIX_V2$hashHex"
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
            val actual = runCatching { hash(pin, saltHex) }.getOrNull() ?: return false
            return constantTimeEquals(actual, expectedHash)
        }
    }

    private fun validatePin(pin: String) {
        require(pin.length == 4 && pin.all { it.isDigit() }) { "El PIN debe tener 4 digitos." }
    }
}

private suspend fun awaitPromise(promise: JsAny): String? =
    suspendCancellableCoroutine { continuation ->
        jsAwaitPromise(
            promise = promise,
            onOk = { value -> if (continuation.isActive) continuation.resume(value) },
            onErr = {
                if (continuation.isActive) {
                    continuation.resumeWithException(
                        IllegalStateException("Operacion PBKDF2 fallida"),
                    )
                }
            },
        )
    }

@JsFun(
    """
    (pin, saltHex, iterations) => (async () => {
        const salt = new Uint8Array(saltHex.match(/.{1,2}/g).map(byte => parseInt(byte, 16)));
        const encoder = new TextEncoder();
        const pinData = encoder.encode(pin);
        
        const baseKey = await crypto.subtle.importKey(
            'raw',
            pinData,
            'PBKDF2',
            false,
            ['deriveBits']
        );
        
        const derivedBits = await crypto.subtle.deriveBits(
            {
                name: 'PBKDF2',
                salt: salt,
                iterations: iterations,
                hash: 'SHA-256'
            },
            baseKey,
            256
        );
        
        const hashArray = Array.from(new Uint8Array(derivedBits));
        return hashArray.map(b => b.toString(16).padStart(2, '0')).join('');
    })()
    """
)
private external fun jsPbkdf2(pin: String, saltHex: String, iterations: Int): JsAny

@JsFun(
    """
    (promise, onOk, onErr) => {
        Promise.resolve(promise).then(
            value => onOk(value === undefined || value === null ? null : String(value)),
            () => onErr()
        );
    }
    """
)
private external fun jsAwaitPromise(
    promise: JsAny,
    onOk: (String?) -> Unit,
    onErr: () -> Unit,
)