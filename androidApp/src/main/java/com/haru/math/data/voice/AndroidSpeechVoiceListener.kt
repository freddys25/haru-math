package com.haru.math.data.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.content.ContextCompat
import com.haru.math.domain.tutor.SpeechInput
import com.haru.math.domain.tutor.SpeechResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Entrada de voz nativa multi-turno basada en `android.speech.SpeechRecognizer`.
 *
 * No usa Vosk, no descarga modelos y no arrastra Google Play Services por
 * dependencia propia. Cada turno se abre en el hilo principal con un recognizer
 * nuevo: el estado anterior se cancela y se destruye antes de empezar, de modo
 * que un `ERROR_NO_MATCH` o un timeout no deja el micrófono trabado.
 */
class AndroidSpeechVoiceListener(
    context: Context,
    private val coordination: VoiceCoordination = VoiceCoordination(),
    private val speakingProvider: () -> Boolean = { false },
    private val onLevel: (Float) -> Unit = {},
    private val languageTag: String = "es-419",
    private val recognizerFactory: (Context) -> SpeechRecognizer? = {
        SpeechRecognizer.createSpeechRecognizer(it)
    },
    mainDispatcher: CoroutineDispatcher = Dispatchers.Main,
) : SpeechInput {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + mainDispatcher)
    private val turnState = SpeechTurnStateMachine()

    @Volatile private var recognizer: SpeechRecognizer? = null
    @Volatile private var terminalHandled = true
    @Volatile private var level = 0f
    @Volatile private var partialText = ""

    private var finalText: String? = null
    private var note = ""
    private var finishSignal = completedSignal(null, "")
    private var timeoutJob: Job? = null

    /** `SpeechRecognizer` solo funciona si el sistema ofrece servicio y hay permiso. */
    override val available: Boolean
        get() = permissionGranted && SpeechRecognizer.isRecognitionAvailable(appContext)

    val permissionGranted: Boolean
        get() = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

    val turnCount: Int get() = turnState.turnCount
    val recoveredTurns: Int get() = turnState.recoveredTurns

    private val recognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            level = (rmsdB.coerceAtLeast(0f) / 10f).coerceIn(0f, 1f)
            onLevel(level)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            turnState.markEndOfSpeech()
        }

        override fun onError(error: Int) {
            Log.w(TAG, "onError: code=$error, turn=${turnState.turnCount}")
            turnState.fail(error)
            finishTerminal(SpeechErrorMessages.forCode(error), null)
        }

        override fun onResults(results: Bundle?) {
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            Log.i(TAG, "onResults: hasText=${text.isNotEmpty()}, length=${text.length}, turn=${turnState.turnCount}")
            partialText = ""
            turnState.complete()
            if (text.isEmpty()) {
                finishTerminal(SpeechErrorMessages.NO_MATCH_TEXT, null)
            } else {
                finishTerminal("", text)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val received = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            partialText = received
            Log.i(TAG, "onPartialResults: length=${received.length}, turn=${turnState.turnCount}")
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    /** Abre un turno. Debe llamarse desde el hilo principal; se programamos ahí. */
    override fun startListening() {
        scope.launch {
            destroyRecognizer()
            timeoutJob?.cancel()
            finalText = null
            note = ""
            level = 0f
            onLevel(0f)
            partialText = ""
            terminalHandled = true
            Log.i(TAG, "startListening: permissionGranted=$permissionGranted, available=$available, turn=${turnState.turnCount}")

            when {
                !permissionGranted -> {
                    Log.w(TAG, "startListening aborted: RECORD_AUDIO not granted")
                    finishTerminal(SpeechErrorMessages.PERMISSION_TEXT, null)
                }
                !SpeechRecognizer.isRecognitionAvailable(appContext) -> {
                    Log.w(TAG, "startListening aborted: SpeechRecognizer unavailable")
                    finishTerminal(SpeechErrorMessages.SERVICE_TEXT, null)
                }
                speakingProvider() -> {
                    Log.i(TAG, "startListening deferred: Haru is speaking")
                    finishTerminal("Espera a que Haru termine de hablar. Inténtalo ahora.", null)
                }
                else -> {
                    val current = recognizerFactory(appContext)
                    if (current == null) {
                        Log.w(TAG, "startListening aborted: recognizerFactory returned null")
                        finishTerminal(SpeechErrorMessages.SERVICE_TEXT, null)
                        return@launch
                    }
                    recognizer = current
                    current.setRecognitionListener(recognitionListener)
                    turnState.beginTurn()
                    finishSignal = CompletableDeferred()
                    terminalHandled = false
                    coordination.onListeningStarted()
                    Log.i(TAG, "startListening: recognizer started, turn=${turnState.turnCount}")
                    current.startListening(recognitionIntent())
                    timeoutJob = launch {
                        delay(TURN_TIMEOUT_MS)
                        if (finishSignal.isActive) {
                            Log.w(TAG, "startListening timeout after ${TURN_TIMEOUT_MS}ms, turn=${turnState.turnCount}")
                            turnState.fail(SpeechErrors.SPEECH_TIMEOUT)
                            finishTerminal(SpeechErrorMessages.TIMEOUT_TEXT, null)
                        }
                    }
                }
            }
        }
    }

    private fun recognitionIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        val locale = runCatching { Locale.forLanguageTag(languageTag) }.getOrDefault(Locale("es", "ES"))
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.toLanguageTag())
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
    }

    /** Cierra el turno actual pidiendo el resultado final al recognizer. */
    override suspend fun stopAndTranscribe(): SpeechResult {
        scope.launch {
            if (!finishSignal.isActive) return@launch
            turnState.stopRequested()
            runCatching { recognizer?.stopListening() }
            delay(FINAL_RESULT_GRACE_MS)
            if (finishSignal.isActive) {
                finishTerminal(SpeechErrorMessages.NO_MATCH_TEXT, null)
            }
        }.join()
        return finishSignal.await()
    }

    /** Cancelación usada por la pausa mutua cuando Haru empieza a hablar. */
    fun cancelListening() {
        scope.launch {
            if (!finishSignal.isActive) return@launch
            turnState.complete()
            finishTerminal("", null)
        }
    }

    private fun finishTerminal(message: String, transcript: String?) {
        if (terminalHandled) return
        Log.i(TAG, "finishTerminal: hasTranscript=${transcript != null}, hasMessage=${message.isNotEmpty()}, turn=${turnState.turnCount}")
        terminalHandled = true
        finalText = transcript
        note = message
        level = 0f
        onLevel(0f)
        partialText = ""
        coordination.onListeningEnded()
        timeoutJob?.cancel()
        timeoutJob = null
        destroyRecognizer()
        if (finishSignal.isActive) {
            finishSignal.complete(SpeechResult(transcript, message))
        }
    }

    private fun destroyRecognizer() {
        val current = recognizer ?: return
        recognizer = null
        runCatching { current.cancel() }
        runCatching { current.destroy() }
    }

    override fun amplitude(): Float = level

    override suspend fun awaitTranscript(): SpeechResult {
        val result = finishSignal.await()
        return SpeechResult(
            transcript = finalText?.trim()?.takeIf { it.isNotBlank() } ?: result.transcript,
            note = if (note.isNotBlank()) note else result.note,
        )
    }

    override fun close() {
        destroyRecognizer()
        coordination.onListeningEnded()
        scope.cancel()
    }

    private fun completedSignal(transcript: String?, message: String): CompletableDeferred<SpeechResult> =
        CompletableDeferred<SpeechResult>().also { it.complete(SpeechResult(transcript, message)) }

    private companion object {
        const val TAG = "HaruSpeech"
        const val TURN_TIMEOUT_MS = 12_000L
        const val FINAL_RESULT_GRACE_MS = 1_200L
    }
}
