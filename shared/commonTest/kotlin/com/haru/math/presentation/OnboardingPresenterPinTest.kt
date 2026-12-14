package com.haru.math.presentation

import com.haru.math.domain.tutor.AvatarController
import com.haru.math.domain.tutor.VoiceOutput
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Verifica que el PIN del onboarding no pueda sobrescribirse sin autenticacion
 * y que pinConfigured se actualice solo despues de persistir.
 */
class OnboardingPresenterPinTest {

    @Test
    fun create_pin_persists_and_updates_state() = runTest {
        val port = FakeOnboardingPort()
        val presenter = OnboardingPresenter(port = port, scope = this)

        val created = presenter.createPin("1234")

        assertTrue(created)
        assertTrue(port.isPinConfigured())
        assertEquals("1234", port.pin)
        assertEquals(1, port.setPinCalls)
        assertTrue(presenter.uiState.value.pinConfigured)
        assertEquals("", presenter.uiState.value.pin)
    }

    @Test
    fun create_pin_never_overwrites_an_existing_pin() = runTest {
        val port = FakeOnboardingPort().apply {
            pin = "1234"
            isPinSet = true
        }
        val presenter = OnboardingPresenter(port = port, scope = this)

        val created = presenter.createPin("9999")

        assertFalse(created)
        assertEquals("1234", port.pin)
        assertEquals(0, port.setPinCalls)
        assertTrue(port.isPinConfigured())
    }

    @Test
    fun create_pin_rejects_invalid_pin() = runTest {
        val port = FakeOnboardingPort()
        val presenter = OnboardingPresenter(port = port, scope = this)

        val created = presenter.createPin("12")

        assertFalse(created)
        assertEquals("", port.pin)
        assertEquals(0, port.setPinCalls)
        assertFalse(presenter.uiState.value.pinConfigured)
    }
}

/**
 * Fake minimo del puerto de onboarding. Solo modela el PIN; el resto de
 * capacidades devuelve valores neutros.
 */
private class FakeOnboardingPort : OnboardingPort {

    var pin: String = ""
    var isPinSet: Boolean = false
    var setPinCalls: Int = 0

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

    override suspend fun setPin(pin: String) {
        this.pin = pin
        isPinSet = true
        setPinCalls += 1
    }

    override suspend fun testGeminiConnection(apiKey: String): String = ""

    override suspend fun fetchElevenLabsVoices(apiKey: String): List<String> = emptyList()

    override fun isDeveloperUnlockEnabled(): Boolean = false

    override fun setDeveloperUnlockEnabled(enabled: Boolean) = Unit

    override fun isDebug(): Boolean = false

    override fun getVoiceOutput(): VoiceOutput? = null

    override fun getAvatarController(): AvatarController? = null

    override fun isPinConfigured(): Boolean = isPinSet

    override fun isOnboardingComplete(): Boolean = false
}
