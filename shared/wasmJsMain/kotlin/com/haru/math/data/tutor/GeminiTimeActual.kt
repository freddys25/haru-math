package com.haru.math.data.tutor

/**
 * Actual para WasmJs: tiempo desde que el proceso inicio.
 * Usa el objeto global Date nativo de JavaScript.
 */
actual fun platformTimeMs(): Long = js("Date.now()")