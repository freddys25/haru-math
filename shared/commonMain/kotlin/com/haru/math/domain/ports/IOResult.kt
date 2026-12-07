package com.haru.math.domain.ports

/**
 * Resultado de una operacion de E/S que puede fallar.
 * Se usa en puertos como AssetLocator para carga remota.
 */
sealed interface IOResult<out T> {
    data class Success<out T>(val data: T) : IOResult<T>
    data class Error<out T>(val message: String) : IOResult<T>
}
