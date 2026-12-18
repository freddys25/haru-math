package com.haru.math.ui.avatar

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

// AvatarEmotion y EnergeticGesture están definidos en :shared/commonMain
// Este archivo mantiene la implementación del controlador 2.5D que consume esas enums.

/** Fase de interacción que decide si el avatar puede actuar por su cuenta. */
enum class AvatarVoicePhase { IDLE, SPEAKING, LISTENING }

/** Resorte amortiguado 1D (Hooke). */
class Spring1D(
    private val stiffness: Float = 140f,
    private val damping: Float = 10f,
) {
    var current: Float = 0f
        private set
    private var velocity: Float = 0f

    fun snap(value: Float) {
        current = value
        velocity = 0f
    }

    fun update(target: Float, dt: Float): Float {
        val clampedDt = dt.coerceIn(0.001f, 0.05f)
        val force = (target - current) * stiffness
        val dampingForce = velocity * damping
        velocity += (force - dampingForce) * clampedDt
        current += velocity * clampedDt
        return current
    }
}

/**
 * Controlador autónomo 2.5D de Haru - articulación completa.
 * API estable: update(dt), setEmotion, setSpeakingAmplitude, lookAt, processPcm16Buffer.
 */
@Stable
class AIAvatarController {

    private val _emotion = mutableStateOf(AvatarEmotion.ANIMANDO)
    val emotion: AvatarEmotion get() = _emotion.value

    // --- Salidas animadas (renderer) ---
    var breathOffsetY by mutableFloatStateOf(0f); private set
    var torsoAngle by mutableFloatStateOf(0f); private set
    var hipAngle by mutableFloatStateOf(0f); private set
    var headAngleX by mutableFloatStateOf(0f); private set
    var headAngleZ by mutableFloatStateOf(0f); private set

    // Física secundaria independiente
    var hairSwayAngle by mutableFloatStateOf(0f); private set
    var hairSideLSway by mutableFloatStateOf(0f); private set
    var hairSideRSway by mutableFloatStateOf(0f); private set
    var skirtFrontSway by mutableFloatStateOf(0f); private set
    var skirtLeftSway by mutableFloatStateOf(0f); private set
    var skirtRightSway by mutableFloatStateOf(0f); private set
    var shoulderPadSway by mutableFloatStateOf(0f); private set

    // Brazos (4 segmentos)
    var leftShoulderAngle by mutableFloatStateOf(0f); private set
    var leftElbowAngle by mutableFloatStateOf(0f); private set
    var rightShoulderAngle by mutableFloatStateOf(0f); private set
    var rightElbowAngle by mutableFloatStateOf(0f); private set
    var leftHandAngle by mutableFloatStateOf(0f); private set
    var rightHandAngle by mutableFloatStateOf(0f); private set
    var armLSpringAngle by mutableFloatStateOf(0f); private set
    var armRSpringAngle by mutableFloatStateOf(0f); private set
    var forearmLSpringAngle by mutableFloatStateOf(0f); private set
    var forearmRSpringAngle by mutableFloatStateOf(0f); private set

    // Piernas
    var leftThighAngle by mutableFloatStateOf(0f); private set
    var leftBootAngle by mutableFloatStateOf(0f); private set
    var rightThighAngle by mutableFloatStateOf(0f); private set
    var rightBootAngle by mutableFloatStateOf(0f); private set

    // Rostro
    var eyeOpenY by mutableFloatStateOf(1f); private set
    var pupilOffset by mutableStateOf(Offset.Zero); private set
    var browOffsetY by mutableFloatStateOf(0f); private set
    var browAngle by mutableFloatStateOf(0f); private set
    var cejaIzqAngle by mutableFloatStateOf(0f); private set
    var cejaDerAngle by mutableFloatStateOf(0f); private set
    var cejaIzqY by mutableFloatStateOf(0f); private set
    var cejaDerY by mutableFloatStateOf(0f); private set
    var mouthOpenY by mutableFloatStateOf(0f); private set

    // --- Internos ---
    private var elapsedTime = 0f
    private var voicePhase = AvatarVoicePhase.IDLE
    private var emotionHoldRemaining = 0f
    private var microBreathBias = 0f
    var autonomousActionCount: Int = 0
        private set
    private var blinkTimer = 2.5f
    private var isBlinking = false
    private var blinkPhase = 0f
    private var nextRandomAction = 4f
    private var gestureTimer = 0f
    private var activeGesture: EnergeticGesture? = null

