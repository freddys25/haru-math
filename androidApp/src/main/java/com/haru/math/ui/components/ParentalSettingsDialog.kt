package com.haru.math.ui.components

import androidx.compose.material.AlertDialog
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.haru.math.domain.curriculum.LevelSpec
import com.haru.math.state.OnboardingViewModel
import com.haru.math.ui.graphics.HaruCard
import com.haru.math.ui.onboarding.ParentalSettingsScreen

/** Panel de ajustes directo, sin puerta de PIN parental. */
@Composable
fun ParentalSettingsDialog(
    viewModel: OnboardingViewModel,
    onDismiss: () -> Unit,
    levels: List<LevelSpec>,
    onOpenLevel: (Int) -> Unit,
    onLogout: () -> Unit,
    isLoggedIn: Boolean = true,
    accountUsername: String? = "Cuenta activa",
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
        backgroundColor = HaruCard,
        title = { Text("Ajustes de Haru") },
        text = {
            ParentalSettingsScreen(
                state = viewModel.state,
                levels = levels,
                qaUnlocked = viewModel.state.qaUnlocked,
                onQaUnlockChange = viewModel::setDeveloperUnlockEnabled,
                onOpenLevelNow = { levelNumber ->
                    onOpenLevel(levelNumber)
                    onDismiss()
                },
                onGeminiKey = viewModel::onGeminiKey,
                onElevenLabsKey = viewModel::onElevenLabsKey,
                onVoiceId = viewModel::onVoiceId,
                onVoiceMode = viewModel::onVoiceMode,
                onSaveGeminiSettings = viewModel::saveGeminiSettings,
                onTestConnection = viewModel::testConnection,
                onTestVoice = viewModel::testVoice,
                onSaveVoiceSettings = viewModel::saveVoiceSettings,
                onLoadVoices = viewModel::loadVoices,
                onClose = onDismiss,
                onLevelSelected = {},
                onLogout = onLogout,
                isLoggedIn = isLoggedIn,
                accountUsername = accountUsername,
            )
        },
        confirmButton = {},
        dismissButton = {
            Duolingo3DButton(
                text = "Cerrar",
                onClick = onDismiss,
                color = Color(0xFFFF9600),
                height = 48.dp,
                fontSize = 15,
            )
        },
    )
}
