package com.haru.math.ui

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.AlertDialog
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.haru.math.BuildConfig
import com.haru.math.data.BffHttpClient
import com.haru.math.data.voice.SpeechErrorMessages
import com.haru.math.debug.DebugCommand
import com.haru.math.debug.DebugTestBridge
import com.haru.math.domain.curriculum.CurriculumNode
import com.haru.math.domain.curriculum.LevelId
import com.haru.math.presentation.MapViewModel
import com.haru.math.state.AppContainer
import com.haru.math.ui.avatar.HaruAvatarCornerWidget
import com.haru.math.ui.avatar.HaruInteractionState
import kotlinx.coroutines.launch
import com.haru.math.ui.components.Duolingo3DButton
import com.haru.math.ui.components.ParentalSettingsDialog
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruCoral
import com.haru.math.ui.graphics.HaruGreen
import com.haru.math.ui.graphics.HaruOrange
import com.haru.math.ui.exercise.ExerciseScreen
import com.haru.math.ui.lab.ContextualLabSheet
import com.haru.math.ui.map.LevelMapScreen
import com.haru.math.ui.onboarding.OnboardingScreen
import com.haru.math.ui.screens.LessonScreen
import com.haru.math.ui.screens.LoginScreen
import com.haru.math.ui.qaTag
import com.haru.math.update.AppUpdateChecker
import com.haru.math.update.AppUpdateManifest
import com.haru.math.update.ApkDownloaderInstaller
import com.haru.math.update.InstallResult
import com.haru.math.update.UpdateResult

private const val QA_TAG = "HaruDebug"

private sealed class Screen {
    object Login : Screen()
    object Onboarding : Screen()
    object Map : Screen()
    data class Exercise(val levelId: String) : Screen()
    data class Lab(val unit: Int, val back: Screen) : Screen()
}

