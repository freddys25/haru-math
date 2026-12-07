package com.haru.math.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haru.math.data.settings.ParentalSettingsStore
import com.haru.math.data.tutor.GeminiTutorClient
import com.haru.math.data.tutor.TutorUnavailableException
import com.haru.math.data.voice.ElevenLabsVoiceCatalog
import com.haru.math.data.voice.ElevenLabsVoiceOption
import com.haru.math.data.voice.VoiceManager
import com.haru.math.data.voice.VoiceMode
import com.haru.math.domain.tutor.AvatarController
import com.haru.math.domain.tutor.HaruEmotion
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class ConnectionStatus { IDLE, VALIDATING, CONNECTED, ERROR }

data class OnboardingUiState(
    val geminiKey: String = "",
    val elevenLabsKey: String = "",
    val elevenLabsVoiceId: String = "",
    val voiceMode: VoiceMode = VoiceMode.SYSTEM,
    val nombre: String = "",
    val edad: Int? = null,
    val onboardingInfantilCompleto: Boolean = false,
    val status: ConnectionStatus = ConnectionStatus.IDLE,
    val message: String = "",
    val qaUnlocked: Boolean = false,
    val pin: String = "",
    val voiceOptions: List<ElevenLabsVoiceOption> = emptyList(),
    val voicesLoading: Boolean = false,
    val voiceTesting: Boolean = false,
)

