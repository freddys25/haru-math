package com.haru.math.domain.session

object SessionState {

    fun shouldSyncProgress(sessionToken: String?): Boolean {
        return !sessionToken.isNullOrBlank()
    }

    fun clearedAfterLogout(currentToken: String?): String? {
        return null
    }
}
