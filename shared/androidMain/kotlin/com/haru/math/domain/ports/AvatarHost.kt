package com.haru.math.domain.ports

/**
 * Implementacion Android del host de avatar.
 *
 * Stub de fase F2: conserva el contrato comun sin acoplar UI ni WebView.
 */
actual object AvatarHost {
    actual fun load(modelRef: String) {}
    actual fun setEmotion(emotion: String) {}
    actual fun dispose() {}
}
