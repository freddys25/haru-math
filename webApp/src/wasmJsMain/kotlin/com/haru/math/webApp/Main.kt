package com.haru.math.webApp

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.haru.math.data.BffHttpClient
import com.haru.math.data.tutor.BffTutorClient
import com.haru.math.domain.curriculum.CurriculumNode
import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.math.MathEvaluationEngine
import com.haru.math.domain.progress.InMemoryProgressRepository
import com.haru.math.domain.progress.ProgressRepository
import com.haru.math.domain.tutor.AvatarController
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.SpeechInput
import com.haru.math.domain.tutor.SpeechResult
import com.haru.math.domain.tutor.VoiceOutput
import com.haru.math.presentation.ExercisePresenter
import com.haru.math.presentation.MapViewModel
import com.haru.math.presentation.VoiceConversationPresenter
import com.haru.math.ui.map.LevelMapScreen
import com.haru.math.ui.screens.ExerciseScreen
import com.haru.math.ui.screens.LessonScreen
import com.haru.math.ui.screens.LoginScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Punto de entrada grafico de Haru Math en el navegador.
 * Muestra login al inicio y conecta con el BFF antes de entrar al mapa.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport(viewportContainerId = "composeTarget") {
        WebApp()
    }
}

private sealed interface WebRoute {
    data object Map : WebRoute
    data class Lesson(val levelId: String, val nodeId: String) : WebRoute
}

@Composable
private fun WebApp() {
    val scope = rememberCoroutineScope()
    val client = remember { BffHttpClient() }
    var sessionToken by remember { mutableStateOf<String?>(null) }
    var offlineMode by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isRegisterMode by remember { mutableStateOf(false) }
    val progress = remember { InMemoryProgressRepository() }
    val curriculum = remember { CurriculumRepository(progress) }
    val mapViewModel = remember { MapViewModel(curriculum = curriculum, progress = progress, scope = scope) }
    var route by remember { mutableStateOf<WebRoute>(WebRoute.Map) }

    // Auto-save progress every 30 seconds when logged in
    LaunchedEffect(sessionToken) {
        while (true) {
            val token = sessionToken ?: break
            val progressSnapshot = progress.completed().toList()
            client.saveProgress(
                token = token,
                progress = com.haru.math.data.UserProgressDto(completedLevels = progressSnapshot),
            )
            kotlinx.coroutines.delay(30_000)
        }
    }

    if (sessionToken == null && !offlineMode) {
        LoginScreen(
            onRegister = { username, pin ->
                errorMessage = null
                isLoading = true
                scope.launch {
                    val result = client.register(username, pin)
                    result.onSuccess { login ->
                        sessionToken = login.token
                        client.getProgress(login.token).onSuccess { dto ->
                            progress.replaceAll(dto.completedLevels)
                            mapViewModel.refresh()
                        }
                        offlineMode = false
                        route = WebRoute.Map
                    }.onFailure {
                        errorMessage = "No se pudo crear la cuenta. El nombre de usuario podria estar en uso."
                    }
                    isLoading = false
                }
            },
            onLogin = { username, pin ->
                errorMessage = null
                isLoading = true
                scope.launch {
                    val result = client.login(username, pin)
                    result.onSuccess { login ->
                        sessionToken = login.token
                        client.getProgress(login.token).onSuccess { dto ->
                            progress.replaceAll(dto.completedLevels)
                            mapViewModel.refresh()
                        }
                        offlineMode = false
                        route = WebRoute.Map
                    }.onFailure {
                        errorMessage = "No pudimos iniciar sesion. Revisa tus datos o usa modo sin cuenta."
                    }
                    isLoading = false
                }
            },
            onSkipOffline = {
                errorMessage = null
                sessionToken = null
                offlineMode = true
                route = WebRoute.Map
            },
            onToggleMode = { isRegisterMode = !isRegisterMode },
            isLoading = isLoading,
            errorMessage = errorMessage,
            isRegisterMode = isRegisterMode,
        )
        return
    }

    when (val current = route) {
        WebRoute.Map -> {
            LevelMapScreen(
                viewModel = mapViewModel,
                onNodeClick = { node ->
                    val levelId = mapViewModel.lessonIdFor(node) ?: return@LevelMapScreen
                    route = WebRoute.Lesson(levelId = levelId, nodeId = node.id)
                },
                onSettings = { },
            )
        }

        is WebRoute.Lesson -> {
            WebLessonFlow(
                levelIdRaw = current.levelId,
                nodeId = current.nodeId,
                sessionToken = sessionToken,
                curriculum = curriculum,
                progress = progress,
                scope = scope,
                onBack = {
                    mapViewModel.refresh()
                    route = WebRoute.Map
                },
            )
        }
    }
}

