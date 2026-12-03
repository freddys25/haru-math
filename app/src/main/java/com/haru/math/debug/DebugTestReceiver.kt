package com.haru.math.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.haru.math.BuildConfig

/** Receiver QA de compilación debug; en release no registra ni procesa nada. */
class DebugTestReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (!BuildConfig.DEBUG) return
        val action = intent?.action ?: return
        when (action) {
            ACTION_OPEN_LEVEL -> {
                val level = intent.getIntExtra(EXTRA_LEVEL, -1)
                if (level in 1..50) {
                    Log.i(TAG, "QA_COMMAND open level=$level")
                    DebugTestBridge.emit(DebugCommand.OpenLevel(level))
                } else {
                    Log.e(TAG, "QA_COMMAND open INVALID level=$level")
                }
            }

            ACTION_SOLVE_CURRENT -> {
                Log.i(TAG, "QA_COMMAND solve")
                DebugTestBridge.emit(DebugCommand.SolveCurrent)
            }

            ACTION_TEST_AVATAR_VOICE -> {
                val speech = intent.getStringExtra(EXTRA_SPEECH).orEmpty().trim()
                if (speech.isBlank()) {
                    Log.e(TAG, "QA_COMMAND voice INVALID empty mock_speech")
                } else {
                    Log.i(TAG, "QA_COMMAND voice speech=$speech")
                    DebugTestBridge.emit(DebugCommand.TestAvatarVoice(speech))
                }
            }

            else -> Log.w(TAG, "QA_COMMAND unknown action=$action")
        }
    }

    companion object {
        const val ACTION_OPEN_LEVEL = "com.harumath.DEBUG_OPEN_LEVEL"
        const val ACTION_SOLVE_CURRENT = "com.harumath.DEBUG_SOLVE_CURRENT"
        const val ACTION_TEST_AVATAR_VOICE = "com.harumath.DEBUG_TEST_AVATAR_VOICE"
        const val EXTRA_LEVEL = "level"
        const val EXTRA_SPEECH = "mock_speech"
        const val TAG = "HaruDebug"
    }
}
