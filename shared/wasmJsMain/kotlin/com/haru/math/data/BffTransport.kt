package com.haru.math.data

import io.ktor.client.HttpClient
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Transporte WasmJs basado en `fetch`, el mismo mecanismo que demostro una
 * respuesta 200 en el navegador. No usa ContentNegotiation ni HttpTimeout y
 * devuelve el estado real incluso cuando el servidor responde 401/409/5xx.
 */
@Suppress("UNUSED_PARAMETER")
internal actual suspend fun executeBffRequest(
    request: BffRawRequest,
    client: HttpClient,
): BffRawResponse = suspendCancellableCoroutine { continuation ->
    val headersJson = bffJson().encodeToString(
        MapSerializer(String.serializer(), String.serializer()),
        request.headers,
    )
    jsFetchBff(
        url = request.url,
        method = request.method.name,
        body = request.body,
        headersJson = headersJson,
        onDone = { status, text ->
            if (continuation.isActive) {
                continuation.resume(BffRawResponse(status = status, body = text))
            }
        },
        onError = { message ->
            if (continuation.isActive) {
                continuation.resumeWithException(IllegalStateException(message))
            }
        },
    )
}

@JsFun(
    """
    (url, method, body, headersJson, onDone, onError) => {
        try {
            const headers = JSON.parse(headersJson || '{}');
            fetch(url, {
                method: method,
                headers: headers,
                body: body === null ? undefined : body,
                mode: 'cors',
                credentials: 'omit'
            }).then(async (response) => {
                let text = '';
                try { text = await response.text(); } catch (e) { text = ''; }
                onDone(response.status, text);
            }).catch((error) => {
                onError(error && error.message ? String(error.message) : 'Error de red');
            });
        } catch (error) {
            onError(error && error.message ? String(error.message) : 'Error de red');
        }
    }
    """
)
private external fun jsFetchBff(
    url: String,
    method: String,
    body: String?,
    headersJson: String,
    onDone: (Int, String) -> Unit,
    onError: (String) -> Unit,
)
