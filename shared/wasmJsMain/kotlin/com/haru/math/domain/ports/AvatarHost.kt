package com.haru.math.domain.ports

/**
 * Implementacion wasmJs del host de avatar.
 *
 * Stub de fase F2: el wiring real con iframe/Cubism se resuelve en F4.
 */
actual object AvatarHost {
    actual fun load(modelRef: String) {}
    actual fun setEmotion(emotion: String) {}
    actual fun dispose() {}
}
