package com.haru.math.webApp

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.haru.math.data.BffHttpClient
import com.haru.math.ui.HaruRootScreen
import com.haru.math.ui.screens.LoginScreen
import kotlinx.coroutines.launch

/**
 * Punto de entrada grafico de Haru Math en el navegador.
 * Muestra login al inicio y conecta con el BFF antes de entrar al mapa.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport(viewportContainerId = "composeTarget") {
        WebApp()
    }
}

@Composable
private fun WebApp() {
    val scope = rememberCoroutineScope()
    val client = remember { BffHttpClient() }
    var sessionToken by remember { mutableStateOf<String?>(null) }
    var offlineMode by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    if (sessionToken == null && !offlineMode) {
        LoginScreen(
            onLogin = { username, pin ->
                if (isLoading) return@LoginScreen
                isLoading = true
                errorMessage = null
                scope.launch {
                    val loginResult = client.login(username, pin)
                    loginResult.onSuccess { login ->
                        sessionToken = login.token
                        client.getProgress(login.token)
                        isLoading = false
                    }.onFailure {
                        errorMessage = "No se pudo iniciar sesion. Revisa tu nombre y PIN."
                        isLoading = false
                    }
                }
            },
            onSkipOffline = {
                errorMessage = null
                offlineMode = true
            },
            isLoading = isLoading,
            errorMessage = errorMessage,
        )
    } else {
        HaruRootScreen()
    }
}