    private var targetHeadAngleX = 0f
    private var targetHeadAngleZ = 0f
    private var targetTorsoAngle = 0f
    private var targetHipAngle = 0f
    private var targetPupilOffset = Offset.Zero
    private var targetBrowY = 0f
    private var targetBrowAngle = 0f
    private var targetCejaIzqAngle = 0f
    private var targetCejaDerAngle = 0f
    private var targetCejaIzqY = 0f
    private var targetCejaDerY = 0f
    private var targetLeftShoulder = 0f
    private var targetLeftElbow = 0f
    private var targetRightShoulder = 0f
    private var targetRightElbow = 0f
    private var targetLeftHand = 0f
    private var targetRightHand = 0f
    private var targetLeftThigh = 0f
    private var targetLeftBoot = 0f
    private var targetRightThigh = 0f
    private var targetRightBoot = 0f
    private var targetMouthOpen = 0f

    // Springs independientes
    private val hairSpring = Spring1D(110f, 8.5f)
    private val hairSideLSpring = Spring1D(120f, 9f)
    private val hairSideRSpring = Spring1D(120f, 9f)
    private val skirtFrontSpring = Spring1D(85f, 9f)
    private val skirtLeftSpring = Spring1D(80f, 8.5f)
    private val skirtRightSpring = Spring1D(80f, 8.5f)
    private val shoulderPadSpring = Spring1D(130f, 10f)
    private val armLSpring = Spring1D(150f, 11f)
    private val armRSpring = Spring1D(150f, 11f)
    private val forearmLSpring = Spring1D(160f, 12f)
    private val forearmRSpring = Spring1D(160f, 12f)

    /** Hablar o escuchar congela los gestos autónomos; al volver a IDLE se reanudan. */
    fun setVoicePhase(phase: AvatarVoicePhase) {
        voicePhase = phase
        if (phase != AvatarVoicePhase.IDLE) {
            activeGesture = null
            gestureTimer = 0f
        }
    }

    /** El tutor acaba de enviar una emoción: se mantiene al menos 5 segundos. */
    fun markTutorEmotion() {
        emotionHoldRemaining = EMOTION_HOLD_SECONDS
    }

    val currentVoicePhase: AvatarVoicePhase get() = voicePhase
    val emotionHoldSeconds: Float get() = emotionHoldRemaining

    /** Solo se permiten micro-gestos en IDLE y con la retención expirada. */
    fun canRunAutonomousAction(): Boolean =
        voicePhase == AvatarVoicePhase.IDLE && emotionHoldRemaining <= 0f

    fun setEmotion(newEmotion: AvatarEmotion) {
        _emotion.value = newEmotion
        // Reset pose targets to neutral baseline before applying
        targetHeadAngleZ = 0f; targetTorsoAngle = 0f; targetHipAngle = 0f
        targetBrowY = 0f; targetBrowAngle = 0f
        targetCejaIzqAngle = 0f; targetCejaDerAngle = 0f; targetCejaIzqY = 0f; targetCejaDerY = 0f
        targetLeftShoulder = 0f; targetLeftElbow = 0f; targetRightShoulder = 0f; targetRightElbow = 0f
        targetLeftHand = 0f; targetRightHand = 0f
        targetLeftThigh = 0f; targetLeftBoot = 0f; targetRightThigh = 0f; targetRightBoot = 0f
        when (newEmotion) {
            AvatarEmotion.ANIMANDO -> Unit
            AvatarEmotion.CELEBRANDO -> {
                targetHeadAngleZ = 5.5f; targetTorsoAngle = 1.5f
                targetBrowY = -4f; targetBrowAngle = -4f
                targetCejaIzqY = -3f; targetCejaDerY = -3f; targetCejaIzqAngle = -3f; targetCejaDerAngle = 3f
                targetLeftShoulder = -8f; targetLeftElbow = -15f
                targetRightShoulder = 8f; targetRightElbow = 15f
            }
            AvatarEmotion.PENSANDO -> {
                targetHeadAngleZ = -7.5f; targetTorsoAngle = -2f
                targetBrowY = -2f; targetBrowAngle = 6f
                targetCejaIzqAngle = 5f; targetCejaDerAngle = -2f; targetCejaIzqY = -1f; targetCejaDerY = -3f
                targetPupilOffset = Offset(-0.55f, -0.45f)
                targetRightShoulder = 22f; targetRightElbow = 45f; targetRightHand = 10f
            }
            AvatarEmotion.EXPLICANDO -> {
                targetHeadAngleZ = 3f; targetTorsoAngle = 1f
                targetBrowY = -3f; targetBrowAngle = -2f
                targetCejaIzqY = -2f; targetCejaDerY = -2f
                targetLeftShoulder = -18f; targetLeftElbow = -28f; targetLeftHand = -8f
                targetRightShoulder = 4f; targetRightElbow = 8f
            }
        }
    }

