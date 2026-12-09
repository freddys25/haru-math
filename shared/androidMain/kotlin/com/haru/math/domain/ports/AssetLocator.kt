package com.haru.math.domain.ports

import android.content.Context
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
 * loadLocal lee assets del APK tras init(context). loadRemote usa Ktor Client
 * con timeouts explicitos. No registra contenido sensible en logs.
 */
actual object AssetLocator {

    @Volatile
    private var appContext: Context? = null

    private val client by lazy {
        HttpClient(Android) {
            install(HttpTimeout) {
                connectTimeoutMillis = 10_000
                requestTimeoutMillis = 20_000
                socketTimeoutMillis = 20_000
            }
        }
    }

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    actual fun loadLocal(path: String): ByteArray {
        val context = appContext ?: return ByteArray(0)
        return runCatching {
            context.assets.open(path).use { input -> input.readBytes() }
        }.getOrElse { ByteArray(0) }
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
