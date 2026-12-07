package com.haru.math.domain.ports

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Capa criptografica de SecureStore para wasmJs sobre Web Crypto.
 *
 * AES-GCM 256 con IV aleatorio de 12 bytes por escritura. El payload que viaja
 * a IndexedDB es base64(iv || ciphertext || tag), nunca texto plano.
 *
 * La clave es un CryptoKey no extraible generado por el navegador. Su
 * persistencia (structured clone dentro de IndexedDB) la maneja SecureStore;
 * esta capa solo conoce el CryptoKey como JsAny opaco.
 *
 * La interop con JS queda encapsulada aqui: commonMain solo ve el contrato
 * suspend de SecureStore.
 */
internal object SecureStoreCrypto {

    /** Genera una CryptoKey AES-GCM 256 no extraible. */
    suspend fun generateKey(): JsAny {
        return awaitAny(jsGenerateKey())
            ?: throw IllegalStateException("Web Crypto no devolvio una clave")
    }

    /** Cifra el texto y devuelve base64(iv || ciphertext || tag). */
    suspend fun encrypt(key: JsAny, plaintext: String): String {
        return awaitPromise(jsEncrypt(key, plaintext))
            ?: throw IllegalStateException("Web Crypto no devolvio el cifrado")
    }

    /** Descifra base64(iv || ciphertext || tag) y devuelve el texto original. */
    suspend fun decrypt(key: JsAny, payload: String): String {
        return awaitPromise(jsDecrypt(key, payload))
            ?: throw IllegalStateException("Web Crypto no devolvio el texto")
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
                        IllegalStateException("Operacion Web Crypto fallida"),
                    )
                }
            },
        )
    }

private suspend fun awaitAny(promise: JsAny): JsAny? =
    suspendCancellableCoroutine { continuation ->
        jsAwaitAny(
            promise = promise,
            onOk = { value -> if (continuation.isActive) continuation.resume(value) },
            onErr = {
                if (continuation.isActive) {
                    continuation.resumeWithException(
                        IllegalStateException("Operacion Web Crypto fallida"),
                    )
                }
            },
        )
    }

@JsFun(
    """
    () => crypto.subtle.generateKey(
        { name: 'AES-GCM', length: 256 },
        false,
        ['encrypt', 'decrypt']
    )
    """
)
private external fun jsGenerateKey(): JsAny

@JsFun(
    """
    (key, plaintext) => (async () => {
        const iv = crypto.getRandomValues(new Uint8Array(12));
        const data = new TextEncoder().encode(plaintext);
        const cipher = await crypto.subtle.encrypt(
            { name: 'AES-GCM', iv, tagLength: 128 },
            key,
            data
        );
        const bytes = new Uint8Array(iv.length + cipher.byteLength);
        bytes.set(iv, 0);
        bytes.set(new Uint8Array(cipher), iv.length);
        let binary = '';
        for (let index = 0; index < bytes.length; index += 1) {
            binary += String.fromCharCode(bytes[index]);
        }
        return btoa(binary);
    })()
    """
)
private external fun jsEncrypt(key: JsAny, plaintext: String): JsAny

@JsFun(
    """
    (key, payload) => (async () => {
        const raw = atob(payload);
        const bytes = new Uint8Array(raw.length);
        for (let index = 0; index < raw.length; index += 1) {
            bytes[index] = raw.charCodeAt(index);
        }
        if (bytes.length <= 12) {
            throw new Error('payload invalido');
        }
        const iv = bytes.slice(0, 12);
        const data = bytes.slice(12);
        const plain = await crypto.subtle.decrypt(
            { name: 'AES-GCM', iv, tagLength: 128 },
            key,
            data
        );
        return new TextDecoder().decode(plain);
    })()
    """
)
private external fun jsDecrypt(key: JsAny, payload: String): JsAny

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

@JsFun("(promise, onOk, onErr) => { Promise.resolve(promise).then(value => onOk(value), () => onErr()); }")
private external fun jsAwaitAny(
    promise: JsAny,
    onOk: (JsAny?) -> Unit,
    onErr: () -> Unit,
)
