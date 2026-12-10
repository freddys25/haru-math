package com.haru.math.domain.ports

import kotlinx.browser.window

/**
 * Apertura de enlaces externos en wasmJs usando window.open.
 * El parametro context se ignora en web.
 */
actual fun openExternalLink(url: String, context: Any?) {
    window.open(url, "_blank")
}