    fun lookAt(normalizedX: Float, normalizedY: Float) {
        val x = normalizedX.coerceIn(-1f, 1f)
        val y = normalizedY.coerceIn(-1f, 1f)
        targetPupilOffset = Offset(x, y)
        targetHeadAngleX = x * 10f
    }

    fun setSpeakingAmplitude(rmsValue: Float) {
        targetMouthOpen = if (rmsValue < 0.08f) 0f else (rmsValue * 3.5f).coerceIn(0f, 1f)
    }

    fun processPcm16Buffer(pcmBytes: ByteArray, bytesRead: Int) {
        if (bytesRead <= 1) { setSpeakingAmplitude(0f); return }
        var sumSquares = 0.0
        val sampleCount = bytesRead / 2
        var i = 0
        while (i < bytesRead - 1) {
            val sample = ((pcmBytes[i + 1].toInt() shl 8) or (pcmBytes[i].toInt() and 0xFF)).toShort()
            val n = sample / 32768.0
            sumSquares += n * n
            i += 2
        }
        setSpeakingAmplitude(sqrt(sumSquares / sampleCount).toFloat())
    }

    /** Gesto energético con física de resorte (señalar, celebrar, saludar). */
    fun triggerEnergeticGesture(gesture: EnergeticGesture) {
        activeGesture = gesture
        gestureTimer = when (gesture) {
            EnergeticGesture.SENIALAR -> 0.9f
            EnergeticGesture.SALUDO -> 1.1f
            EnergeticGesture.CONFUSION -> 1.2f
        }
        when (gesture) {
            EnergeticGesture.SENIALAR -> {
                targetLeftShoulder = -42f; targetLeftElbow = -55f; targetLeftHand = -10f
                targetRightShoulder = 6f; targetRightElbow = 10f
                targetHeadAngleZ = 4f; targetTorsoAngle = 2f
                targetPupilOffset = Offset(-0.7f, 0.1f)
            }
            EnergeticGesture.SALUDO -> {
                targetRightShoulder = 50f; targetRightElbow = 30f; targetRightHand = 20f
                targetLeftShoulder = -4f; targetLeftElbow = -6f
                targetHeadAngleZ = 6f
            }
            EnergeticGesture.CONFUSION -> {
                targetLeftShoulder = -55f; targetLeftElbow = -35f; targetLeftHand = -15f
                targetRightShoulder = 55f; targetRightElbow = 35f; targetRightHand = 15f
                targetHeadAngleZ = -2f; targetTorsoAngle = -2f; targetHipAngle = 1f
                targetCejaIzqY = -5f; targetCejaDerY = -5f
            }
        }
    }

    /**
     * Micro-gestos autónomos (parpadeo o respiración sutil) cada 3-6s, solo en
     * IDLE y fuera de la ventana de retención de una emoción pedagógica.
     * Nunca sobrescriben emoción, mirada ni postura durante SPEAKING/LISTENING.
     */
    fun updateRandomAutonomousActions(dt: Float) {
        if (!canRunAutonomousAction()) return
        nextRandomAction -= dt
        if (nextRandomAction > 0f) return
        nextRandomAction = Random.nextFloat() * 3f + 3f
        autonomousActionCount++
        when (Random.nextInt(2)) {
            0 -> { // parpadeo breve
                isBlinking = true; blinkPhase = 0f; blinkTimer = 0.12f
            }
            1 -> { // micro-respiración adicional, sin mover brazos ni mirada
                microBreathBias = Random.nextFloat() * 0.5f - 0.25f
            }
        }
    }