@Composable
fun HaruMathApp(container: AppContainer) {
    val parentalSnapshot = container.settings.snapshot()
    val configured = parentalSnapshot.onboardingComplete &&
        parentalSnapshot.geminiApiKey.isNotBlank()
    var showSettings by remember { mutableStateOf(false) }
    var screen by remember {
        mutableStateOf<Screen>(Screen.Login)
    }
    var sessionToken by remember { mutableStateOf<String?>(null) }
    var offlineMode by remember { mutableStateOf(false) }
    var loginLoading by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<String?>(null) }
    var isRegisterMode by remember { mutableStateOf(false) }
    val bffClient = remember { BffHttpClient() }

    // Auto-save progress every 30 seconds when logged in
    LaunchedEffect(sessionToken) {
        while (true) {
            val token = sessionToken ?: break
            val progressSnapshot = container.progress.get()
            bffClient.saveProgress(token, progressSnapshot.toDto())
            kotlinx.coroutines.delay(30_000)
        }
    }

    val completedCount = container.mapViewModel.state.value.completed.size
    val stars = completedCount * 3
    val streak = 1 + completedCount / 5

    val speaking by container.voice.speaking.collectAsState()
    val listening by container.avatarController.listening.collectAsState()
    val micRms by container.micRms.collectAsState()
    val avatarEmotion by container.avatarController.emotion.collectAsState()
    val voiceNotice by container.voiceNotice.collectAsState()
    val interactionState = when {
        speaking -> HaruInteractionState.SPEAKING
        listening -> HaruInteractionState.LISTENING
        else -> HaruInteractionState.IDLE
    }
    val appScope = rememberCoroutineScope()

    val updateContext = LocalContext.current.applicationContext
    val updateChecker = remember { AppUpdateChecker() }
    val updateInstaller = remember(updateContext) { ApkDownloaderInstaller(updateContext) }
    val updateProgress by updateInstaller.progress.collectAsState(initial = 0)
    var pendingUpdate by remember { mutableStateOf<AppUpdateManifest?>(null) }
    var updateMessage by remember { mutableStateOf<String?>(null) }
    var downloadingUpdate by remember { mutableStateOf(false) }
    var checkingVersion by remember { mutableStateOf(false) }
    var versionStatusMessage by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            updateChecker.close()
            updateInstaller.close()
        }
    }

    fun checkVersion(manual: Boolean) {
        if (manual && checkingVersion) return
        appScope.launch {
            if (manual) {
                checkingVersion = true
                versionStatusMessage = null
            }
            when (val result = updateChecker.checkForUpdate(BuildConfig.VERSION_CODE)) {
                is UpdateResult.UpdateAvailable -> {
                    pendingUpdate = result.manifest
                    if (manual) versionStatusMessage = "Hay una actualizacion disponible."
                }
                UpdateResult.NoUpdate -> {
                    if (manual) versionStatusMessage = "Ya tienes la ultima version."
                }
                UpdateResult.Unavailable -> {
                    if (manual) versionStatusMessage = "No se pudo verificar la version. Revisa tu conexion."
                }
            }
            if (manual) checkingVersion = false
        }
    }

    LaunchedEffect(Unit) {
        checkVersion(manual = false)
    }

    fun startDirectVoice() {
        when (screen) {
            is Screen.Exercise -> container.exerciseViewModel.startDirectVoice()
            else -> container.askDirectVoice()
        }
    }

    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startDirectVoice()
        } else {
            container.showVoiceNotice(SpeechErrorMessages.PERMISSION_TEXT)
            if (screen is Screen.Exercise) container.exerciseViewModel.onVoicePermissionDenied()
        }
    }

    val onAvatarTapped: () -> Unit = {
        when (interactionState) {
            HaruInteractionState.IDLE -> {
                val granted = ContextCompat.checkSelfPermission(
                    updateContext,
                    Manifest.permission.RECORD_AUDIO,
                ) == PackageManager.PERMISSION_GRANTED
                when {
                    !granted -> micPermission.launch(Manifest.permission.RECORD_AUDIO)
                    container.speech.available -> startDirectVoice()
                    else -> container.showVoiceNotice(SpeechErrorMessages.SERVICE_TEXT)
                }
            }
            HaruInteractionState.LISTENING -> appScope.launch {
                container.speech.stopAndTranscribe()
            }
            HaruInteractionState.SPEAKING -> {
                container.voice.stop()
                container.avatarController.setMouthAmplitude(0f)
            }
        }
    }

    var loadedExercise by remember { mutableStateOf<String?>(null) }
    var loadedLab by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(screen) {
        when (val current = screen) {
            is Screen.Exercise -> if (loadedExercise != current.levelId) {
                container.exerciseViewModel.load(current.levelId)
                loadedExercise = current.levelId
            }
            is Screen.Lab -> if (loadedLab != current.unit) {
                container.labViewModel.load(current.unit)
                loadedLab = current.unit
            }
            else -> Unit
        }
    }

    if (BuildConfig.DEBUG) {
        LaunchedEffect(interactionState, avatarEmotion) {
            Log.i(
                QA_TAG,
                "QA_AVATAR_STATE interaction=$interactionState emotion=${avatarEmotion.name} " +
                    "speaking=$speaking",
            )
        }
        LaunchedEffect(Unit) {
            DebugTestBridge.commands.collect { command ->
                when (command) {
                    is DebugCommand.OpenLevel -> {
                        val spec = container.curriculum.levelSpec(command.level)
                        val raw = spec?.levelId?.raw
                        if (spec == null || raw == null) {
                            Log.e(QA_TAG, "QA_OPEN FAIL level=${command.level} reason=invalid_level")
                        } else {
                            container.exerciseViewModel.load(raw)
                            loadedExercise = raw
                            screen = Screen.Exercise(raw)
                            showSettings = false
                            Log.i(
                                QA_TAG,
                                "QA_OPEN level=N${command.level} id=$raw title=${spec.title} " +
                                    "kind=${spec.nodeType.name} scaffold=${spec.scaffoldLevel.name} " +
                                    "exercises=${spec.exercisesRequired}",
                            )
                        }
                    }

                    DebugCommand.SolveCurrent -> {
                        val ok = container.exerciseViewModel.debugSolveCurrent()
                        Log.i(QA_TAG, "QA_SOLVE_RESULT ok=$ok")
                    }

                    is DebugCommand.TestAvatarVoice -> {
                        val context = if (screen is Screen.Exercise) {
                            container.exerciseViewModel.debugTutorContext(command.speech)
                        } else {
                            null
                        }
                        val ok = container.debugTestAvatarVoice(command.speech, context)
                        Log.i(QA_TAG, "QA_VOICE_COMMAND_RESULT ok=$ok")
                    }
                }
            }
        }
    }

    BackHandler(enabled = !showSettings && screen !is Screen.Map && screen !is Screen.Onboarding) {
        screen = when (val current = screen) {
            is Screen.Lab -> current.back
            is Screen.Exercise -> Screen.Map
            else -> Screen.Map
        }
    }

    Box(Modifier.fillMaxSize()) {
        when (val current = screen) {
            Screen.Login -> {
                Box(Modifier.fillMaxSize()) {
                    LoginScreen(
                        onRegister = { username, pin ->
                            if (loginLoading) return@LoginScreen
                            loginLoading = true
                            loginError = null
                            appScope.launch {
                                val result = bffClient.register(username, pin)
                                result.onSuccess { login ->
                                    container.updateSessionToken(login.token)
                                    sessionToken = login.token
                                    bffClient.getProgress(login.token).onSuccess { dto ->
                                        container.progress.replaceAll(dto.completedLevels)
                                        container.mapViewModel.refresh()
                                    }
                                    loginLoading = false
                                    screen = Screen.Map
                                }.onFailure {
                                    loginError = "No se pudo crear la cuenta. El nombre de usuario podria estar en uso."
                                    loginLoading = false
                                }
                            }
                        },
                        onLogin = { username, pin ->
                            if (loginLoading) return@LoginScreen
                            loginLoading = true
                            loginError = null
                            appScope.launch {
                                val result = bffClient.login(username, pin)
                                result.onSuccess { login ->
                                    container.updateSessionToken(login.token)
                                    sessionToken = login.token
                                    bffClient.getProgress(login.token).onSuccess { dto ->
                                        container.progress.replaceAll(dto.completedLevels)
                                        container.mapViewModel.refresh()
                                    }
                                    loginLoading = false
                                    screen = Screen.Map
                                }.onFailure {
                                    loginError = "No se pudo iniciar sesion. Revisa tu nombre y PIN."
                                    loginLoading = false
                                }
                            }
                        },
                        onSkipOffline = {
                            offlineMode = true
                            loginError = null
                            screen = Screen.Map
                        },
                        onToggleMode = { isRegisterMode = !isRegisterMode },
                        isLoading = loginLoading,
                        errorMessage = loginError,
                        isRegisterMode = isRegisterMode,
                        modifier = Modifier.padding(bottom = 112.dp),
                    )

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Duolingo3DButton(
                            text = if (checkingVersion) "Verificando..." else "Verificar versión",
                            onClick = { checkVersion(manual = true) },
                            modifier = Modifier.fillMaxWidth(),
                            color = HaruBlue,
                            enabled = !checkingVersion,
                            height = 48.dp,
                            fontSize = 15,
                            qaLabel = "version_check",
                        )

                        val status = versionStatusMessage
                        if (!status.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(text = status)
                        }
                    }
                }
            }

            Screen.Onboarding -> OnboardingScreen(
                viewModel = container.onboardingViewModel,
                onComplete = { screen = Screen.Map },
            )

            Screen.Map -> LevelMapScreen(
                viewModel = container.mapViewModel.apply { refresh() },
                onNodeClick = { node -> screen = navigate(node) },
                onSettings = { showSettings = true },
                streak = streak,
                stars = stars,
            )

            is Screen.Exercise -> LessonScreen(
                presenter = container.exerciseViewModel.presenter,
                levelIdRaw = current.levelId,
                streak = streak,
                stars = stars,
                onBack = { screen = Screen.Map },
                onSettings = { showSettings = true },
                onOpenLab = {
                    val unit = current.levelId.substringBefore(".").toIntOrNull() ?: 1
                    container.labViewModel.load(unit)
                    screen = Screen.Lab(unit, current)
                },
                exerciseStage = { _, onObjectTapped, onStageElementTapped, stageOpenLab ->
                    ExerciseScreen(
                        viewModel = container.exerciseViewModel,
                        onOpenLab = stageOpenLab,
                        onObjectTapped = onObjectTapped,
                        onStageElementTapped = onStageElementTapped,
                    )
                },
            )

            is Screen.Lab -> Unit
        }

        ContextualLabSheet(
            visible = screen is Screen.Lab,
            viewModel = container.labViewModel,
            onDismiss = {
                screen = (screen as? Screen.Lab)?.back ?: Screen.Map
            },
        )

        // Se dibuja después del panel: en el laboratorio Haru queda por encima del
        // velo y de la hoja, en la esquina superior derecha, sin solaparse.
        if (screen !is Screen.Onboarding) {
            HaruAvatarCornerWidget(
                controller = container.avatarController,
                interactionState = interactionState,
                micRmsLevel = micRms,
                onAvatarTapped = onAvatarTapped,
                modifier = Modifier
                    .align(if (screen is Screen.Lab) Alignment.TopEnd else Alignment.BottomEnd)
                    .padding(
                        end = 12.dp,
                        top = if (screen is Screen.Lab) 76.dp else 0.dp,
                        bottom = if (screen is Screen.Lab) 0.dp else 12.dp,
                    )
                    .qaTag("haru_avatar_corner"),
            )
        }

        if (showSettings) {
            ParentalSettingsDialog(
                viewModel = container.onboardingViewModel,
                onDismiss = { showSettings = false },
                levels = container.curriculum.getAllLevels(),
                onOpenLevel = { levelNumber ->
                    val raw = container.curriculum.levelSpec(levelNumber)?.levelId?.raw
                    if (raw != null) {
                        container.exerciseViewModel.load(raw)
                        loadedExercise = raw
                        screen = Screen.Exercise(raw)
                        showSettings = false
                    }
                },
            )
        }

        val activeNotice = voiceNotice
        if (activeNotice != null) {
            AlertDialog(
                onDismissRequest = { container.clearVoiceNotice() },
                title = { Text("Voz de Haru") },
                text = { Text(activeNotice) },
                confirmButton = {
                    androidx.compose.material.Button(onClick = { container.clearVoiceNotice() }) {
                        Text("Entendido")
                    }
                },
            )
        }

        val activeUpdate = pendingUpdate
        if (activeUpdate != null) {
            AlertDialog(
                onDismissRequest = {
                    if (!activeUpdate.forceUpdate && !downloadingUpdate) pendingUpdate = null
                },
                title = { Text("Hay una actualizacion disponible") },
                text = {
                    Column {
                        Text(
                            text = activeUpdate.releaseNotes.ifBlank {
                                "Se mejoraron detalles de la aplicacion."
                            },
                        )
                        if (downloadingUpdate) {
                            Spacer(Modifier.height(12.dp))
                            LinearProgressIndicator(
                                progress = updateProgress / 100f,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text("Descargando actualizacion: $updateProgress%")
                        }
                        val message = updateMessage
                        if (message != null) {
                            Spacer(Modifier.height(12.dp))
                            Text(text = message, color = HaruCoral)
                        }
                    }
                },
                confirmButton = {
                    androidx.compose.material.Button(
                        onClick = {
                            if (!downloadingUpdate) {
                                downloadingUpdate = true
                                updateMessage = null
                                appScope.launch {
                                    when (val result = updateInstaller.downloadAndInstall(activeUpdate)) {
                                        InstallResult.Installed -> {
                                            pendingUpdate = null
                                            updateMessage = null
                                        }
                                        InstallResult.NeedsPermission -> {
                                            updateMessage = "Permite instalar aplicaciones desconocidas en los ajustes del sistema y vuelve a intentarlo."
                                        }
                                        InstallResult.HashMismatch -> {
                                            updateMessage = "No se pudo verificar el archivo. La instalacion se cancelo por seguridad."
                                        }
                                        is InstallResult.Failed -> updateMessage = result.message
                                    }
                                    downloadingUpdate = false
                                }
                            }
                        },
                        enabled = !downloadingUpdate,
                        colors = androidx.compose.material.ButtonDefaults.buttonColors(
                            backgroundColor = HaruGreen,
                            contentColor = androidx.compose.ui.graphics.Color.White,
                        ),
                    ) {
                        Text("Actualizar")
                    }
                },
                dismissButton = {
                    if (!activeUpdate.forceUpdate) {
                        androidx.compose.material.TextButton(
                            onClick = { pendingUpdate = null },
                            enabled = !downloadingUpdate,
                        ) {
                            Text("Ahora no", color = HaruOrange)
                        }
                    }
                },
            )
        }
    }
}

private fun navigate(node: CurriculumNode): Screen = when (node) {
    is CurriculumNode.Lesson -> Screen.Exercise(node.lesson.levelId.raw)
    is CurriculumNode.Lab -> Screen.Exercise(LevelId(node.lab.unit, 9).raw)
    is CurriculumNode.Chest -> Screen.Exercise(LevelId(node.chest.unit, 10).raw)
}
