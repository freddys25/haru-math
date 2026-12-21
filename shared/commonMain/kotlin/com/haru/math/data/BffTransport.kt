package com.haru.math.data

import io.ktor.client.HttpClient

/** Metodo HTTP permitido por el transporte del BFF. */
internal enum class BffHttpMethod {
    GET,
    POST,
}

/** Peticion cruda, serializada por cada plataforma sin depender de motores HTTP. */
internal data class BffRawRequest(
    val url: String,
    val method: BffHttpMethod,
    val body: String? = null,
    val headers: Map<String, String> = emptyMap(),
)

/** Respuesta cruda: siempre se conserva el estado y el texto, incluso en errores. */
internal data class BffRawResponse(
    val status: Int,
    val body: String,
)

/**
 * Transporte HTTP del BFF.
 *
 * Android usa el HttpClient inyectado (Ktor). WasmJs usa `fetch` nativo para
 * evitar la friccion del motor Js con ContentNegotiation/HttpTimeout y para
 * exponer el error real en lugar de enmascararlo como "red/CSP".
 */
internal expect suspend fun executeBffRequest(
    request: BffRawRequest,
    client: HttpClient,
): BffRawResponse
