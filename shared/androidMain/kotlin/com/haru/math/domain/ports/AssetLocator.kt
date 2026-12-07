package com.haru.math.domain.ports

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Implementacion Android de AssetLocator.
 *
 * Descarga remota en Dispatchers.IO mediante Ktor Client con timeouts explicitos.
 */
actual object AssetLocator {

    private val client by lazy {
        HttpClient(Android) {
            install(HttpTimeout) {
                connectTimeoutMillis = 10_000
                requestTimeoutMillis = 20_000
                socketTimeoutMillis = 20_000
            }
        }
    }

    actual fun loadLocal(path: String): ByteArray {
        // Pendiente F2: resolver con Context.assets.open(path).
        return ByteArray(0)
    }

    actual suspend fun loadRemote(url: String): IOResult<ByteArray> = withContext(Dispatchers.IO) {
        try {
            val response = client.get(url)
            if (!response.status.isSuccess()) {
                return@withContext IOResult.Error("HTTP ${response.status.value} al descargar: $url")
            }
            IOResult.Success(response.body<ByteArray>())
        } catch (error: Exception) {
            IOResult.Error(error.message ?: "Error desconocido al descargar: $url")
        }
    }
}
