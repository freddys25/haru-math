package com.haru.math.data

import io.ktor.client.HttpClient

/**
 * Crea el HttpClient de plataforma con motor explicito.
 * En wasmJs se usa Js para evitar fallos de descubrimiento implicito.
 */
expect fun createPlatformHttpClient(): HttpClient
