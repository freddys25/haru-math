package com.haru.math.domain.ports

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Implementacion Android de SecureStore respaldada por EncryptedSharedPreferences.
 *
 * Requiere llamar a init(context) antes de usarla. Si no se inicializo, read()
 * devuelve null y write/delete no persisten datos ni lanzan excepciones.
 * No registra secretos en logs.
 */
actual object SecureStore {

    private const val STORE_FILE_NAME = "haru_secure_store"
    private val initMutex = Mutex()

    @Volatile
    private var preferences: SharedPreferences? = null

    suspend fun init(context: Context) {
        withContext(Dispatchers.IO) {
            if (preferences != null) return@withContext
            initMutex.withLock {
                if (preferences != null) return@withLock
                preferences = runCatching {
                    val appContext = context.applicationContext
                    val masterKey = MasterKey.Builder(appContext)
                        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                        .build()
                    EncryptedSharedPreferences.create(
                        appContext,
                        STORE_FILE_NAME,
                        masterKey,
                        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                    )
                }.getOrNull()
            }
        }
    }

    actual suspend fun read(key: String): String? = withContext(Dispatchers.IO) {
        val prefs = preferences ?: return@withContext null
        runCatching { prefs.getString(key, null) }.getOrNull()
    }

    actual suspend fun write(key: String, value: String) {
        withContext(Dispatchers.IO) {
            val prefs = preferences ?: return@withContext
            runCatching {
                prefs.edit().putString(key, value).apply()
            }
        }
    }

    actual suspend fun delete(key: String) {
        withContext(Dispatchers.IO) {
            val prefs = preferences ?: return@withContext
            runCatching {
                prefs.edit().remove(key).apply()
            }
        }
    }
}
