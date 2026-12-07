package com.haru.math.domain.ports

expect object AssetLocator {
    fun loadLocal(path: String): ByteArray
    suspend fun loadRemote(url: String): IOResult<ByteArray>
}

fun IOResult<ByteArray>.getOrNull(): ByteArray? = when (this) {
    is IOResult.Success -> data
    is IOResult.Error -> null
}