class OnboardingViewModel(
    private val settings: ParentalSettingsStore,
    private val gemini: GeminiTutorClient? = null,
    private val voiceCatalog: ElevenLabsVoiceCatalog? = null,
    private val voice: VoiceManager? = null,
    private val avatar: AvatarController? = null,
    private val voiceError: StateFlow<String?>? = null,
) : ViewModel() {

    var state by mutableStateOf(OnboardingUiState())
        private set

    private var voiceHadError = false

    init {
        val snapshot = settings.snapshot()
        state = state.copy(
            geminiKey = snapshot.geminiApiKey,
            elevenLabsKey = snapshot.elevenLabsApiKey,
            elevenLabsVoiceId = snapshot.elevenLabsVoiceId,
            voiceMode = snapshot.voiceMode,
            nombre = snapshot.onboardingInfantilNombre,
            edad = snapshot.onboardingInfantilEdad,
            onboardingInfantilCompleto = snapshot.onboardingInfantilCompleto,
            qaUnlocked = settings.isDeveloperUnlockEnabled.value,
        )
        viewModelScope.launch {
            settings.isDeveloperUnlockEnabled.collect { enabled ->
                state = state.copy(qaUnlocked = enabled)
            }
        }
        if (voiceError != null) {
            viewModelScope.launch {
                voiceError.collect { error ->
                    if (!error.isNullOrBlank()) {
                        voiceHadError = true
                        state = state.copy(voiceTesting = false, message = error)
                    }
                }
            }
        }
    }

    /** Guarda nombre y edad del menor desde el onboarding. */
    fun onNombreYEdadGuardados(nombre: String, edad: Int?) {
        settings.saveOnboardingInfantil(nombre, edad)
        state = state.copy(
            nombre = nombre.trim(),
            edad = edad,
            onboardingInfantilCompleto = edad != null,
        )
    }

    /** Actualiza la edad elegida en el selector manteniendo el nombre actual. */
    fun onEdadSeleccionada(edad: Int) {
        val nombreActual = state.nombre
        settings.saveOnboardingInfantil(nombreActual, edad)
        state = state.copy(edad = edad, onboardingInfantilCompleto = true)
    }

    /** Reinicia los datos infantiles guardados. */
    fun reiniciarOnboardingInfantil() {
        settings.clearOnboardingInfantil()
        state = state.copy(nombre = "", edad = null, onboardingInfantilCompleto = false)
    }

    fun onGeminiKey(key: String) {
        state = state.copy(geminiKey = key, status = ConnectionStatus.IDLE, message = "")
    }

    fun onElevenLabsKey(key: String) {
        state = state.copy(elevenLabsKey = key, message = "")
    }

    fun onVoiceId(id: String) {
        state = state.copy(elevenLabsVoiceId = id, message = "")
    }

    fun saveGeminiSettings() {
        if (state.geminiKey.isNotBlank()) settings.saveGeminiApiKey(state.geminiKey)
    }

    fun completeOnboarding(nombre: String = state.nombre, edad: Int? = state.edad) {
        if (nombre.isNotBlank() || edad != null) {
            settings.saveOnboardingInfantil(nombre, edad)
        }
        if (state.geminiKey.isNotBlank()) {
            settings.saveGeminiApiKey(state.geminiKey)
        }
        settings.saveElevenLabs(state.elevenLabsKey, state.elevenLabsVoiceId)
        settings.saveVoiceMode(state.voiceMode)
        if (state.pin.length == 4) {
            settings.setPin(state.pin)
        }
        settings.markOnboardingComplete()
        state = state.copy(
            nombre = nombre.trim(),
            edad = edad,
            onboardingInfantilCompleto = edad != null,
        )
    }

    fun testConnection() {
        val key = state.geminiKey.trim()
        if (key.isBlank()) {
            state = state.copy(
                status = ConnectionStatus.ERROR,
                message = "Pega tu API Key de Gemini para continuar.",
            )
            return
        }
        val client = gemini
        if (client == null) {
            state = state.copy(
                status = ConnectionStatus.ERROR,
                message = "El cliente de Gemini no esta disponible.",
            )
            return
        }
        state = state.copy(status = ConnectionStatus.VALIDATING, message = "Haru te esta saludando...")
        viewModelScope.launch {
            runCatching { client.testConnection(apiKeyOverride = key) }
                .onSuccess { greeting ->
                    settings.saveGeminiApiKey(key)
                    settings.saveElevenLabs(state.elevenLabsKey, state.elevenLabsVoiceId)
                    settings.saveVoiceMode(state.voiceMode)
                    settings.markOnboardingComplete()
                    voice?.speakReply(
                        raw = greeting,
                        onAmplitude = { amplitude -> avatar?.setMouthAmplitude(amplitude) },
                    )
                    state = state.copy(
                        status = ConnectionStatus.CONNECTED,
                        message = "Listo. Haru dice: $greeting",
                    )
                }
                .onFailure { error ->
                    state = state.copy(
                        status = ConnectionStatus.ERROR,
                        message = when (error) {
                            is TutorUnavailableException -> error.message.orEmpty()
                            else -> "No se pudo conectar. Revisa la clave e intentalo otra vez."
                        },
                    )
                }
        }
    }

    fun testVoice() {
        val manager = voice
        if (manager == null) {
            state = state.copy(message = "La prueba de voz no esta disponible en este dispositivo.")
            return
        }
        saveVoiceSettings()
        voiceHadError = false
        state = state.copy(voiceTesting = true, message = "Escuchando la voz de Haru...")
        avatar?.setEmotion(HaruEmotion.EUFORIA)
        manager.playTest(
            onAmplitude = { amplitude -> avatar?.setMouthAmplitude(amplitude) },
            onDone = {
                avatar?.setMouthAmplitude(0f)
                if (!voiceHadError) {
                    state = state.copy(voiceTesting = false, message = "Prueba de voz terminada.")
                }
            },
        )
    }

    fun onVoiceMode(mode: VoiceMode) {
        state = state.copy(voiceMode = mode, message = "")
        settings.saveVoiceMode(mode)
    }

    fun saveVoiceSettings() {
        settings.saveElevenLabs(state.elevenLabsKey, state.elevenLabsVoiceId)
        settings.saveVoiceMode(state.voiceMode)
        state = state.copy(message = "Preferencias de voz guardadas.")
    }

    fun loadVoices() {
        val catalog = voiceCatalog
        if (catalog == null) {
            state = state.copy(message = "El selector de voces no esta disponible.")
            return
        }
        val key = state.elevenLabsKey.ifBlank { settings.elevenLabsApiKey() }.trim()
        if (key.isBlank()) {
            state = state.copy(message = "Pega tu API Key de ElevenLabs para ver tus voces.")
            return
        }
        state = state.copy(voicesLoading = true, message = "Buscando tus voces en ElevenLabs...")
        viewModelScope.launch {
            runCatching { catalog.fetch(key) }
                .onSuccess { options ->
                    state = state.copy(
                        voiceOptions = options,
                        voicesLoading = false,
                        message = if (options.isEmpty()) {
                            "ElevenLabs no devolvio voces."
                        } else {
                            "Voces cargadas. Las femeninas aparecen primero."
                        },
                    )
                }
                .onFailure { error ->
                    state = state.copy(
                        voicesLoading = false,
                        message = error.message?.takeIf { it.isNotBlank() }
                            ?: "No se pudo obtener la lista de voces.",
                    )
                }
        }
    }

    fun onPin(value: String) {
        state = state.copy(pin = value.filter { it.isDigit() }.take(4))
    }

    fun savePin() {
        if (state.pin.length == 4) {
            settings.setPin(state.pin)
            state = state.copy(message = "PIN guardado. Podras cambiarlo desde los ajustes.")
        }
    }

    fun setDeveloperUnlockEnabled(enabled: Boolean) {
        settings.setDeveloperUnlockEnabled(enabled)
        state = state.copy(
            qaUnlocked = enabled,
            message = if (enabled) {
                "Modo Prueba activo: los 50 niveles estan abiertos temporalmente."
            } else {
                "Modo Prueba desactivado. El progreso real sigue igual."
            },
        )
    }
}
