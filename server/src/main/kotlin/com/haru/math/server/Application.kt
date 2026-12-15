package com.haru.math.server

import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*

fun main() {
    embeddedServer(Netty, port = System.getenv("PORT")?.toIntOrNull() ?: 8080, host = "0.0.0.0") {
        module()
    }.start(wait = true)
}

fun Application.module(userProgressStore: UserProgressStore = DatabaseFactory.createFromEnv()) {
    configurePlugins()
    configureRouting(userProgressStore = userProgressStore)
}