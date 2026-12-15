package com.haru.math.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haru.math.data.settings.ParentalSettingsStore
import com.haru.math.data.tutor.GeminiTutorClient
import com.haru.math.data.voice.ElevenLabsVoiceCatalog
import com.haru.math.data.voice.VoiceManager
import com.haru.math.domain.tutor.AvatarController
import com.haru.math.domain.tutor.VoiceOutput
import com.haru.math.presentation.OnboardingPort
import com.haru.math.presentation.OnboardingPresenter
import com.haru.math.presentation.OnboardingUiState
import com.haru.math.presentation.VoiceMode as PresentationVoiceMode
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Wrapper Android ViewModel que delega al OnboardingPresenter multiplataforma.
 */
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

    private val port = object : OnboardingPort {
        override suspend fun getGeminiKey(): String = settings.geminiApiKey()
        override suspend fun getElevenLabsKey(): String = settings.elevenLabsApiKey()
        override suspend fun getElevenLabsVoiceId(): String = settings.elevenLabsVoiceId()
        override suspend fun getVoiceMode(): PresentationVoiceMode {
            return when (settings.voiceMode()) {
                com.haru.math.data.voice.VoiceMode.SYSTEM -> PresentationVoiceMode.SYSTEM
                com.haru.math.data.voice.VoiceMode.ELEVEN_LABS -> PresentationVoiceMode.ELEVEN_LABS
                com.haru.math.data.voice.VoiceMode.BFF_TTS -> PresentationVoiceMode.BFF_TTS
            }
        }
        override suspend fun saveGeminiKey(key: String) { settings.saveGeminiApiKey(key) }
        override suspend fun saveElevenLabs(key: String, voiceId: String) { settings.saveElevenLabs(key, voiceId) }
        override suspend fun saveVoiceMode(mode: PresentationVoiceMode) {
            val domainMode = when (mode) {
                PresentationVoiceMode.SYSTEM -> com.haru.math.data.voice.VoiceMode.SYSTEM
                PresentationVoiceMode.ELEVEN_LABS -> com.haru.math.data.voice.VoiceMode.ELEVEN_LABS
                PresentationVoiceMode.BFF_TTS -> com.haru.math.data.voice.VoiceMode.BFF_TTS
            }
            settings.saveVoiceMode(domainMode)
        }
        override suspend fun saveOnboardingInfantil(nombre: String, edad: Int?) { settings.saveOnboardingInfantil(nombre, edad) }
        override suspend fun clearOnboardingInfantil() { settings.clearOnboardingInfantil() }
        override suspend fun getOnboardingInfantil(): Pair<String, Int?> = Pair(settings.onboardingInfantilNombre(), settings.onboardingInfantilEdad())
        override fun isOnboardingInfantilComplete(): Boolean = settings.isOnboardingInfantilCompleto()
        override suspend fun setPin(pin: String) { settings.setPin(pin) }
        override fun isPinConfigured(): Boolean = settings.snapshot().pinConfigured
        override fun isOnboardingComplete(): Boolean = settings.snapshot().onboardingComplete
        override suspend fun testGeminiConnection(apiKey: String): String {
            return gemini?.askDebug(
                com.haru.math.domain.tutor.TutorContext(
                    unidad = 1,
                    titulo_unidad = "",
                    nivel = "",
                    titulo_nivel = "",
                    operacion = "",
                    enunciado = "",
                    resultado_correcto_interno = "",
                    respuesta_del_nino = "",
                    diagnostico_error = "",
                    pista_local = "",
                    pregunta_o_duda_del_nino = "Hola Haru",
                    respuesta_aceptada = true,
                    andamiaje = "",
                )
            )?.reply?.text ?: "Hola, bienvenido a Haru Math"
        }
        override suspend fun fetchElevenLabsVoices(apiKey: String): List<String> {
            return voiceCatalog?.fetch(apiKey)?.map { it.name } ?: emptyList()
        }
        override fun isDeveloperUnlockEnabled(): Boolean = settings.isDeveloperUnlockEnabled.value
        override fun setDeveloperUnlockEnabled(enabled: Boolean) { settings.setDeveloperUnlockEnabled(enabled) }
        override fun isDebug(): Boolean = com.haru.math.BuildConfig.DEBUG
        override fun getVoiceOutput(): VoiceOutput? = voice
        override fun getAvatarController(): AvatarController? = avatar
    }

    private val presenter = OnboardingPresenter(
        port = port,
        scope = viewModelScope,
        voiceError = voiceError,
    )

    init {
        viewModelScope.launch {
            presenter.uiState.collect { newState ->
                state = newState
            }
        }
    }

    fun onNombreYEdadGuardados(nombre: String, edad: Int?) = presenter.onNombreYEdadGuardados(nombre, edad)

    fun onEdadSeleccionada(edad: Int) = presenter.onEdadSeleccionada(edad)

    fun reiniciarOnboardingInfantil() = presenter.reiniciarOnboardingInfantil()

    fun onGeminiKey(key: String) = presenter.onGeminiKey(key)

    fun onElevenLabsKey(key: String) = presenter.onElevenLabsKey(key)

    fun onVoiceId(id: String) = presenter.onVoiceId(id)

    fun saveGeminiSettings() = presenter.saveGeminiSettings()

    fun completeOnboarding(nombre: String = state.nombre, edad: Int? = state.edad) =
        presenter.completeOnboarding(nombre, edad)

    fun testConnection() = presenter.testConnection()

    fun testVoice() = presenter.testVoice()

    fun onVoiceMode(mode: PresentationVoiceMode) {
        presenter.onVoiceMode(mode)
    }

    fun saveVoiceSettings() = presenter.saveVoiceSettings()

    fun loadVoices() = presenter.loadVoices()

    fun onPin(value: String) = presenter.onPin(value)

    fun savePin() = presenter.savePin()

    suspend fun createPin(pin: String): Boolean = presenter.createPin(pin)

    suspend fun verifyPinAsync(pin: String): Boolean = settings.verifyPinAsync(pin)

    fun setDeveloperUnlockEnabled(enabled: Boolean) = presenter.setDeveloperUnlockEnabled(enabled)
}