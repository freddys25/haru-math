package com.haru.math.data

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * URL del BFF en produccion. Nunca contiene claves: el cliente web y el
 * movil hablan solo con el gateway, que custodia las credenciales del proveedor.
 * El host es https://haru-math.onrender.com por defecto.
 */
const val DEFAULT_BFF_BASE_URL: String = "https://haru-math.onrender.com"

/** JSON compartido del BFF: tolera campos nuevos sin romper a los clientes antiguos. */
fun bffJson(): Json = Json { ignoreUnknownKeys = true }

/**
 * Construye un HttpClient preparado para el BFF: ContentNegotiation JSON,
 * HttpTimeout explicito y errores HTTP como valores (no como excepciones).
 * Si [engine] es null se usa el motor por defecto de la plataforma. El cliente
 * resultante es reutilizable y no debe cerrarse por peticion.
 */
fun createBffHttpClient(engine: HttpClientEngine? = null): HttpClient {
    val config: HttpClientConfig<*>.() -> Unit = {
        expectSuccess = false
        install(ContentNegotiation) { json(bffJson()) }
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            requestTimeoutMillis = 20_000
            socketTimeoutMillis = 20_000
        }
    }
    return if (engine != null) HttpClient(engine, config) else HttpClient(config)
}

/**
 * Cliente compartido de proceso. Los adaptadores del BFF lo reutilizan y jamas
 * lo cierran por peticion, de modo que las conexiones se reciclan.
 */
val sharedBffHttpClient: HttpClient by lazy { createBffHttpClient() }
