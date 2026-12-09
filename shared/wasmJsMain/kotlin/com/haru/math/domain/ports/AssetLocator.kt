package com.haru.math.domain.ports

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.js.Js
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.http.isSuccess

/**
 * Implementacion wasmJs de AssetLocator.
 *
 * Usa un HttpClient(Js) compartido con timeouts explicitos. El cliente se crea
 * de forma perezosa y no se cierra para permitir llamadas posteriores.
 */
actual object AssetLocator {

    private val client by lazy {
        HttpClient(Js) {
            install(HttpTimeout) {
                connectTimeoutMillis = 10_000
                requestTimeoutMillis = 20_000
                socketTimeoutMillis = 20_000
            }
        }
    }

    actual fun loadLocal(path: String): ByteArray {
        // Los assets empotrados se resuelven con fetch en F4.
        return ByteArray(0)
    }

    actual suspend fun loadRemote(url: String): IOResult<ByteArray> {
        return try {
            val response = client.get(url)
            if (!response.status.isSuccess()) {
                IOResult.Error("HTTP ${response.status.value} al descargar: $url")
            } else {
                IOResult.Success(response.body<ByteArray>())
            }
        } catch (error: Throwable) {
            IOResult.Error(error.message ?: "Error desconocido al descargar: $url")
        }
    }
}
