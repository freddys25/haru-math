package com.haru.math.state

import android.content.Context
import androidx.lifecycle.lifecycleScope
import com.haru.math.presentation.ConversationalClassPresenter
import com.haru.math.presentation.MapViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicReference
import android.os.SystemClock
import android.util.Log
import com.haru.math.BuildConfig
import com.haru.math.data.BffHttpClient
import com.haru.math.data.settings.ParentalSettingsStore
import com.haru.math.data.tutor.BffTutorClient
import com.haru.math.data.tutor.GeminiTutorClient
import com.haru.math.data.voice.AndroidSpeechVoiceListener
import com.haru.math.data.voice.BffTtsClient
import com.haru.math.data.voice.ElevenLabsTtsClient
import com.haru.math.data.voice.NativeTtsEngine
import com.haru.math.data.voice.VoiceCoordination
import com.haru.math.data.voice.VoiceManager
import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.lab.LabNarrator
import com.haru.math.domain.math.MathEvaluationEngine
import com.haru.math.domain.progress.InMemoryProgressRepository
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.HaruPromptBuilder
import com.haru.math.domain.tutor.TutorContext
import com.haru.math.graphics.InkRecognizers

/** Compose manual de dependencias: sin Hilt, sin Koin, sin servicios de Google. */
class AppContainer(context: Context, private val lifecycleScope: (() -> CoroutineScope)? = null) {

    private val appContext = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings = ParentalSettingsStore(appContext)
    val progress = InMemoryProgressRepository()
    val curriculum = CurriculumRepository(progress, settings.isDeveloperUnlockEnabled)
    val math = MathEvaluationEngine()
    val labNarrator = LabNarrator()
    val promptBuilder = HaruPromptBuilder()
    val gemini = GeminiTutorClient(apiKeyProvider = { settings.geminiApiKey() })
    private val _sessionToken = MutableStateFlow<String?>(null)
    val sessionTokenFlow = _sessionToken.asStateFlow()
    val bffTutor = BffTutorClient(sessionTokenProvider = { _sessionToken.value })

    val avatarController = AvatarControllerImpl()
    val nativeTts = NativeTtsEngine(appContext)
    /** Último motivo por el que ElevenLabs caó al TTS nativo; lo muestra la tarjeta parental. */
    val voiceError = MutableStateFlow<String?>(null)
    val elevenLabs = ElevenLabsTtsClient(
        context = appContext,
        apiKeyProvider = { settings.elevenLabsApiKey() },
        voiceIdProvider = { settings.elevenLabsVoiceId() },
        nativeFallback = { nativeTts },
        onError = { voiceError.value = it },
    )
    /** Pausa mutua real entre TTS y micrófono. */
    val voiceCoordination = VoiceCoordination()
    private val bffTtsClient = BffTtsClient(sessionTokenProvider = { _sessionToken.value })
    val bffTts: com.haru.math.data.voice.BffTtsVoiceOutput = com.haru.math.data.voice.BffTtsVoiceOutput(
        context = appContext,
        bffTtsClient = bffTtsClient,
        nativeFallback = { nativeTts },
        onError = { voiceError.value = it },
        onFallback = { voice.markNativeFallback() },
    )
    val voice: VoiceManager = VoiceManager(
        context = appContext,
        bffTts = bffTts,
        native = nativeTts,
        coordination = voiceCoordination,
    )
    /**
     * Listener nativo principal: `SpeechRecognizer` sin modelos descargados ni
     * dependencia de Vosk en arranque.
     */
    val speech = AndroidSpeechVoiceListener(
        context = appContext,
        coordination = voiceCoordination,
        speakingProvider = { voice.isSpeaking },
        onLevel = { micRms.value = it },
    )
    init {
        voiceCoordination.onCancelListening = { speech.cancelListening() }
        voiceCoordination.onStopTts = { voice.stop() }
    }

    /** Nivel RMS del micrófono para el aro pulsante de Haru. */
    val micRms = MutableStateFlow(0f)

    /** Avisos amables cuando el permiso o el servicio de voz no están disponibles. */
    val voiceNotice = MutableStateFlow<String?>(null)

    fun showVoiceNotice(message: String) {
        voiceNotice.value = message
    }

    fun clearVoiceNotice() {
        voiceNotice.value = null
    }
    val conversation = VoiceConversationController(
        speechInput = speech,
        voiceOutput = voice,
        avatar = avatarController,
        tutor = bffTutor,
        speakingProvider = { voice.isSpeaking },
    )

    private val bffProgress = BffHttpClient()

    /** Presentador de la clase de tres zonas para las misiones N1 y N2. */
    val conversationalClass = ConversationalClassPresenter(
        tutor = bffTutor,
        progress = progress,
        bff = ConversationalClassPresenter.BffProgressWriter { token ->
            bffProgress.saveProgress(token, progress.get().toDto())
        },
    )

    val onboardingViewModel = OnboardingViewModel(
        settings = settings,
        bffTutor = bffTutor,
        voiceCatalog = elevenLabs,
        voice = voice,
        avatar = avatarController,
        voiceError = voiceError,
    )
    val mapViewModel = MapViewModel(
        curriculum = curriculum,
        progress = progress,
        developerUnlock = settings.isDeveloperUnlockEnabled,
        scope = appScope // Usa el alcance de aplicación para shared ViewModel
    )
    val exerciseViewModel = ExerciseViewModel(
        curriculum = curriculum,
        math = math,
        tutor = bffTutor,
        progress = progress,
        avatar = avatarController,
        voice = voice,
        speechInput = speech,
    )
    val labViewModel = LabViewModel(curriculum, labNarrator, avatarController, voice, promptBuilder)