@Composable
private fun WebLessonFlow(
    levelIdRaw: String,
    nodeId: String,
    sessionToken: String?,
    curriculum: CurriculumRepository,
    progress: InMemoryProgressRepository,
    scope: CoroutineScope,
    onBack: () -> Unit,
) {
    val client = remember(sessionToken) { BffHttpClient() }
    val savingProgress = remember(progress, sessionToken, nodeId) {
        SavingProgressRepository(
            delegate = progress,
            onCompleted = { completedNodeId ->
                if (sessionToken != null && completedNodeId == nodeId) {
                    scope.launch {
                        client.saveProgress(
                            token = sessionToken,
                            progress = com.haru.math.data.UserProgressDto(
                                completedLevels = progress.completed().toList(),
                            ),
                        )
                    }
                }
            },
        )
    }
    val tutor = remember(sessionToken) { BffTutorClient(sessionTokenProvider = { sessionToken }) }
    val presenter = remember(levelIdRaw, sessionToken) {
        ExercisePresenter(
            curriculum = curriculum,
            math = MathEvaluationEngine(),
            tutor = tutor,
            progress = savingProgress,
            avatar = NoopAvatarController(),
            voice = NoopVoiceOutput(),
            conversation = VoiceConversationPresenter(
                speechInput = NoopSpeechInput(),
                voiceOutput = NoopVoiceOutput(),
                avatar = NoopAvatarController(),
                tutor = tutor,
            ),
            scope = scope,
        )
    }

    LaunchedEffect(levelIdRaw) {
        presenter.load(levelIdRaw)
    }

    LessonScreen(
        presenter = presenter,
        levelIdRaw = levelIdRaw,
        onBack = onBack,
        onSettings = { },
        onOpenLab = { },
        exerciseStage = { _, onObjectTapped, onStageElementTapped, onOpenLab ->
            ExerciseScreen(
                presenter = presenter,
                onOpenLab = onOpenLab,
                onObjectTapped = onObjectTapped,
                onStageElementTapped = onStageElementTapped,
            )
        },
    )
}

private class SavingProgressRepository(
    private val delegate: InMemoryProgressRepository,
    private val onCompleted: (String) -> Unit,
) : ProgressRepository {
    override fun completed(): Set<String> = delegate.completed()
    override fun isComplete(nodeId: String): Boolean = delegate.isComplete(nodeId)
    override fun markComplete(nodeId: String) {
        val wasComplete = delegate.isComplete(nodeId)
        delegate.markComplete(nodeId)
        if (!wasComplete) onCompleted(nodeId)
    }

    override fun reset() = delegate.reset()
    override fun replaceAll(nodeIds: Collection<String>) = delegate.replaceAll(nodeIds)
}

private class NoopAvatarController : AvatarController {
    override fun setEmotion(emotion: HaruEmotion) = Unit
    override fun setMouthAmplitude(value: Float) = Unit
    override fun setEyeTarget(x: Float, y: Float) = Unit
    override fun setListening(active: Boolean) = Unit
}

private class NoopVoiceOutput : VoiceOutput {
    override fun speak(text: String, emotion: HaruEmotion, onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        onAmplitude(0f)
        onDone()
    }

    override fun stop() = Unit

    override fun playTest(onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        onAmplitude(0f)
        onDone()
    }

    override fun speakReply(raw: String, onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        onAmplitude(0f)
        onDone()
    }
}

private class NoopSpeechInput : SpeechInput {
    override val available: Boolean = false
    override fun startListening() = Unit
    override fun amplitude(): Float = 0f
    override suspend fun stopAndTranscribe(): SpeechResult = SpeechResult(null, "Microfono no disponible en web.")
    override suspend fun awaitTranscript(): SpeechResult = stopAndTranscribe()
    override fun close() = Unit
}

