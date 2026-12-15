package com.haru.math.presentation

/**
 * Estado observable del onboarding y ajustes parentales.
 * Parte de la capa de presentacion compartida.
 *
 * La enum [VoiceMode] se mantiene en el módulo Android para evitar
 * romper la serializacion del PIN y las preferencias.
 */
enum class VoiceMode {
    SYSTEM,
    ELEVEN_LABS,
    BFF_TTS;

    companion object {
        fun fromStored(value: String?): VoiceMode =
            runCatching { valueOf(value.orEmpty()) }.getOrDefault(SYSTEM)
    }
}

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
    val pinConfigured: Boolean = false,
    val onboardingComplete: Boolean = false,
    val voiceOptions: List<String> = emptyList(),
    val voicesLoading: Boolean = false,
    val voiceTesting: Boolean = false,
)