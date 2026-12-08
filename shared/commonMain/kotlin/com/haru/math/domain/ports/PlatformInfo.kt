package com.haru.math.domain.ports

/**
 * Informacion de plataforma portable para diagnostico y telemetria local.
 */
expect object PlatformInfo {
    fun platformName(): String
    fun versionLabel(): String
}
