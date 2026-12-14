package com.haru.math.update

import kotlinx.serialization.Serializable

/**
 * Contrato del archivo version.json publicado en el release de GitHub.
 * Los campos opcionales tienen valores por defecto para tolerar JSON incompleto.
 */
@Serializable
data class AppUpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val releaseNotes: String = "",
    val forceUpdate: Boolean = false,
)