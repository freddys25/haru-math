package com.haru.math.presentation

/**
 * Logger utilitario con constantes compartidas - Web/Wasm.
 */
actual object DebugLog {
    actual val TAG: String = "HaruDebug"

    actual fun i(message: String) {
        println("I: $message")
    }

    actual fun d(message: String) {
        // En Wasm/Browser el dev mode se puede chequear via flag de compilacion o variable global
        // Por ahora lo dejamos simplificado para evitar js()
        println("D: $message")
    }

    actual fun w(message: String) {
        println("W: $message")
    }

    actual fun e(message: String, throwable: Throwable?, isDebug: Boolean) {
        if (isDebug) {
            val stack = throwable?.stackTraceToString() ?: ""
            println("E: $message $stack")
        }
    }
}