package com.haru.math.presentation

import com.haru.math.domain.tutor.AvatarController
import com.haru.math.domain.tutor.VoiceOutput

/**
 * Puerto multiplataforma para la configuracion de onboarding y ajustes parentales.
 * Parte de la capa de presentacion compartida; la implementacion concreta
 * depende de la plataforma y se inyecta en el Presentador.
 */
interface OnboardingPort {
    suspend fun getGeminiKey(): String
    suspend fun getElevenLabsKey(): String
    suspend fun getElevenLabsVoiceId(): String
    suspend fun getVoiceMode(): VoiceMode
    suspend fun saveGeminiKey(key: String)
    suspend fun saveElevenLabs(key: String, voiceId: String)
    suspend fun saveVoiceMode(mode: VoiceMode)
    suspend fun saveOnboardingInfantil(nombre: String, edad: Int?)
    suspend fun clearOnboardingInfantil()
    suspend fun getOnboardingInfantil(): Pair<String, Int?>
    fun isOnboardingInfantilComplete(): Boolean
    suspend fun setPin(pin: String)
    suspend fun testGeminiConnection(apiKey: String): String
    suspend fun fetchElevenLabsVoices(apiKey: String): List<String>
    fun isDeveloperUnlockEnabled(): Boolean
    fun setDeveloperUnlockEnabled(enabled: Boolean)
    fun isDebug(): Boolean
    fun getVoiceOutput(): VoiceOutput?
    fun getAvatarController(): AvatarController?
    fun isPinConfigured(): Boolean
    fun isOnboardingComplete(): Boolean
}

/**
 * Excepcion lancada cuando el tutor no esta disponible.
 */
class TutorUnavailableException(message: String) : Exception(message)