package com.haru.math.domain.ports

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.js.Js
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.http.isSuccess

/**
 * Representacion de Uint8Array de JavaScript para Kotlin/Wasm.
 */
external class Uint8Array : JsAny {
    val length: Int
    fun get(index: Int): Byte
}

/**
 * Convierte un Uint8Array de JavaScript a un ByteArray de Kotlin.
 */
fun Uint8Array.convertToByteArray(): ByteArray {
    val length = this.length
    val byteArray = ByteArray(length)
    for (i in 0 until length) {
        byteArray[i] = this.get(i)
    }
    return byteArray
}

/**
 * Implementacion wasmJs de AssetLocator.
 *
 * Usa un HttpClient(Js) compartido con timeouts explicitos. El cliente se crea
 * de forma perezosa y no se cierra para permitir llamadas posteriores.
 * Las respuestas binarias se convierten de Uint8Array a ByteArray mediante
 * convertToByteArray extension.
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
                val jsBytes = response.body<Uint8Array>()
                IOResult.Success(jsBytes.convertToByteArray())
            }
        } catch (error: Throwable) {
            IOResult.Error(error.message ?: "Error desconocido al descargar: $url")
        }
    }
}