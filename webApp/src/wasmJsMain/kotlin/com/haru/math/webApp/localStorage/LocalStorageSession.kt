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

    fun token(): String? = localStorage.getItem(KEY_TOKEN)

    fun saveToken(token: String) {
        localStorage.setItem(KEY_TOKEN, token)
    }

    fun clearToken() {
        localStorage.removeItem(KEY_TOKEN)
    }
}