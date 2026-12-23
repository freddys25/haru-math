package com.haru.math.webApp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.ComposeViewport
import com.haru.math.data.BffHttpClient
import com.haru.math.data.tutor.BffTutorClient
import com.haru.math.data.voice.BffTtsClient
import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.curriculum.LevelId
import com.haru.math.domain.curriculum.NodeType
import com.haru.math.domain.progress.InMemoryProgressRepository
import com.haru.math.presentation.ConversationalClassPresenter
import com.haru.math.presentation.MapViewModel
import com.haru.math.presentation.OnboardingUiState
import com.haru.math.presentation.VoiceMode
import com.haru.math.domain.session.SessionState
import com.haru.math.ui.avatar.AvatarEmotion
import com.haru.math.ui.map.LevelMapScreen
import com.haru.math.ui.onboarding.ParentalSettingsScreen
import com.haru.math.ui.screens.ConversationalClassScreen
import com.haru.math.ui.screens.LoginScreen
import com.haru.math.webApp.localStorage.LocalStorageSession
import com.haru.math.webApp.voice.WebBffVoiceOutput
import com.haru.math.webApp.voice.WebSpeechInput
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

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
    data object Settings : WebRoute
    data class Lesson(val levelId: String, val nodeId: String) : WebRoute
}

@Composable
private fun WebApp() {
    val scope = rememberCoroutineScope()
    val client = remember { BffHttpClient() }
    val bffTtsClient = remember {
        BffTtsClient(sessionTokenProvider = { LocalStorageSession.token() })
    }
    val tutorClient = remember {
        BffTutorClient(sessionTokenProvider = { LocalStorageSession.token() })
    }

    var sessionToken by remember { mutableStateOf(LocalStorageSession.token()) }
    var offlineMode by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isRegisterMode by remember { mutableStateOf(false) }
    var showLogout by remember { mutableStateOf(false) }
    var route by remember { mutableStateOf<WebRoute>(WebRoute.Map) }
    var loggedUsername by remember { mutableStateOf(LocalStorageSession.username()) }
    var voiceMode by remember { mutableStateOf(SessionState.resolveWebVoiceMode(LocalStorageSession.voiceMode())) }

    val progress = remember { InMemoryProgressRepository() }
    val curriculum = remember { CurriculumRepository(progress) }
    val mapViewModel = remember {
        MapViewModel(
            curriculum = curriculum,
            progress = progress,
            scope = scope
        )
    }

    // Pre-warm Render con /health al arrancar (ignora errores silenciosamente).
    LaunchedEffect(Unit) {
        healthCheck()
    }

    // Auto-save progress every 30 seconds when logged in
    LaunchedEffect(sessionToken) {
        while (true) {
            val token = sessionToken ?: break
            val progressSnapshot = progress.completed().toList()
            client.saveProgress(
                token = token,
                progress = com.haru.math.data.UserProgressDto(completedLevels = progressSnapshot),
            )
            delay(30_000)
        }
    }

    if (sessionToken == null && !offlineMode) {
        LoginScreen(
            onRegister = { username, pin ->
                errorMessage = null
                isLoading = true
                scope.launch {
                    val result = client.register(username.trim(), pin.trim())
                    result.onSuccess { login ->
                        LocalStorageSession.saveToken(login.token)
                        LocalStorageSession.saveUsername(username.trim())
                        loggedUsername = username.trim()
                        sessionToken = login.token
                        client.getProgress(login.token).onSuccess { dto ->
                            progress.replaceAll(dto.completedLevels)
                            mapViewModel.refresh()
                        }
                        offlineMode = false
                        route = WebRoute.Map
                    }.onFailure { err ->
                        consoleError("[Auth] register failed: ${err::class.simpleName}: ${err.message}")
                        errorMessage = when (err) {
                            is com.haru.math.data.BffAuthException.UserAlreadyExists -> "Ese nombre de usuario ya existe. Prueba iniciar sesion o elige otro nombre."
                            is com.haru.math.data.BffAuthException.InvalidCredentials -> "Datos invalidos. Revisa el usuario y un PIN de 4 a 12 digitos."
                            is com.haru.math.data.BffAuthException.Network -> "Error de conexion (${err.message}). Intenta de nuevo."
                            is com.haru.math.data.BffAuthException.Server -> "No pudimos conectar con el servidor (${err.message}). Intenta de nuevo."
                            else -> "No pudimos conectar con el servidor (${err::class.simpleName}). Intenta de nuevo."
                        }
                    }
                    isLoading = false
                }
            },
            onLogin = { username, pin ->
                errorMessage = null
                isLoading = true
                scope.launch {
                    val result = client.login(username.trim(), pin.trim())
                    result.onSuccess { login ->
                        LocalStorageSession.saveToken(login.token)
                        LocalStorageSession.saveUsername(username.trim())
                        loggedUsername = username.trim()
                        sessionToken = login.token
                        client.getProgress(login.token).onSuccess { dto ->
                            progress.replaceAll(dto.completedLevels)
                            mapViewModel.refresh()
                        }
                        offlineMode = false
                        route = WebRoute.Map
                    }.onFailure { err ->
                        consoleError("[Auth] login failed: ${err::class.simpleName}: ${err.message}")
                        errorMessage = when (err) {
                            is com.haru.math.data.BffAuthException.InvalidCredentials -> "Usuario o PIN incorrecto. Verifica tus datos o pulsa Crear cuenta nueva."
                            is com.haru.math.data.BffAuthException.UserAlreadyExists -> "Ese nombre de usuario ya existe. Prueba iniciar sesion o elige otro nombre."
                            is com.haru.math.data.BffAuthException.Network -> "Error de conexion (${err.message}). Intenta de nuevo."
                            is com.haru.math.data.BffAuthException.Server -> "No pudimos conectar con el servidor (${err.message}). Intenta de nuevo."
                            else -> "No pudimos conectar con el servidor (${err::class.simpleName}). Intenta de nuevo."
                        }
                    }
                    isLoading = false
                }
            },
            onOfflineMode = {
                offlineMode = true
                route = WebRoute.Map
            },
            isLoading = isLoading,
            errorMessage = errorMessage,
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
                onSettings = { route = WebRoute.Settings },
            )
        }

        WebRoute.Settings -> {
            val settingsState = remember(voiceMode) { OnboardingUiState(voiceMode = voiceMode) }
            ParentalSettingsScreen(
                state = settingsState,
                levels = (1..50).mapNotNull { curriculum.levelSpec(it) },
                qaUnlocked = false,
                onQaUnlockChange = {},
                onOpenLevelNow = { globalLevelNumber ->
                    val spec = curriculum.levelSpec(globalLevelNumber) ?: return@ParentalSettingsScreen
                    route = WebRoute.Lesson(levelId = spec.levelId.raw, nodeId = "lesson-${spec.levelId.raw}")
                },
                onGeminiKey = {},
                onElevenLabsKey = {},
                onVoiceId = {},
                onVoiceMode = { selected ->
                    voiceMode = selected
                    LocalStorageSession.saveVoiceMode(selected.name)
                },
                onSaveGeminiSettings = {},
                onTestConnection = {},
                onTestVoice = {},
                onSaveVoiceSettings = {},
                onLoadVoices = {},
                onLevelSelected = {},
                onLogout = {
                    scope.launch {
                        val token = sessionToken
                        if (!token.isNullOrBlank()) {
                            client.logout(token)
                        }
                        LocalStorageSession.clearToken()
                        LocalStorageSession.clearUsername()
                        sessionToken = null
                        loggedUsername = null
                        offlineMode = false
                        route = WebRoute.Map
                    }
                },
                onClose = { route = WebRoute.Map },
                isLoggedIn = !sessionToken.isNullOrBlank(),
                accountUsername = loggedUsername,
            )
        }

        is WebRoute.Lesson -> {
            val speechInput = remember { WebSpeechInput() }
            val voiceOutput = remember {
                WebBffVoiceOutput(
                    bffTtsClient = bffTtsClient,
                    onError = { message -> println("TTS Error: $message") },
                    onFallback = { /* fallback silencioso */ },
                    modeProvider = { voiceMode },
                )
            }
            val presenter = remember(current.levelId, sessionToken) {
                ConversationalClassPresenter(
                    tutor = tutorClient,
                    progress = progress,
                    bff = if (sessionToken != null) {
                        object : ConversationalClassPresenter.BffProgressWriter {
                            override suspend fun save(token: String) {
                                client.saveProgress(
                                    token,
                                    com.haru.math.data.UserProgressDto(completedLevels = progress.completed().toList()),
                                )
                            }
                        }
                    } else null,
                )
            }

            val speechRms by voiceOutput.speechRms.collectAsState()

            LaunchedEffect(current.levelId) {
                presenter.start(current.levelId, sessionToken)
                val reply = presenter.sendTeachingTurn("Ensename esta mision, Haru.")
                if (reply != null) {
                    presenter.setVoicePhase(com.haru.math.presentation.ClassVoicePhase.SPEAKING)
                    voiceOutput.speakReply(
                        raw = reply.text,
                        onAmplitude = { },
                        onDone = { presenter.setVoicePhase(com.haru.math.presentation.ClassVoicePhase.IDLE) },
                    )
                } else {
                    presenter.setVoicePhase(com.haru.math.presentation.ClassVoicePhase.IDLE)
                }
            }

            val handleVoiceRequested: () -> Unit = {
                scope.launch {
                    presenter.setVoicePhase(com.haru.math.presentation.ClassVoicePhase.LISTENING)
                    speechInput.startListening()
                    val result = speechInput.stopAndTranscribe()
                    val transcript = result.transcript
                    if (transcript?.isNotBlank() == true) {
                        val reply = presenter.submitStudentTurn(transcript)
                        if (reply != null) {
                            presenter.setVoicePhase(com.haru.math.presentation.ClassVoicePhase.SPEAKING)
                            voiceOutput.speakReply(
                                raw = reply.text,
                                onAmplitude = { },
                                onDone = { presenter.setVoicePhase(com.haru.math.presentation.ClassVoicePhase.IDLE) },
                            )
                        } else {
                            presenter.setVoicePhase(com.haru.math.presentation.ClassVoicePhase.IDLE)
                        }
                    } else {
                        presenter.setVoicePhase(com.haru.math.presentation.ClassVoicePhase.IDLE)
                    }
                }
            }
            ConversationalClassScreen(
                presenter = presenter,
                onBack = { route = WebRoute.Map },
                onCheckBoard = { answer ->
                    scope.launch {
                        val reply = presenter.submitBoardCheck(answer)
                        if (reply != null) {
                            presenter.setVoicePhase(com.haru.math.presentation.ClassVoicePhase.SPEAKING)
                            voiceOutput.speakReply(
                                raw = reply.text,
                                onAmplitude = { },
                                onDone = { presenter.setVoicePhase(com.haru.math.presentation.ClassVoicePhase.IDLE) },
                            )
                        }
                    }
                },
                onVoiceRequested = handleVoiceRequested,
                onRepeatRequested = {
                    scope.launch {
                        val reply = presenter.repeatHaru() ?: return@launch
                        presenter.setVoicePhase(com.haru.math.presentation.ClassVoicePhase.SPEAKING)
                        voiceOutput.speakReply(
                            raw = reply.text,
                            onAmplitude = { },
                            onDone = { presenter.setVoicePhase(com.haru.math.presentation.ClassVoicePhase.IDLE) },
                        )
                    }
                },
                onNextLevel = {
                    val nextLevelId = presenter.nextLevelId() ?: run {
                        route = WebRoute.Map
                        return@ConversationalClassScreen
                    }
                    val levelIdObj = try {
                        LevelId.from(nextLevelId)
                    } catch (_: Exception) {
                        null
                    }
                    if (levelIdObj == null) {
                        route = WebRoute.Map
                        return@ConversationalClassScreen
                    }
                    val nextLevelSpec = curriculum.levelSpec(levelIdObj)
                    val nextNodeId = nextLevelSpec?.let { spec ->
                        when (spec.nodeType) {
                            NodeType.LESSON -> "lesson-${spec.levelId.raw}"
                            NodeType.LAB -> "lab-${spec.unitId}"
                            NodeType.CHEST_BOSS -> "chest-${spec.unitId}"
                        }
                    }
                    if (nextNodeId != null) {
                        route = WebRoute.Lesson(levelId = nextLevelId, nodeId = nextNodeId)
                    } else {
                        route = WebRoute.Map
                    }
                },
                avatarEmotion = AvatarEmotion.ANIMANDO,
                speechRms = speechRms,
            )
        }
    }
}



@JsFun("(message) => { console.error(message); }")
private external fun consoleError(message: String)






