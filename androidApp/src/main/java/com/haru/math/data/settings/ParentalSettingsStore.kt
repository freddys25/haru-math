package com.haru.math.data.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.haru.math.BuildConfig
import com.haru.math.data.security.CryptoBox
import com.haru.math.data.voice.ElevenLabsDefaults
import com.haru.math.data.voice.VoiceMode
import com.haru.math.domain.security.PinHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class ParentalSettingsSnapshot(
    val geminiApiKey: String,
    val elevenLabsApiKey: String,
    val elevenLabsVoiceId: String,
    val voiceMode: VoiceMode,
    val useElevenLabsTts: Boolean,
    val useBffTts: Boolean,
    val pinConfigured: Boolean,
    val onboardingComplete: Boolean,
    val onboardingInfantilNombre: String,
    val onboardingInfantilEdad: Int?,
    val onboardingInfantilCompleto: Boolean,
)


/** Configuracion cifrada; las claves se leen en cada peticion de red. */
class ParentalSettingsStore(context: Context) {

    private val appContext = context.applicationContext
    private val legacyPrefs = appContext.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
    private val legacyCrypto = CryptoBox(appContext)
    private val prefs: SharedPreferences = openSecurePreferences()

    /**
     * Desbloqueo QA de proceso, nunca persistido: al reiniciar la app vuelve a false
     * y el progreso real guardado por ProgressRepository permanece intacto.
     */
    private val _isDeveloperUnlockEnabled = MutableStateFlow(false)
    val isDeveloperUnlockEnabled: StateFlow<Boolean> = _isDeveloperUnlockEnabled.asStateFlow()

    init {
        migrateLegacyIfNeeded()
        seedFromBuildConfigIfEmpty()
    }

    private fun openSecurePreferences(): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        fun create() = EncryptedSharedPreferences.create(
            appContext, SECURE_PREFS, masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
        return runCatching { create() }.getOrElse {
            appContext.deleteSharedPreferences(SECURE_PREFS)
            create()
        }
    }

    private fun migrateLegacyIfNeeded() {
        if (prefs.getString(KEY_GEMINI, null) != null) return
        val editor = prefs.edit()
        readLegacy(KEY_GEMINI)?.let { editor.putString(KEY_GEMINI, it) }
        readLegacy(KEY_ELEVEN)?.let { editor.putString(KEY_ELEVEN, it) }
        readLegacy(KEY_VOICE)?.let { editor.putString(KEY_VOICE, normalizedVoiceId(it)) }
        readLegacy(KEY_VOICE_MODE)?.let { editor.putString(KEY_VOICE_MODE, it) }
        readLegacy(KEY_PIN_SALT)?.let { editor.putString(KEY_PIN_SALT, it) }
        readLegacy(KEY_PIN_HASH)?.let { editor.putString(KEY_PIN_HASH, it) }
        if (legacyPrefs.contains(KEY_ONBOARDING_DONE)) {
            editor.putBoolean(KEY_ONBOARDING_DONE, legacyPrefs.getBoolean(KEY_ONBOARDING_DONE, false))
        }
        editor.apply()
    }

    private fun readLegacy(key: String): String? {
        val raw = legacyPrefs.getString(key, null) ?: return null
        return if (key == KEY_GEMINI || key == KEY_ELEVEN || key == KEY_VOICE) {
            runCatching { legacyCrypto.decrypt(raw) }.getOrDefault("")
        } else raw
    }

    private fun seedFromBuildConfigIfEmpty() {
        if (prefs.getString(KEY_GEMINI, null) == null && BuildConfig.DEBUG_GEMINI_API_KEY.isNotBlank()) {
            saveGeminiApiKey(BuildConfig.DEBUG_GEMINI_API_KEY)
        }
        if (prefs.getString(KEY_ELEVEN, null) == null && BuildConfig.DEBUG_ELEVENLABS_API_KEY.isNotBlank()) {
            saveElevenLabsApiKey(BuildConfig.DEBUG_ELEVENLABS_API_KEY)
        }
        val defaultVoice = defaultVoiceId()
        if (prefs.getString(KEY_VOICE, null) == null && defaultVoice.isNotBlank()) {
            saveElevenLabsVoiceId(defaultVoice)
        }
        if (prefs.getString(KEY_VOICE_MODE, null) == null &&
            prefs.getString(KEY_ELEVEN, null).orEmpty().isNotBlank() && defaultVoice.isNotBlank()) {
            saveVoiceMode(VoiceMode.ELEVEN_LABS)
        }
        if (!prefs.contains(KEY_USE_ELEVEN_TTS)) {
            prefs.edit().putBoolean(KEY_USE_ELEVEN_TTS, voiceMode() == VoiceMode.ELEVEN_LABS).apply()
        }
        if (!prefs.contains(KEY_USE_BFF_TTS)) {
            prefs.edit().putBoolean(KEY_USE_BFF_TTS, voiceMode() == VoiceMode.BFF_TTS).apply()
        }
        // Migrar onboarding infantil si existe
        if (legacyPrefs.contains(KEY_ONBOARDING_NOMBRE)) {
            val nombre = legacyPrefs.getString(KEY_ONBOARDING_NOMBRE, "") ?: ""
            val edadStr = legacyPrefs.getString(KEY_ONBOARDING_EDAD, "") ?: ""
            val edad = edadStr.toIntOrNull()
            saveOnboardingInfantil(nombre, edad)
        }
    }

