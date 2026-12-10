package com.haru.math.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.AlertDialog
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.haru.math.domain.curriculum.LevelSpec
import com.haru.math.state.OnboardingViewModel
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruCard
import com.haru.math.ui.onboarding.ParentalSettingsScreen

/** Puerta parental: opcionalmente pide PIN antes de mostrar la configuración completa. */
@Composable
fun ParentalSettingsDialog(
    hasPin: Boolean,
    viewModel: OnboardingViewModel,
    onVerifyPin: (String) -> Boolean,
    onDismiss: () -> Unit,
    levels: List<LevelSpec>,
    onOpenLevel: (Int) -> Unit,
) {
    var unlocked by remember { mutableStateOf(!hasPin) }
    var pin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
        backgroundColor = HaruCard,
        title = { Text("Ajustes de Haru") },
        text = {
            if (!unlocked) {
                Column {
                    Text("Pide a un adulto el PIN de 4 dígitos.")
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = pin,
                        onValueChange = {
                            pin = it.filter { c -> c.isDigit() }.take(4)
                            pinError = false
                        },
                        label = { Text("PIN parental") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        isError = pinError,
                    )
                    if (pinError) Text("PIN incorrecto", color = Color(0xFFEA2B2B))
                }
            } else {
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
                    onPin = viewModel::onPin,
                    onSaveGeminiSettings = viewModel::saveGeminiSettings,
                    onTestConnection = viewModel::testConnection,
                    onTestVoice = viewModel::testVoice,
                    onSaveVoiceSettings = viewModel::saveVoiceSettings,
                    onLoadVoices = viewModel::loadVoices,
                    onSavePin = viewModel::savePin,
                    onClose = onDismiss,
                    onLevelSelected = {},
                )
            }
        },
        confirmButton = {
            if (!unlocked) {
                Duolingo3DButton(
                    text = "Desbloquear",
                    onClick = {
                        if (onVerifyPin(pin)) {
                            unlocked = true
                        } else {
                            pinError = true
                        }
                    },
                    color = HaruBlue,
                    height = 48.dp,
                    fontSize = 15,
                )
            }
        },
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
