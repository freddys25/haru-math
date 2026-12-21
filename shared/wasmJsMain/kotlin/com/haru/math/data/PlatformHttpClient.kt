package com.haru.math.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.js.Js

actual fun createPlatformHttpClient(): HttpClient = createBffHttpClient(Js.create())
