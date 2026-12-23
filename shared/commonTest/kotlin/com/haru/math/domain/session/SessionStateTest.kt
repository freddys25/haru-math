package com.haru.math.domain.session

import com.haru.math.presentation.VoiceMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionStateTest {

    @Test
    fun shouldSyncProgress_is_false_without_token() {
        assertFalse(SessionState.shouldSyncProgress(null))
        assertFalse(SessionState.shouldSyncProgress(""))
        assertFalse(SessionState.shouldSyncProgress("   "))
    }

    @Test
    fun shouldSyncProgress_is_true_with_token() {
        assertTrue(SessionState.shouldSyncProgress("session-token"))
    }

    @Test
    fun logout_clears_session_state() {
        val cleared = SessionState.clearedAfterLogout("session-token")
        assertNull(cleared)
    }

    @Test
    fun web_voice_mode_defaults_to_eleven_labs_when_missing() {
        assertEquals(VoiceMode.ELEVEN_LABS, SessionState.resolveWebVoiceMode(null))
        assertEquals(VoiceMode.ELEVEN_LABS, SessionState.resolveWebVoiceMode(""))
    }

    @Test
    fun web_voice_mode_preserves_stored_system_selection() {
        assertEquals(VoiceMode.SYSTEM, SessionState.resolveWebVoiceMode(VoiceMode.SYSTEM.name))
    }
}