    fun update(deltaTime: Float) {
        val dt = deltaTime.coerceIn(0.001f, 0.05f)
        elapsedTime += dt
        if (emotionHoldRemaining > 0f) {
            emotionHoldRemaining = (emotionHoldRemaining - dt).coerceAtLeast(0f)
        }
        microBreathBias = lerp(microBreathBias, 0f, (dt * 0.6f).coerceIn(0f, 1f))

        val breathWave = sin(elapsedTime * 2.1f)
        val idleSway = cos(elapsedTime * 1.15f)
        breathOffsetY = breathWave * 3.5f + microBreathBias

        updateBlink(dt)
        updateRandomAutonomousActions(dt)

        // Gesture decay
        if (gestureTimer > 0f) {
            gestureTimer -= dt
            if (gestureTimer <= 0f) { activeGesture = null; setEmotion(emotion) }
        }

        val lerpSpeed = (dt * 7f).coerceIn(0f, 1f)
        torsoAngle = lerp(torsoAngle, targetTorsoAngle + idleSway * 1.2f, lerpSpeed)
        hipAngle = lerp(hipAngle, targetHipAngle + idleSway * 0.4f, lerpSpeed)
        headAngleX = lerp(headAngleX, targetHeadAngleX + idleSway * 2.0f, lerpSpeed)
        headAngleZ = lerp(headAngleZ, targetHeadAngleZ - idleSway * 1.5f, lerpSpeed)

        pupilOffset = Offset(
            lerp(pupilOffset.x, targetPupilOffset.x, lerpSpeed * 1.5f),
            lerp(pupilOffset.y, targetPupilOffset.y, lerpSpeed * 1.5f),
        )
        browOffsetY = lerp(browOffsetY, targetBrowY, lerpSpeed)
        browAngle = lerp(browAngle, targetBrowAngle, lerpSpeed)
        cejaIzqAngle = lerp(cejaIzqAngle, targetCejaIzqAngle, lerpSpeed)
        cejaDerAngle = lerp(cejaDerAngle, targetCejaDerAngle, lerpSpeed)
        cejaIzqY = lerp(cejaIzqY, targetCejaIzqY, lerpSpeed)
        cejaDerY = lerp(cejaDerY, targetCejaDerY, lerpSpeed)

        val armBreath = breathWave * 2.2f
        leftShoulderAngle = lerp(leftShoulderAngle, targetLeftShoulder - armBreath, lerpSpeed)
        leftElbowAngle = lerp(leftElbowAngle, targetLeftElbow - armBreath * 0.8f, lerpSpeed)
        rightShoulderAngle = lerp(rightShoulderAngle, targetRightShoulder + armBreath, lerpSpeed)
        rightElbowAngle = lerp(rightElbowAngle, targetRightElbow + armBreath * 0.8f, lerpSpeed)
        leftHandAngle = lerp(leftHandAngle, targetLeftHand, lerpSpeed)
        rightHandAngle = lerp(rightHandAngle, targetRightHand, lerpSpeed)

        leftThighAngle = lerp(leftThighAngle, targetLeftThigh, lerpSpeed)
        leftBootAngle = lerp(leftBootAngle, targetLeftBoot, lerpSpeed)
        rightThighAngle = lerp(rightThighAngle, targetRightThigh, lerpSpeed)
        rightBootAngle = lerp(rightBootAngle, targetRightBoot, lerpSpeed)

        val mouthLerp = (dt * 18f).coerceIn(0f, 1f)
        mouthOpenY = lerp(mouthOpenY, targetMouthOpen, mouthLerp)
        val speechNod = mouthOpenY * 1.8f
        breathOffsetY += speechNod

        // Springs independientes
        val headDrive = -(headAngleZ * 0.85f + torsoAngle * 0.5f)
        hairSwayAngle = hairSpring.update(headDrive, dt)
        hairSideLSway = hairSideLSpring.update(headDrive * 0.9f - 2f, dt)
        hairSideRSway = hairSideRSpring.update(headDrive * 0.9f + 2f, dt)
        skirtFrontSway = skirtFrontSpring.update(-(hipAngle * 0.8f + torsoAngle * 0.3f), dt)
        skirtLeftSway = skirtLeftSpring.update(-(hipAngle * 1.0f + torsoAngle * 0.4f) - 1.5f, dt)
        skirtRightSway = skirtRightSpring.update(-(hipAngle * 1.0f + torsoAngle * 0.4f) + 1.5f, dt)
        shoulderPadSway = shoulderPadSpring.update(torsoAngle * 0.5f, dt)
        armLSpringAngle = armLSpring.update(leftShoulderAngle, dt)
        armRSpringAngle = armRSpring.update(rightShoulderAngle, dt)
        forearmLSpringAngle = forearmLSpring.update(leftElbowAngle, dt)
        forearmRSpringAngle = forearmRSpring.update(rightElbowAngle, dt)
    }

    private fun updateBlink(dt: Float) {
        if (!isBlinking) {
            blinkTimer -= dt
            if (blinkTimer <= 0f) { isBlinking = true; blinkPhase = 0f }
        } else {
            blinkPhase += dt * 11f
            eyeOpenY = when {
                blinkPhase < 1f -> 1f - blinkPhase
                blinkPhase < 2f -> blinkPhase - 1f
                else -> {
                    isBlinking = false
                    blinkTimer = if (Random.nextFloat() < 0.20f) 0.12f else Random.nextFloat() * 3.2f + 2.2f
                    1f
                }
            }.coerceIn(0.05f, 1f)
        }
    }

    private fun lerp(start: Float, stop: Float, fraction: Float): Float = start + (stop - start) * fraction

    companion object {
        /** Retención mínima de una emoción recibida del tutor. */
        const val EMOTION_HOLD_SECONDS = 5f
    }
}
