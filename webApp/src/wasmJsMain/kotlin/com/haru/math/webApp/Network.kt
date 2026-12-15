package com.haru.math.webApp

const val DEFAULT_BFF_BASE_URL = "https://haru-math.onrender.com"

class AssetLocator(private val baseUrl: String = DEFAULT_BFF_BASE_URL) {
    fun url(path: String): String =
        baseUrl.trimEnd('/') + "/" + path.trimStart('/')
}