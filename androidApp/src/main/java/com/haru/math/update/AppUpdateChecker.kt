package com.haru.math.update

import com.haru.math.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json

/** Consulta el manifiesto del ultimo release y degrada a Unavailable sin lanzar. */
class AppUpdateChecker {

    private val json = Json { ignoreUnknownKeys = true }

    private val client = HttpClient(Android) {
        expectSuccess = true
        engine {
            connectTimeout = TIMEOUT_MS.toInt()
            socketTimeout = TIMEOUT_MS.toInt()
        }
    }

    suspend fun checkForUpdate(currentVersionCode: Int = BuildConfig.VERSION_CODE): UpdateResult =
        withContext(Dispatchers.IO) {
            try {
                val response = withTimeoutOrNull(TIMEOUT_MS) {
                    client.get(MANIFEST_URL)
                } ?: return@withContext UpdateResult.Unavailable

                val bodyText = withTimeoutOrNull(TIMEOUT_MS) {
                    response.bodyAsText()
                } ?: return@withContext UpdateResult.Unavailable

                val manifest = json.decodeFromString<AppUpdateManifest>(bodyText)

                if (manifest.versionCode > currentVersionCode) {
                    UpdateResult.UpdateAvailable(manifest)
                } else {
                    UpdateResult.NoUpdate
                }
            } catch (_: Exception) {
                UpdateResult.Unavailable
            }
        }

    fun close() {
        client.close()
    }

    private companion object {
        const val MANIFEST_URL =
            "https://github.com/freddys25/haru-math/releases/latest/download/version.json"
        const val TIMEOUT_MS = 10_000L
    }
}

sealed interface UpdateResult {
    data class UpdateAvailable(val manifest: AppUpdateManifest) : UpdateResult
    data object NoUpdate : UpdateResult
    data object Unavailable : UpdateResult
}