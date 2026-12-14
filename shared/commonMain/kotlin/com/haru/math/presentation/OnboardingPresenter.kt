package com.haru.math.presentation

import com.haru.math.domain.tutor.HaruEmotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Presentador compartido de la configuracion y onboarding parental.
 * Desacoplado de Android ViewModel mediante el puerto [OnboardingPort].
 */
class OnboardingPresenter(
    private val port: OnboardingPort,
    private val scope: CoroutineScope,
    private val voiceError: StateFlow<String?>? = null,
) {
    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private var voiceHadError = false

    init {
        scope.launch {
            val geminiKey = port.getGeminiKey()
            val elevenKey = port.getElevenLabsKey()
            val voiceId = port.getElevenLabsVoiceId()
            val voiceMode = port.getVoiceMode()
            val (nombre, edad) = port.getOnboardingInfantil()
            val complete = port.isOnboardingInfantilComplete()
            val qaUnlocked = port.isDeveloperUnlockEnabled()

            _uiState.update {
                it.copy(
                    geminiKey = geminiKey,
                    elevenLabsKey = elevenKey,
                    elevenLabsVoiceId = voiceId,
                    voiceMode = voiceMode,
                    nombre = nombre,
                    edad = edad,
                    onboardingInfantilCompleto = complete,
                    qaUnlocked = qaUnlocked,
                    pinConfigured = port.isPinConfigured(),
                    onboardingComplete = port.isOnboardingComplete(),
                )
            }
        }

        if (voiceError != null) {
            scope.launch {
                voiceError.collect { error ->
                    if (!error.isNullOrBlank()) {
                        voiceHadError = true
                        _uiState.update { it.copy(voiceTesting = false, message = error) }
                    }
                }
            }
        }
    }

    fun onNombreYEdadGuardados(nombre: String, edad: Int?) {
        scope.launch {
            port.saveOnboardingInfantil(nombre, edad)
            _uiState.update {
                it.copy(
                    nombre = nombre.trim(),
                    edad = edad,
                    onboardingInfantilCompleto = edad != null,
                )
            }
        }
    }

    fun onEdadSeleccionada(edad: Int) {
        val nombreActual = _uiState.value.nombre
        scope.launch {
            port.saveOnboardingInfantil(nombreActual, edad)
            _uiState.update { it.copy(edad = edad, onboardingInfantilCompleto = true) }
        }
    }

    fun reiniciarOnboardingInfantil() {
        scope.launch {
            port.clearOnboardingInfantil()
            _uiState.update { it.copy(nombre = "", edad = null, onboardingInfantilCompleto = false) }
        }
    }

    fun onGeminiKey(key: String) {
        _uiState.update { it.copy(geminiKey = key, status = ConnectionStatus.IDLE, message = "") }
    }

    fun onElevenLabsKey(key: String) {
        _uiState.update { it.copy(elevenLabsKey = key, message = "") }
    }

    fun onVoiceId(id: String) {
        _uiState.update { it.copy(elevenLabsVoiceId = id, message = "") }
    }

    fun saveGeminiSettings() {
        val key = _uiState.value.geminiKey
        if (key.isNotBlank()) {
            scope.launch { port.saveGeminiKey(key) }
        }
    }

    fun completeOnboarding(nombre: String = _uiState.value.nombre, edad: Int? = _uiState.value.edad) {
        val state = _uiState.value
        scope.launch {
            if (nombre.isNotBlank() || edad != null) {
                port.saveOnboardingInfantil(nombre, edad)
            }
            if (state.geminiKey.isNotBlank()) {
                port.saveGeminiKey(state.geminiKey)
            }
            port.saveElevenLabs(state.elevenLabsKey, state.elevenLabsVoiceId)
            port.saveVoiceMode(state.voiceMode)
            _uiState.update {
                it.copy(
                    nombre = nombre.trim(),
                    edad = edad,
                    onboardingInfantilCompleto = edad != null,
                )
            }
        }
    }

    fun testConnection() {
        val key = _uiState.value.geminiKey.trim()
        if (key.isBlank()) {
            _uiState.update {
                it.copy(
                    status = ConnectionStatus.ERROR,
                    message = "Pega tu API Key de Gemini para continuar.",
                )
            }
            return
        }
        _uiState.update { it.copy(status = ConnectionStatus.VALIDATING, message = "Haru te esta saludando...") }
        scope.launch {
            runCatching { port.testGeminiConnection(apiKey = key) }
                .onSuccess { greeting ->
                    val currentState = _uiState.value
                    port.saveGeminiKey(key)
                    port.saveElevenLabs(currentState.elevenLabsKey, currentState.elevenLabsVoiceId)
                    port.saveVoiceMode(currentState.voiceMode)
                    
                    port.getVoiceOutput()?.speakReply(
                        raw = greeting,
                        onAmplitude = { amplitude -> port.getAvatarController()?.setMouthAmplitude(amplitude) },
                    )
                    _uiState.update {
                        it.copy(
                            status = ConnectionStatus.CONNECTED,
                            message = "Listo. Haru dice: $greeting",
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            status = ConnectionStatus.ERROR,
                            message = error.message?.takeIf { m -> m.isNotBlank() }
                                ?: "No se pudo conectar. Revisa la clave e intentalo otra vez.",
                        )
                    }
                }
        }
    }

    fun testVoice() {
        val voiceOut = port.getVoiceOutput()
        if (voiceOut == null) {
            _uiState.update { it.copy(message = "La prueba de voz no esta disponible en este dispositivo.") }
            return
        }
        saveVoiceSettings()
        voiceHadError = false
        _uiState.update { it.copy(voiceTesting = true, message = "Escuchando la voz de Haru...") }
        port.getAvatarController()?.setEmotion(HaruEmotion.EUFORIA)
        voiceOut.playTest(
            onAmplitude = { amplitude -> port.getAvatarController()?.setMouthAmplitude(amplitude) },
            onDone = {
                port.getAvatarController()?.setMouthAmplitude(0f)
                if (!voiceHadError) {
                    _uiState.update { it.copy(voiceTesting = false, message = "Prueba de voz terminada.") }
                }
            },
        )
    }

    fun onVoiceMode(mode: VoiceMode) {
        _uiState.update { it.copy(voiceMode = mode, message = "") }
        scope.launch { port.saveVoiceMode(mode) }
    }

    fun saveVoiceSettings() {
        val state = _uiState.value
        scope.launch {
            port.saveElevenLabs(state.elevenLabsKey, state.elevenLabsVoiceId)
            port.saveVoiceMode(state.voiceMode)
        }
        _uiState.update { it.copy(message = "Preferencias de voz guardadas.") }
    }

    fun loadVoices() {
        val key = _uiState.value.elevenLabsKey.trim()
        if (key.isBlank()) {
            _uiState.update { it.copy(message = "Pega tu API Key de ElevenLabs para ver tus voces.") }
            return
        }
        _uiState.update { it.copy(voicesLoading = true, message = "Buscando tus voces en ElevenLabs...") }
        scope.launch {
            runCatching { port.fetchElevenLabsVoices(apiKey = key) }
                .onSuccess { options ->
                    _uiState.update {
                        it.copy(
                            voiceOptions = options,
                            voicesLoading = false,
                            message = if (options.isEmpty()) {
                                "ElevenLabs no devolvio voces."
                            } else {
                                "Voces cargadas. Las femeninas aparecen primero."
                            },
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            voicesLoading = false,
                            message = error.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "No se pudo obtener la lista de voces.",
                        )
                    }
                }
        }
    }

    fun onPin(value: String) {
        _uiState.update { it.copy(pin = value.filter { c -> c.isDigit() }.take(4)) }
    }

    /**
     * Crea el PIN solo si aun no existe uno. Nunca sobrescribe un PIN existente:
     * el cambio de PIN debe autenticarse con el anterior (fuera de este metodo).
     * Actualiza pinConfigured solo tras persistir.
     */
    suspend fun createPin(pin: String): Boolean {
        if (pin.length != 4 || pin.any { !it.isDigit() }) return false
        if (port.isPinConfigured()) return false
        port.setPin(pin)
        _uiState.update {
            it.copy(pin = "", pinConfigured = true, message = "PIN guardado.")
        }
        return true
    }

    fun savePin() {
        val pin = _uiState.value.pin
        if (pin.length != 4) return
        scope.launch {
            port.setPin(pin)
            _uiState.update {
                it.copy(pin = "", pinConfigured = true, message = "PIN guardado. Podras cambiarlo desde los ajustes.")
            }
        }
    }

    fun setDeveloperUnlockEnabled(enabled: Boolean) {
        port.setDeveloperUnlockEnabled(enabled)
        _uiState.update {
            it.copy(
                qaUnlocked = enabled,
                message = if (enabled) {
                    "Modo Prueba activo: los 50 niveles estan abiertos temporalmente."
                } else {
                    "Modo Prueba desactivado. El progreso real sigue igual."
                },
            )
        }
    }
}
