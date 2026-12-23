package com.haru.math.domain.session

import kotlin.test.Test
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
}
