package com.haru.math.domain.ports

/**
 * Implementacion wasmJs de AssetLocator.
 *
 * Ktor Client 2.3.12 no publica artefactos para wasmJs (el soporte llego en la
 * linea 3.x, que exige Kotlin 2.x). La carga remota queda pendiente de ADR-0002;
 * devolver Error explicito evita simular exito.
 */
actual object AssetLocator {

    actual fun loadLocal(path: String): ByteArray {
        // Los assets empotrados se resuelven con fetch en F4.
        return ByteArray(0)
    }

    actual suspend fun loadRemote(url: String): IOResult<ByteArray> {
        return IOResult.Error("Carga remota no disponible aun en wasmJs: $url")
    }
}
