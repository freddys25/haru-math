package com.haru.math.webApp.localStorage

import kotlinx.browser.localStorage

/**
 * Persistencia de sesion en localStorage del navegador.
 *
 * El token de sesion se guarda en localStorage bajo la clave "haru_session_token".
 * Al recargar la pagina, el usuario mantiene su sesion sin necesidad de iniciar
 * sesion nuevamente. El BFF valida el token y expira sesiones inactivas.
 */
object LocalStorageSession {
    private const val KEY_TOKEN = "haru_session_token"
    private const val KEY_VOICE_MODE = "haru_voice_mode"
    private const val KEY_USERNAME = "haru_username"

    fun token(): String? = localStorage.getItem(KEY_TOKEN)

    fun saveToken(token: String) {
        localStorage.setItem(KEY_TOKEN, token)
    }

    fun clearToken() {
        localStorage.removeItem(KEY_TOKEN)
    }

    fun voiceMode(): String? = localStorage.getItem(KEY_VOICE_MODE)

    fun saveVoiceMode(mode: String) {
        localStorage.setItem(KEY_VOICE_MODE, mode)
    }

    fun username(): String? = localStorage.getItem(KEY_USERNAME)

    fun saveUsername(username: String) {
        localStorage.setItem(KEY_USERNAME, username)
    }

    fun clearUsername() {
        localStorage.removeItem(KEY_USERNAME)
    }
}