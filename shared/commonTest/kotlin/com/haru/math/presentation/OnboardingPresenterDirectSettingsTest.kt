package com.haru.math.presentation

import com.haru.math.domain.tutor.AvatarController
import com.haru.math.domain.tutor.VoiceOutput
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Verifica que los ajustes y el desbloqueo QA sean accesibles sin PIN parental.
 */
class OnboardingPresenterDirectSettingsTest {

    @Test
    fun settings_are_available_without_any_pin_gate() = runTest {
        val port = FakeOnboardingPort()
        val presenter = OnboardingPresenter(port = port, scope = this)

        assertEquals(VoiceMode.SYSTEM, presenter.uiState.value.voiceMode)
        assertFalse(presenter.uiState.value.qaUnlocked)
        assertEquals(0, port.setDeveloperUnlockCalls)
    }

    @Test
    fun qa_unlock_works_directly_without_pin() = runTest {
        val port = FakeOnboardingPort()
        val presenter = OnboardingPresenter(port = port, scope = this)

        presenter.setDeveloperUnlockEnabled(true)

        assertTrue(presenter.uiState.value.qaUnlocked)
        assertEquals(1, port.setDeveloperUnlockCalls)
        assertTrue(port.unlockState)
        assertTrue(presenter.uiState.value.message.contains("Modo Prueba"))

        presenter.setDeveloperUnlockEnabled(false)

        assertFalse(presenter.uiState.value.qaUnlocked)
        assertEquals(2, port.setDeveloperUnlockCalls)
    }
}

/** Fake minimo del puerto sin capacidades de PIN parental. */
private class FakeOnboardingPort : OnboardingPort {

    var unlockState: Boolean = false
    var setDeveloperUnlockCalls: Int = 0

    override suspend fun getGeminiKey(): String = ""

    override suspend fun getElevenLabsKey(): String = ""

    override suspend fun getElevenLabsVoiceId(): String = ""

    override suspend fun getVoiceMode(): VoiceMode = VoiceMode.SYSTEM

    override suspend fun saveGeminiKey(key: String) = Unit

    override suspend fun saveElevenLabs(key: String, voiceId: String) = Unit

    override suspend fun saveVoiceMode(mode: VoiceMode) = Unit

    override suspend fun saveOnboardingInfantil(nombre: String, edad: Int?) = Unit

    override suspend fun clearOnboardingInfantil() = Unit

    override suspend fun getOnboardingInfantil(): Pair<String, Int?> = "" to null

    override fun isOnboardingInfantilComplete(): Boolean = false

    override suspend fun testGeminiConnection(apiKey: String): String = ""

    override suspend fun fetchElevenLabsVoices(apiKey: String): List<String> = emptyList()

    override fun isDeveloperUnlockEnabled(): Boolean = unlockState

    override fun setDeveloperUnlockEnabled(enabled: Boolean) {
        unlockState = enabled
        setDeveloperUnlockCalls += 1
    }

    override fun isDebug(): Boolean = false

    override fun getVoiceOutput(): VoiceOutput? = null

    override fun getAvatarController(): AvatarController? = null

    override fun isOnboardingComplete(): Boolean = false
}