    /** Conversación directa fuera de un ejercicio (mapa, laboratorio). */
    fun askDirectVoice() {
        appScope.launch {
            conversation.askOpenQuestion(genericTutorContext())
        }
    }

    /**
     * Prueba QA completa del avatar y la voz. Usa los componentes reales (SpeechRecognizer,
     * Gemini, TTS) pero inyecta la transcripción para que no dependa del micrófono.
     */
    suspend fun debugTestAvatarVoice(
        mockSpeech: String,
        tutorContext: TutorContext? = null,
    ): Boolean {
        if (!BuildConfig.DEBUG) return false

        avatarController.setListening(true)
        avatarController.setEmotion(HaruEmotion.ANIMO_CURIOSO)
        Log.i(TAG, "QA_AVATAR_TAP simulated=true state=LISTENING emotion=ANIMO_CURIOSO")

        val voskOk = runCatching {
            speech.startListening()
            val heard = withTimeout(8_000) { speech.stopAndTranscribe() }
            Log.i(TAG, "QA_SPEECH transcript=${heard.transcript.orEmpty()} note=${heard.note}")
            true
        }.getOrElse { error ->
            Log.e(TAG, "QA_SPEECH FAIL ${error.javaClass.simpleName}: ${error.message}")
            false
        }

        val context = (tutorContext ?: genericTutorContext())
            .copy(pregunta_o_duda_del_nino = mockSpeech)
        val geminiResult = runCatching { gemini.askDebug(context) }.getOrElse { error ->
            Log.e(TAG, "QA_VOICE_FAIL stage=gemini ${error.javaClass.simpleName}: ${error.message}")
            avatarController.setListening(false)
            return false
        }

        val tagValid = QA_EMOTION_TAG.containsMatchIn(geminiResult.raw)
        val expected = context.resultado_correcto_interno
        val spoiler = expected.isNotBlank() &&
            Regex("""(?<!\w)${Regex.escape(expected)}(?!\w)""")
                .containsMatchIn(geminiResult.reply.text)
        Log.i(
            TAG,
            "QA_GEMINI tag_valid=$tagValid spoiler=$spoiler " +
                "latency_ms=${geminiResult.latencyMs} emotion=${geminiResult.reply.emotion.name}",
        )
        if (!tagValid || spoiler) {
            Log.e(TAG, "QA_VOICE_FAIL stage=validation tag_valid=$tagValid spoiler=$spoiler")
            avatarController.setListening(false)
            return false
        }

        avatarController.setListening(false)
        avatarController.setEmotion(geminiResult.reply.emotion)
        val maxMouth = AtomicReference(0f)
        voice.speak(
            text = geminiResult.reply.text,
            emotion = geminiResult.reply.emotion,
            onAmplitude = { amplitude ->
                maxMouth.set(maxOf(maxMouth.get(), amplitude))
                avatarController.setMouthAmplitude(amplitude)
            },
        )
        for (i in 0..40) {
            if (maxMouth.get() > 0f) break
            delay(100)
        }
        val engine = voice.lastEngine.value
        val female = engine.startsWith("ELEVEN_LABS") || !engine.contains("male", ignoreCase = true)
        Log.i(
            TAG,
            "QA_TTS engine=$engine female=$female mouth_max=${maxMouth.get()} " +
                "emotion=${geminiResult.reply.emotion.name}",
        )

        debugInterruptAvatarVoice()
        val ok = voskOk && tagValid && !spoiler && female && maxMouth.get() > 0f
        Log.i(
            TAG,
            "QA_VOICE_RESULT ok=$ok vosk=$voskOk gemini_ms=${geminiResult.latencyMs} tts=$engine",
        )
        return ok
    }

    /** Segundo toque sobre Haru mientras habla: corta TTS y vuelve a IDLE. */
    fun debugInterruptAvatarVoice() {
        if (!BuildConfig.DEBUG) return
        voice.stop()
        avatarController.setMouthAmplitude(0f)
        avatarController.setListening(false)
        Log.i(TAG, "QA_VOICE_INTERRUPT state=IDLE speaking=false")
    }

    private fun genericTutorContext(): TutorContext = TutorContext(
        unidad = 1,
        titulo_unidad = "",
        nivel = "",
        titulo_nivel = "",
        operacion = "",
        enunciado = "",
        resultado_correcto_interno = "",
        respuesta_del_nino = "",
        diagnostico_error = "",
        pista_local = "Mira la pizarra y cuenta despacio.",
        pregunta_o_duda_del_nino = "",
        respuesta_aceptada = false,
        andamiaje = "",
    )

    fun close() {
        appScope.cancel()
        conversation.close()
        voice.shutdown()
    }

    /** Actualiza el token de sesion para el BffTutorClient */
    fun updateSessionToken(token: String?) {
        _sessionToken.value = token
    }

    private companion object {
        const val TAG = "HaruDebug"
        val QA_EMOTION_TAG = Regex(
            """^\s*\[EMOCION:[a-z_]+\]\s*""",
            RegexOption.IGNORE_CASE,
        )
    }
}
