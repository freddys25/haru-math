package com.haru.math.presentation

import android.util.Log

/**
 * Logger utilitario con constantes compartidas - Android.
 */
actual object DebugLog {
    actual val TAG: String = "HaruDebug"

    actual fun i(message: String) {
        Log.i(TAG, message)
    }

    actual fun d(message: String) {
        Log.d(TAG, message)
    }

    actual fun w(message: String) {
        Log.w(TAG, message)
    }

    actual fun e(message: String, throwable: Throwable?, isDebug: Boolean) {
        if (isDebug) Log.e(TAG, message, throwable)
    }
}