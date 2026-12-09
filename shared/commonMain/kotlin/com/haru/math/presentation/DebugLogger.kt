package com.haru.math.presentation

/**
 * Utilidad de logging multiplataforma para depuracion.
 * En Android se implementa con android.util.Log; en Web con console.log.
 * Permite habilitar/deshabilitar logs segun el entorno.
 */

/**
 * Logger utilitario con constantes compartidas.
 * Uso: DebugLog.i("mensaje"), DebugLog.d("mensaje"), etc.
 */
expect object DebugLog {
    val TAG: String
    fun i(message: String)
    fun d(message: String)
    fun w(message: String)
    fun e(message: String, throwable: Throwable? = null, isDebug: Boolean = true)
}

/**
 * Utilidad para crear mensajes de log con contexto de nivel e intento.
 */
fun debugLog(levelId: String, attempt: Int, message: String) {
    DebugLog.i("Level=$levelId attempt=$attempt $message")
}