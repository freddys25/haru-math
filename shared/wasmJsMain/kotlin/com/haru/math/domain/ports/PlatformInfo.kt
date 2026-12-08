package com.haru.math.domain.ports

/**
 * Implementacion wasmJs de informacion de plataforma.
 *
 * Stub de fase F2: no consulta navigator para mantener common portable.
 */
actual object PlatformInfo {
    actual fun platformName(): String = "wasm"
    actual fun versionLabel(): String = "unknown"
}
