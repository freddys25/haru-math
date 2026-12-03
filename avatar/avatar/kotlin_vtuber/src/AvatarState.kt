package com.haru.avatar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Stable
import kotlin.math.max
import kotlin.math.min

/**
 * Estado controlable por IA / TTS / lógica de app.
 * Todos los valores se esperan ya normalizados, pero se clampéan por seguridad.
 */
@Stable
class HaruAvatarController {
    /** 0f = boca cerrada, 1f = boca abierta */
    var mouthOpen by mutableFloatStateOf(0f)
        private set

    /** 0f = ojos abiertos, 1f = ojos cerrados (parpadeo) */
    var blink by mutableFloatStateOf(0f)
        private set

    /** Grados aproximados: negativo izquierda, positivo derecha */
    var headYaw by mutableFloatStateOf(0f)
        private set

    /** Grados aproximados: negativo arriba, positivo abajo */
    var headPitch by mutableFloatStateOf(0f)
        private set

    /** Grados aproximados: inclinación lateral */
    var headRoll by mutableFloatStateOf(0f)
        private set

    /** 0f..1f respiración/idle */
    var breath by mutableFloatStateOf(0f)
        private set

    /** 0f = reposo, 1f = brazo levantado/gesto */
    var armRaise by mutableFloatStateOf(0f)
        private set

    /** Etiqueta libre para que la IA indique emoción/estado */
    var emotion by mutableStateOf("neutral")
        private set

    fun setMouthOpen(value: Float) { mouthOpen = value.coerceIn(0f, 1f) }
    fun setBlink(value: Float) { blink = value.coerceIn(0f, 1f) }
    fun setHead(yaw: Float = headYaw, pitch: Float = headPitch, roll: Float = headRoll) {
        headYaw = yaw.coerceIn(-30f, 30f)
        headPitch = pitch.coerceIn(-20f, 20f)
        headRoll = roll.coerceIn(-20f, 20f)
    }
    fun setBreath(value: Float) { breath = value.coerceIn(0f, 1f) }
    fun setArmRaise(value: Float) { armRaise = value.coerceIn(0f, 1f) }
    fun setEmotion(value: String) { emotion = value }

    /**
     * API simple para que una IA envíe un estado parcial.
     * Solo actualiza los campos no nulos.
     */
    fun apply(
        mouthOpen: Float? = null,
        blink: Float? = null,
        headYaw: Float? = null,
        headPitch: Float? = null,
        headRoll: Float? = null,
        breath: Float? = null,
        armRaise: Float? = null,
        emotion: String? = null,
    ) {
        mouthOpen?.let { setMouthOpen(it) }
        blink?.let { setBlink(it) }
        if (headYaw != null || headPitch != null || headRoll != null) {
            setHead(
                yaw = headYaw ?: this.headYaw,
                pitch = headPitch ?: this.headPitch,
                roll = headRoll ?: this.headRoll,
            )
        }
        breath?.let { setBreath(it) }
        armRaise?.let { setArmRaise(it) }
        emotion?.let { setEmotion(it) }
    }
}

data class AvatarSnapshot(
    val mouthOpen: Float = 0f,
    val blink: Float = 0f,
    val headYaw: Float = 0f,
    val headPitch: Float = 0f,
    val headRoll: Float = 0f,
    val breath: Float = 0f,
    val armRaise: Float = 0f,
    val emotion: String = "neutral",
)

fun HaruAvatarController.snapshot(): AvatarSnapshot = AvatarSnapshot(
    mouthOpen = mouthOpen,
    blink = blink,
    headYaw = headYaw,
    headPitch = headPitch,
    headRoll = headRoll,
    breath = breath,
    armRaise = armRaise,
    emotion = emotion,
)
