package com.haru.math.data

import io.ktor.client.HttpClient

actual fun createPlatformHttpClient(): HttpClient = createBffHttpClient()
