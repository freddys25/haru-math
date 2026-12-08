package com.haru.math.domain.ports

/**
 * Implementacion Android de informacion de plataforma.
 *
 * Stub de fase F2: evita dependencias de BuildConfig en shared/common.
 */
actual object PlatformInfo {
    actual fun platformName(): String = "android"
    actual fun versionLabel(): String = "unknown"
}
