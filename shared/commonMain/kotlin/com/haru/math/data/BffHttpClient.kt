package com.haru.math.data

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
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
 * Lo usa la voz (bytes de audio); autenticacion y progreso usan [executeBffRequest].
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
 * Cliente compartido de proceso para la voz. Los adaptadores lo reutilizan y
 * jamas lo cierran por peticion, de modo que las conexiones se reciclan.
 */
val sharedBffHttpClient: HttpClient by lazy { createPlatformHttpClient() }

@Serializable
data class LoginRequest(
    val username: String,
    val pin: String,
)

@Serializable
data class LoginResponse(
    val userId: Long,
    val username: String,
    val token: String,
)

@Serializable
data class UserProgressDto(
    val xp: Int = 0,
    val streak: Int = 0,
    val completedLevels: List<String> = emptyList(),
)

sealed class BffAuthException(message: String) : Exception(message) {
    class InvalidCredentials : BffAuthException("HTTP 401: invalid credentials")
    class UserAlreadyExists : BffAuthException("USER_EXISTS")
    class Network(message: String) : BffAuthException(message)
    class Server(status: Int, body: String) : BffAuthException("HTTP_$status:$body")
}

/**
 * Cliente compartido del BFF para autenticacion y progreso.
 * No contiene secretos y no cierra el HttpClient por peticion.
 */
class BffHttpClient(
    private val baseUrl: String = DEFAULT_BFF_BASE_URL,
    private val httpClient: HttpClient = sharedBffHttpClient,
) {
    private val root: String = baseUrl.trimEnd('/')

    suspend fun register(username: String, pin: String): Result<LoginResponse> = runCatching {
        val request = BffRawRequest(
            url = "$root/auth/register",
            method = BffHttpMethod.POST,
            body = bffJson().encodeToString(
                LoginRequest.serializer(),
                LoginRequest(username = username.trim(), pin = pin.trim()),
            ),
            headers = jsonHeaders(),
        )
        val raw = perform(request)
        when (raw.status) {
            409 -> throw BffAuthException.UserAlreadyExists()
            401 -> throw BffAuthException.InvalidCredentials()
            else -> requireSuccess(raw)
        }
        bffJson().decodeFromString<LoginResponse>(raw.body)
    }

    suspend fun login(username: String, pin: String): Result<LoginResponse> = runCatching {
        val request = BffRawRequest(
            url = "$root/auth/login",
            method = BffHttpMethod.POST,
            body = bffJson().encodeToString(
                LoginRequest.serializer(),
                LoginRequest(username = username.trim(), pin = pin.trim()),
            ),
            headers = jsonHeaders(),
        )
        val raw = perform(request)
        when (raw.status) {
            401 -> throw BffAuthException.InvalidCredentials()
            409 -> throw BffAuthException.UserAlreadyExists()
            else -> requireSuccess(raw)
        }
        bffJson().decodeFromString<LoginResponse>(raw.body)
    }

    suspend fun logout(token: String): Result<Unit> = runCatching {
        val raw = perform(
            BffRawRequest(
                url = "$root/auth/logout",
                method = BffHttpMethod.POST,
                headers = sessionHeaders(token),
            )
        )
        requireSuccess(raw)
        Unit
    }

    suspend fun healthCheck(): Result<Unit> = runCatching {
        val raw = perform(
            BffRawRequest(
                url = "$root/health",
                method = BffHttpMethod.GET,
            )
        )
        requireSuccess(raw)
        Unit
    }

    suspend fun getProgress(token: String): Result<UserProgressDto> = runCatching {
        val raw = perform(
            BffRawRequest(
                url = "$root/progress",
                method = BffHttpMethod.GET,
                headers = sessionHeaders(token),
            )
        )
        requireSuccess(raw)
        bffJson().decodeFromString<UserProgressDto>(raw.body)
    }

    suspend fun saveProgress(token: String, progress: UserProgressDto): Result<Unit> = runCatching {
        val raw = perform(
            BffRawRequest(
                url = "$root/progress",
                method = BffHttpMethod.POST,
                body = bffJson().encodeToString(UserProgressDto.serializer(), progress),
                headers = sessionHeaders(token) + jsonHeaders(),
            )
        )
        requireSuccess(raw)
        Unit
    }

    private suspend fun perform(request: BffRawRequest): BffRawResponse = try {
        executeBffRequest(request, httpClient)
    } catch (t: Throwable) {
        val kind = t::class.simpleName ?: "Throwable"
        val detail = t.message?.take(80).orEmpty()
        throw BffAuthException.Network("$kind: $detail".trim())
    }

    private fun requireSuccess(raw: BffRawResponse) {
        if (raw.status !in 200..299) {
            throw BffAuthException.Server(raw.status, raw.body.take(120))
        }
    }

    private fun jsonHeaders(): Map<String, String> = mapOf(
        "Content-Type" to "application/json",
        "Accept" to "application/json",
    )

    private fun sessionHeaders(token: String): Map<String, String> = mapOf(
        SESSION_HEADER to token,
        "Accept" to "application/json",
    )

    private companion object {
        const val SESSION_HEADER: String = "X-Haru-Session"
    }
}
