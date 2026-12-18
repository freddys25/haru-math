package com.haru.math.data.voice

/** Fases de un turno de escucha. Se reinicia antes de abrir cada turno. */
enum class SpeechTurnPhase { IDLE, LISTENING, ENDING, DONE }

/** Códigos de error de `SpeechRecognizer` replicated como constantes puras para JVM. */
object SpeechErrors {
    const val NETWORK_TIMEOUT = 1
    const val CLIENT = 2
    const val AUDIO = 3
    const val NETWORK = 4
    const val SERVER = 5
    const val SPEECH_TIMEOUT = 6
    const val NO_MATCH = 7
    const val RECOGNIZER_BUSY = 8
    const val INSUFFICIENT_PERMISSIONS = 9
}

/** Mensajes cortos y amables; nunca exponen detalles técnicos al menor. */
object SpeechErrorMessages {
    const val NO_MATCH_TEXT = "No te he entendido bien. Inténtalo otra vez, estoy aquí."
    const val TIMEOUT_TEXT = "No he oído nada. Puedes hablar cuando quieras."
    const val PERMISSION_TEXT = "Necesito permiso para escucharte. Puedes darlo desde Ajustes."
    const val SERVICE_TEXT = "El micrófono no está disponible ahora. La pizarra sigue funcionando."
    const val BUSY_TEXT = "Haru estaba ocupado. Inténtalo otra vez."
    const val GENERIC_TEXT = "No he podido escucharte ahora. Puedes intentarlo otra vez."

    fun forCode(code: Int?): String = when (code) {
        SpeechErrors.NO_MATCH -> NO_MATCH_TEXT
        SpeechErrors.SPEECH_TIMEOUT, SpeechErrors.NETWORK_TIMEOUT -> TIMEOUT_TEXT
        SpeechErrors.INSUFFICIENT_PERMISSIONS -> PERMISSION_TEXT
        SpeechErrors.RECOGNIZER_BUSY, SpeechErrors.CLIENT -> BUSY_TEXT
        else -> GENERIC_TEXT
    }
}

/**
 * Máquina de estados de escucha multi-turno. `beginTurn()` cancela
 * implícitamente cualquier turno anterior, de modo que el turno 2 y el 3 no
 * heredan un estado trabado tras `ERROR_NO_MATCH` o `ERROR_SPEECH_TIMEOUT`.
 */
class SpeechTurnStateMachine {

    private var phase: SpeechTurnPhase = SpeechTurnPhase.IDLE

    var turnCount: Int = 0
        private set

    var recoveredTurns: Int = 0
        private set

    var lastFailureCode: Int? = null
        private set

    val currentPhase: SpeechTurnPhase get() = phase
    val canBeginTurn: Boolean get() = phase == SpeechTurnPhase.IDLE || phase == SpeechTurnPhase.DONE

    fun beginTurn(): Int {
        if (phase == SpeechTurnPhase.LISTENING || phase == SpeechTurnPhase.ENDING) {
            recoveredTurns++
        }
        lastFailureCode = null
        phase = SpeechTurnPhase.LISTENING
        turnCount++
        return turnCount
    }

    fun markEndOfSpeech() {
        if (phase == SpeechTurnPhase.LISTENING) phase = SpeechTurnPhase.ENDING
    }

    fun stopRequested() {
        if (phase == SpeechTurnPhase.LISTENING) phase = SpeechTurnPhase.ENDING
    }

    fun complete() {
        phase = SpeechTurnPhase.DONE
    }

    fun fail(code: Int) {
        lastFailureCode = code
        phase = SpeechTurnPhase.DONE
    }

    fun release() {
        phase = SpeechTurnPhase.IDLE
    }
}
