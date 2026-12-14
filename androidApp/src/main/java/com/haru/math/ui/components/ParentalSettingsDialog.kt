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
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.launch

/** Puerta parental: crea PIN si no existe, o verifica el PIN existente. */
@Composable
fun ParentalSettingsDialog(
    viewModel: OnboardingViewModel,
    onDismiss: () -> Unit,
    levels: List<LevelSpec>,
    onOpenLevel: (Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val pinConfigured = viewModel.state.pinConfigured
    var unlocked by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
        backgroundColor = HaruCard,
        title = {
            Text(
                if (unlocked) "Ajustes de Haru"
                else if (pinConfigured) "Verifica tu PIN"
                else "Crear PIN parental",
            )
        },
        text = {
            if (!unlocked) {
                Column {
                    Text(
                        if (pinConfigured) "Pide a un adulto el PIN de 4 digitos."
                        else "Crea un PIN de 4 digitos para ajustes.",
                    )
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
                    if (pinError) {
                        Text(
                            if (pinConfigured) "PIN incorrecto" else "PIN invalido o ya existe",
                            color = Color(0xFFEA2B2B),
                        )
                    }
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
                    text = if (pinConfigured) "Desbloquear" else "Guardar",
                    onClick = {
                        if (pin.length != 4) {
                            pinError = true
                        } else if (pinConfigured) {
                            scope.launch {
                                if (viewModel.verifyPinAsync(pin)) {
                                    unlocked = true
                                } else {
                                    pinError = true
                                }
                            }
                        } else {
                            scope.launch {
                                if (viewModel.createPin(pin)) {
                                    unlocked = true
                                } else {
                                    pinError = true
                                }
                            }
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
