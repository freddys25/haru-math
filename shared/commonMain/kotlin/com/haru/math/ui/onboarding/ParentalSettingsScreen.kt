package com.haru.math.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.haru.math.domain.curriculum.LevelSpec
import com.haru.math.domain.ports.openExternalLink
import com.haru.math.presentation.OnboardingUiState
import com.haru.math.presentation.VoiceMode
import com.haru.math.ui.components.Duolingo3DButton

@Composable
fun ParentalSettingsScreen(
    state: OnboardingUiState,
    levels: List<LevelSpec>,
    qaUnlocked: Boolean,
    onQaUnlockChange: (Boolean) -> Unit,
    onOpenLevelNow: (Int) -> Unit,
    onGeminiKey: (String) -> Unit,
    onElevenLabsKey: (String) -> Unit,
    onVoiceId: (String) -> Unit,
    onVoiceMode: (VoiceMode) -> Unit,
    onSaveGeminiSettings: () -> Unit,
    onTestConnection: () -> Unit,
    onTestVoice: () -> Unit,
    onSaveVoiceSettings: () -> Unit,
    onLoadVoices: () -> Unit,
    onLevelSelected: (LevelSpec) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    onClose: () -> Unit,
    isLoggedIn: Boolean = false,
    accountUsername: String? = null,
) {
    var revealGemini by remember { mutableStateOf(false) }
    var levelMenuOpen by remember { mutableStateOf(false) }
    var selectedLevel by remember { mutableStateOf(1) }
    val selectedSpec = levels.firstOrNull { it.levelNumber == selectedLevel }
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text("Configuracion parental", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "Haru necesita una clave de Gemini para explicar con carino. Las matematicas siempre se calculan dentro de la app.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF666666),
        )
        Spacer(Modifier.height(12.dp))

        Card(
            shape = RoundedCornerShape(18.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF4FAFF)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Cuenta", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                if (isLoggedIn) {
                    val shownUser = accountUsername?.takeIf { it.isNotBlank() } ?: "Sesion activa"
                    Text(
                        "Usuario activo: $shownUser",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF2B4A5A),
                    )
                    Spacer(Modifier.height(10.dp))
                    Duolingo3DButton(
                        text = "Cerrar sesión",
                        onClick = onLogout,
                        color = Color(0xFFFF6B6B),
                        modifier = Modifier.fillMaxWidth(),
                        height = 48.dp,
                        fontSize = 15,
                    )
                } else {
                    Text(
                        "No hay una sesion iniciada.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF666666),
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // QA Card moved to top - required for quick testing access
        Card(
            shape = RoundedCornerShape(18.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF6F0FF)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Modo QA / Pruebas", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Desbloqueo solo en memoria: se apaga al reiniciar y no borra el progreso real.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF6A4C93),
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Desbloquear los 50 niveles temporalmente",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = qaUnlocked, onCheckedChange = onQaUnlockChange)
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onOpenLevelNow(1) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Abrir N1 (1.1)")
                    }
                    Button(
                        onClick = { onOpenLevelNow(11) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Abrir N2 (2.1)")
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(
            shape = RoundedCornerShape(18.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Conexion con Haru (Gemini)", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = {
                    openExternalLink("https://aistudio.google.com/app/apikey")
                }) {
                    Text("Obtener API Key de Gemini")
                }
                OutlinedTextField(
                    value = state.geminiKey,
                    onValueChange = onGeminiKey,
                    label = { Text("API Key de Gemini") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = if (revealGemini) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        TextButton(onClick = { revealGemini = !revealGemini }) {
                            Text(if (revealGemini) "Ocultar" else "Mostrar")
                        }
                    },
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        onSaveGeminiSettings()
                        onTestConnection()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Guardar y Probar")
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        VoiceSettingsCard(
            mode = state.voiceMode,
            apiKey = state.elevenLabsKey,
            voiceId = state.elevenLabsVoiceId,
            voiceOptions = state.voiceOptions,
            voicesLoading = state.voicesLoading,
            testing = state.voiceTesting,
            onModeChange = onVoiceMode,
            onApiKeyChange = onElevenLabsKey,
            onVoiceIdChange = onVoiceId,
            onLoadVoices = onLoadVoices,
            onSave = onSaveVoiceSettings,
            onTest = onTestVoice,
        )

        Spacer(Modifier.height(12.dp))
        Card(
            shape = RoundedCornerShape(18.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF6F0FF)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Herramientas de Prueba (QA)", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Desbloqueo solo en memoria: se apaga al reiniciar y no borra el progreso real.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF6A4C93),
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Desbloquear los 50 niveles temporalmente",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(checked = qaUnlocked, onCheckedChange = onQaUnlockChange)
                }
                Spacer(Modifier.height(12.dp))
                Text("Saltar directo al nivel", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = { levelMenuOpen = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (selectedSpec == null) {
                            "N$selectedLevel"
                        } else {
                            "N${selectedSpec.levelNumber} U${selectedSpec.unitId} ${selectedSpec.title} ${selectedSpec.scaffoldLevel.name}"
                        },
                    )
                }
                DropdownMenu(
                    expanded = levelMenuOpen,
                    onDismissRequest = { levelMenuOpen = false },
                ) {
                    levels.forEach { spec ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "N${spec.levelNumber} U${spec.unitId} ${spec.title} ${spec.scaffoldLevel.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            },
                            onClick = {
                                selectedLevel = spec.levelNumber
                                levelMenuOpen = false
                            },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Duolingo3DButton(
                    text = "Abrir Nivel Ahora",
                    onClick = { onOpenLevelNow(selectedLevel) },
                    color = Color(0xFF9B7BFF),
                    modifier = Modifier.fillMaxWidth(),
                    height = 48.dp,
                    fontSize = 15,
                )
            }
        }

        if (state.message.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(state.message, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF2B70C9))
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
            Text("Listo")
        }
    }
}


