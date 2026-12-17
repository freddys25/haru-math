package com.haru.math.ui.avatar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Receiver de debug para forzar estados de avatar en tiempo de desarrollo.
 * Escucha la acción: com.harumath.DEBUG_AVATAR_STATE
 * Extra esperado: "state" con valores "idle", "speaking" o "celebration"
 */
class DebugAvatarReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val state = intent.getStringExtra("state")
        Log.d("DebugAvatar", "Debug state received: $state")

        when (state) {
            "idle" -> {
                // Restablecer a estado neutro
                val resetIntent = Intent("com.haru.math.RESET_AVATAR_STATE")
                resetIntent.putExtra("mouthOpen", 0f)
                resetIntent.putExtra("blink", 0f)
                resetIntent.putExtra("armRaise", 0f)
                resetIntent.putExtra("headRoll", 0f)
                resetIntent.putExtra("emotion", "IDLE")
                context.sendBroadcast(resetIntent)
            }

            "speaking" -> {
                // Forzar estado de habla
                val speakingIntent = Intent("com.haru.math.SET_AVATAR_STATE")
                speakingIntent.putExtra("mouthOpen", 0.85f)
                speakingIntent.putExtra("blink", 1.0f)
                speakingIntent.putExtra("armRaise", 0f)
                speakingIntent.putExtra("headRoll", 4f)
                speakingIntent.putExtra("emotion", "EXPLICANDO")
                context.sendBroadcast(speakingIntent)
            }

            "celebration" -> {
                // Forzar estado de celebración
                val celebrationIntent = Intent("com.haru.math.SET_AVATAR_STATE")
                celebrationIntent.putExtra("armRaise", 0.90f)
                celebrationIntent.putExtra("headRoll", 8f)
                celebrationIntent.putExtra("mouthOpen", 0.60f)
                celebrationIntent.putExtra("blink", 0f)
                celebrationIntent.putExtra("emotion", "CELEBRACION_NIVEL")
                context.sendBroadcast(celebrationIntent)
            }

            else -> Log.w("DebugAvatar", "Unknown debug state: $state")
        }
    }
}