    fun snapshot(): ParentalSettingsSnapshot = ParentalSettingsSnapshot(
        geminiApiKey = geminiApiKey(),
        elevenLabsApiKey = elevenLabsApiKey(),
        elevenLabsVoiceId = elevenLabsVoiceId(),
        voiceMode = voiceMode(),
        useElevenLabsTts = useElevenLabsTts(),
        useBffTts = useBffTts(),
        pinConfigured = prefs.getString(KEY_PIN_HASH, null) != null,
        onboardingComplete = prefs.getBoolean(KEY_ONBOARDING_DONE, false),
        onboardingInfantilNombre = onboardingInfantilNombre(),
        onboardingInfantilEdad = onboardingInfantilEdad(),
        onboardingInfantilCompleto = onboardingInfantilCompleto(),
    )

    /** Devuelve el modo de voz actual (SYSTEM, ELEVEN_LABS o BFF_TTS). */
    fun voiceMode(): VoiceMode = VoiceMode.fromStored(prefs.getString(KEY_VOICE_MODE, null))

    /** Devuelve la clave API de Gemini guardada, o vacia si no hay. */
    fun geminiApiKey(): String = prefs.getString(KEY_GEMINI, "").orEmpty()

    /** Devuelve la clave API de ElevenLabs guardada, o vacia si no hay. */
    fun elevenLabsApiKey(): String = prefs.getString(KEY_ELEVEN, "").orEmpty()

    /** Devuelve el ID de voz de ElevenLabs guardado, o vacio si no hay. */
    fun elevenLabsVoiceId(): String = prefs.getString(KEY_VOICE, "").orEmpty()

    /** Indica si se debe usar TTS de ElevenLabs. */
    fun useElevenLabsTts(): Boolean = voiceMode() == VoiceMode.ELEVEN_LABS

    /** Indica si se debe usar TTS del BFF. */
    fun useBffTts(): Boolean = voiceMode() == VoiceMode.BFF_TTS

    /** Devuelve el nombre guardado en onboarding infantil, o vacio si no hay. */
    fun onboardingInfantilNombre(): String = prefs.getString(KEY_ONBOARDING_NOMBRE, "").orEmpty()

    /** Devuelve la edad guardada en onboarding infantil, o null si no hay. */
    fun onboardingInfantilEdad(): Int? = prefs.getString(KEY_ONBOARDING_EDAD, "")?.toIntOrNull()

    /** Devuelve si el onboarding infantil esta completo. */
    fun onboardingInfantilCompleto(): Boolean = prefs.getBoolean(KEY_ONBOARDING_COMPLETO, false)

    /** Guarda nombre y edad del onboarding infantil. */
    fun saveOnboardingInfantil(nombre: String, edad: Int?) {
        val editor = prefs.edit()
        editor.putString(KEY_ONBOARDING_NOMBRE, nombre.trim())
        editor.putString(KEY_ONBOARDING_EDAD, edad?.toString() ?: "")
        editor.putBoolean(KEY_ONBOARDING_COMPLETO, edad != null)
        editor.apply()
    }

    /** Borra los datos del onboarding infantil. */
    fun clearOnboardingInfantil() {
        val editor = prefs.edit()
        editor.remove(KEY_ONBOARDING_NOMBRE)
        editor.remove(KEY_ONBOARDING_EDAD)
        editor.putBoolean(KEY_ONBOARDING_COMPLETO, false)
        editor.apply()
    }

    /** Comprueba si el onboarding infantil esta completo (para shortcuts). */
    fun isOnboardingInfantilCompleto(): Boolean = prefs.getBoolean(KEY_ONBOARDING_COMPLETO, false)

    /** Guarda la clave API de Gemini. */
    fun saveGeminiApiKey(value: String) =
        prefs.edit().putString(KEY_GEMINI, value.trim()).apply()

    fun saveElevenLabsApiKey(value: String) =
        prefs.edit().putString(KEY_ELEVEN, value.trim()).apply()

    fun saveElevenLabsVoiceId(value: String) =
        prefs.edit().putString(KEY_VOICE, normalizedVoiceId(value)).apply()

