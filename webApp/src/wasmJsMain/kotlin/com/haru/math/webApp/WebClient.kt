package com.haru.math.webApp

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Cliente HTTP asincrono para wasmJs sobre la API fetch del navegador.
 * Usa Promise + suspendCancellableCoroutine en lugar de llamadas sincronas invalidas.
 */
suspend fun httpGet(url: String): String = awaitStringPromise(jsFetchText(url))

/**
 * Comprueba la disponibilidad del BFF contra /health.
 */
suspend fun healthCheck(baseUrl: String = DEFAULT_BFF_BASE_URL): Boolean {
    return try {
        awaitBooleanPromise(jsFetchOk("${baseUrl.trimEnd('/')}/health"))
    } catch (_: Exception) {
        false
    }
}

private suspend fun awaitStringPromise(promise: JsAny): String =
    suspendCancellableCoroutine { continuation ->
        jsAwaitString(
            promise = promise,
            onOk = { value -> if (continuation.isActive) continuation.resume(value) },
            onErr = { msg ->
                if (continuation.isActive) {
                    continuation.resumeWithException(IllegalStateException(msg))
                }
            },
        )
    }

private suspend fun awaitBooleanPromise(promise: JsAny): Boolean =
    suspendCancellableCoroutine { continuation ->
        jsAwaitBoolean(
            promise = promise,
            onOk = { value -> if (continuation.isActive) continuation.resume(value) },
            onErr = {
                if (continuation.isActive) continuation.resume(false)
            },
        )
    }

@JsFun(
    """
    (url) => fetch(url).then(async (response) => {
        if (!response.ok) {
            throw new Error('HTTP ' + response.status);
        }
        return await response.text();
    })
    """
)
private external fun jsFetchText(url: String): JsAny

@JsFun("(url) => fetch(url).then(response => Boolean(response.ok))")
private external fun jsFetchOk(url: String): JsAny

@JsFun(
    """
    (promise, onOk, onErr) => {
        Promise.resolve(promise).then(
            value => onOk(value === undefined || value === null ? '' : String(value)),
            err => onErr(err && err.message ? String(err.message) : 'Error de red')
        );
    }
    """
)
private external fun jsAwaitString(
    promise: JsAny,
    onOk: (String) -> Unit,
    onErr: (String) -> Unit,
)

@JsFun(
    """
    (promise, onOk, onErr) => {
        Promise.resolve(promise).then(
            value => onOk(Boolean(value)),
            () => onErr()
        );
    }
    """
)
private external fun jsAwaitBoolean(
    promise: JsAny,
    onOk: (Boolean) -> Unit,
    onErr: () -> Unit,
)
