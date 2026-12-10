package com.haru.math.domain.ports

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Apertura de enlaces externos en Android usando ACTION_VIEW.
 * El contexto se puede proporcionar explicitamente o desde LocalContext.current.
 */
actual fun openExternalLink(url: String, context: Any?) {
    val ctx = when (context) {
        is Context -> context
        else -> return // Contexto no disponible, no hacer nada
    }
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    ctx.startActivity(intent)
}