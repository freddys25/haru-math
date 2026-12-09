package com.haru.math.webApp

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.haru.math.ui.HaruRootScreen

/**
 * Punto de entrada grafico de Haru Math en el navegador.
 * Monta la pantalla raiz compartida de Compose Multiplatform sobre el contenedor
 * declarado en index.html; no conoce claves ni llama a proveedores externos.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport(viewportContainerId = "composeTarget") {
        HaruRootScreen()
    }
}
