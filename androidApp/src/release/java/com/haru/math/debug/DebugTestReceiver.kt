package com.haru.math.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Stub no-op de release. MainActivity conserva su codigo y compile, pero la
 * variante release no registra este receiver ni declara acciones en el manifiesto.
 */
class DebugTestReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) = Unit

    companion object {
        const val ACTION_OPEN_LEVEL = "com.harumath.DEBUG_OPEN_LEVEL"
        const val ACTION_SOLVE_CURRENT = "com.harumath.DEBUG_SOLVE_CURRENT"
        const val ACTION_TEST_AVATAR_VOICE = "com.harumath.DEBUG_TEST_AVATAR_VOICE"
    }
}
