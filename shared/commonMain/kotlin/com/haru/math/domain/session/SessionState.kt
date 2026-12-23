package com.haru.math.domain.session

import com.haru.math.presentation.VoiceMode

object SessionState {

    fun shouldSyncProgress(sessionToken: String?): Boolean {
        return !sessionToken.isNullOrBlank()
    }

    fun clearedAfterLogout(currentToken: String?): String? {
        return null
    }

    /** Web: si no hay preferencia guardada, usa Voz Neuronal (ElevenLabs/BFF). */
    fun resolveWebVoiceMode(stored: String?): VoiceMode {
        return if (stored.isNullOrBlank()) VoiceMode.ELEVEN_LABS else VoiceMode.fromStored(stored)
    }
}

