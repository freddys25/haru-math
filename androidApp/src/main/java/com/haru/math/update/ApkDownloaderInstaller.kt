package com.haru.math.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale

/**
 * Descarga el APK fuera del hilo principal, exige SHA-256 y solo entonces delega
 * la instalacion al instalador del sistema en el hilo principal.
 */
class ApkDownloaderInstaller(context: Context) {

    private val appContext = context.applicationContext
    private val _progress = MutableStateFlow(0)
    val progress: Flow<Int> = _progress.asStateFlow()

    private val client = HttpClient(Android) {
        expectSuccess = true
        engine {
            connectTimeout = TIMEOUT_MS.toInt()
            socketTimeout = TIMEOUT_MS.toInt()
        }
    }

    suspend fun downloadAndInstall(manifest: AppUpdateManifest): InstallResult =
        withContext(Dispatchers.IO) {
            _progress.value = 0

            if (manifest.sha256.isBlank()) {
                return@withContext InstallResult.HashMismatch
            }
            if (!manifest.apkUrl.startsWith("https://", ignoreCase = true)) {
                return@withContext InstallResult.Failed("La direccion de descarga no es segura.")
            }

            val directory = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: return@withContext InstallResult.Failed("No se pudo preparar la descarga.")
            val apkFile = File(directory, "haru-math-update-${manifest.versionCode}.apk")
            if (apkFile.exists() && !apkFile.delete()) {
                return@withContext InstallResult.Failed("No se pudo limpiar una descarga anterior.")
            }

            val digest = MessageDigest.getInstance("SHA-256")
            val downloaded = try {
                withTimeoutOrNull(TIMEOUT_MS) {
                    client.prepareGet(manifest.apkUrl).execute { response ->
                        val total = response.headers["Content-Length"]?.toLongOrNull() ?: 0L
                        val channel = response.bodyAsChannel()
                        val buffer = ByteArray(BUFFER_SIZE)
                        FileOutputStream(apkFile).use { output ->
                            var written = 0L
                            while (true) {
                                val read = channel.readAvailable(buffer)
                                if (read < 0) break
                                if (read == 0) continue
                                output.write(buffer, 0, read)
                                digest.update(buffer, 0, read)
                                written += read
                                if (total > 0L) {
                                    _progress.value = ((written * 100L) / total).coerceIn(0L, 100L).toInt()
                                }
                            }
                        }
                    }
                    true
                } ?: false
            } catch (e: Exception) {
                false
            }

            if (!downloaded) {
                apkFile.delete()
                _progress.value = 0
                return@withContext InstallResult.Failed("La descarga no se pudo completar.")
            }

            _progress.value = 100
            val actualHash = digest.digest().toHexString()
            if (!hashesMatch(manifest.sha256, actualHash)) {
                apkFile.delete()
                _progress.value = 0
                return@withContext InstallResult.HashMismatch
            }

            if (!canRequestInstall()) {
                val opened = withContext(Dispatchers.Main) { openUnknownSourcesSettings() }
                return@withContext if (opened) {
                    InstallResult.NeedsPermission
                } else {
                    InstallResult.Failed("No se pudo abrir los ajustes de instalacion.")
                }
            }

            withContext(Dispatchers.Main) { launchInstall(apkFile) }
        }

    fun close() {
        client.close()
    }

    private fun canRequestInstall(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || appContext.packageManager.canRequestPackageInstalls()

    private fun openUnknownSourcesSettings(): Boolean {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${appContext.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            appContext.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }

    private fun launchInstall(apkFile: File): InstallResult {
        val uri = FileProvider.getUriForFile(appContext, FILE_PROVIDER_AUTHORITY, apkFile)
        val type = "application/vnd.android.package-archive"
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
        val viewIntent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, type).addFlags(flags)
        val installIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).setDataAndType(uri, type).addFlags(flags)
        return try {
            appContext.startActivity(viewIntent)
            InstallResult.Installed
        } catch (e: ActivityNotFoundException) {
            try {
                appContext.startActivity(installIntent)
                InstallResult.Installed
            } catch (fallbackError: ActivityNotFoundException) {
                InstallResult.Failed("No se pudo iniciar la instalacion.")
            }
        }
    }

    private fun hashesMatch(expected: String, actual: String): Boolean {
        val left = expected.trim().lowercase(Locale.ROOT)
        val right = actual.trim().lowercase(Locale.ROOT)
        if (left.length != HASH_HEX_LENGTH || right.length != HASH_HEX_LENGTH) return false
        return MessageDigest.isEqual(
            left.toByteArray(Charsets.US_ASCII),
            right.toByteArray(Charsets.US_ASCII),
        )
    }

    private fun ByteArray.toHexString(): String = joinToString("") { byte ->
        val value = byte.toInt() and 0xff
        if (value < 16) "0${value.toString(16)}" else value.toString(16)
    }

    private companion object {
        const val FILE_PROVIDER_AUTHORITY = "com.haru.math.fileprovider"
        const val BUFFER_SIZE = 64 * 1024
        const val HASH_HEX_LENGTH = 64
        const val TIMEOUT_MS = 60_000L
    }
}

sealed interface InstallResult {
    data object Installed : InstallResult
    data object NeedsPermission : InstallResult
    data object HashMismatch : InstallResult
    data class Failed(val message: String) : InstallResult
}