    fun saveElevenLabs(apiKey: String, voiceId: String) {
        saveElevenLabsApiKey(apiKey)
        saveElevenLabsVoiceId(voiceId)
    }

    fun saveVoiceMode(mode: VoiceMode) = prefs.edit()
        .putString(KEY_VOICE_MODE, mode.name)
        .putBoolean(KEY_USE_ELEVEN_TTS, mode == VoiceMode.ELEVEN_LABS)
        .putBoolean(KEY_USE_BFF_TTS, mode == VoiceMode.BFF_TTS)
        .apply()

    /**
     * Establece el PIN usando hash PBKDF2 v2 (formato pbkdf2:).
     * Si existe un PIN v1 anterior y la verificacion con el anterior pasa,
     * lo migrara automaticamente a v2 (rehash-on-verify).
     */
    suspend fun setPin(pin: String) {
        if (!verifyPin(pin)) return
        val salt = PinHasher.newSalt()
        val hashed = withContext(Dispatchers.Default) { PinHasher.hashV2(pin, salt) }
        prefs.edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hashed)
            .apply()
    }

    /**
     * Verificacion asincrona del PIN con rehash-on-verify.
     * - Si el hash almacenado tiene prefijo pbkdf2:, usa PBKDF2 (v2).
     * - En otro caso, usa SHA-256 (v1) y migrara a v2 si la verificacion pasa.
     *
     * El parametro [stored] permite probar con un hash alternativo; si es null,
     * se usa el hash almacenado en preferencias.
     */
    suspend fun verifyPinAsync(input: String, stored: String? = null): Boolean {
        val salt = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val storedHash = stored ?: prefs.getString(KEY_PIN_HASH, null) ?: return false

        val verified = withContext(Dispatchers.Default) {
            when {
                PinHasher.isPbkdf2(storedHash) -> PinHasher.verifyAsync(input, salt, storedHash)
                else -> PinHasher.verify(input, salt, storedHash) // Legacy v1 SHA-256
            }
        }

        // Rehash-on-verify: migrar hash v1 a v2
        if (verified && !PinHasher.isPbkdf2(storedHash)) {
            val newHash = withContext(Dispatchers.Default) { PinHasher.hashV2(input, salt) }
            prefs.edit().putString(KEY_PIN_HASH, newHash).apply()
        }

        return verified
    }

    /**
     * Verificacion sincronica del PIN para compatibilidad hacia atras (v1 SHA-256).
     * Rechaza hashes v2 ya que no pueden verificarse sincronicamente.
     */
    fun verifyPin(pin: String): Boolean {
        val salt = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val storedHash = prefs.getString(KEY_PIN_HASH, null) ?: return false

        // Si el hash empieza con pbkdf2:, no podemos verificar sincronicamente
        if (PinHasher.isPbkdf2(storedHash)) {
            return false
        }

        return PinHasher.verify(pin, salt, storedHash)
    }

    fun clearPin() = prefs.edit().remove(KEY_PIN_SALT).remove(KEY_PIN_HASH).apply()

    fun markOnboardingComplete() =
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply()

    fun setDeveloperUnlockEnabled(enabled: Boolean) {
        _isDeveloperUnlockEnabled.value = enabled
    }

    private fun defaultVoiceId(): String = BuildConfig.DEFAULT_ELEVENLABS_VOICE_ID.trim()

    private fun normalizedVoiceId(value: String): String {
        val trimmed = value.trim()
        val invalid = trimmed.isBlank() ||
            trimmed == ElevenLabsDefaults.LEGACY_MODEL_ID_AS_VOICE_ID || trimmed.length > 40
        return if (invalid) defaultVoiceId() else trimmed
    }

    private companion object {
        const val LEGACY_PREFS = "haru_parental_settings"
        const val SECURE_PREFS = "haru_secure_settings"
        const val KEY_GEMINI = "gemini_api_key"
        const val KEY_ELEVEN = "elevenlabs_api_key"
        const val KEY_VOICE = "elevenlabs_voice_id"
        const val KEY_VOICE_MODE = "voice_mode"
        const val KEY_USE_ELEVEN_TTS = "use_elevenlabs_tts"
        const val KEY_USE_BFF_TTS = "use_bff_tts"
        const val KEY_PIN_SALT = "pin_salt"
        const val KEY_PIN_HASH = "pin_hash"
        const val KEY_ONBOARDING_DONE = "onboarding_complete"
        const val KEY_ONBOARDING_NOMBRE = "onboarding_nombre"
        const val KEY_ONBOARDING_EDAD = "onboarding_edad"
        const val KEY_ONBOARDING_COMPLETO = "onboarding_infantil_completo"
    }
}
