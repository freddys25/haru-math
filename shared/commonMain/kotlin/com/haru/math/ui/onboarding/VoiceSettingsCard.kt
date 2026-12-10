package com.haru.math.ui.onboarding

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haru.math.domain.ports.openExternalLink
import com.haru.math.presentation.VoiceMode

/**
 * Tarjeta de configuracion de voz multiidioma/TTS.
 * Portada a Compose Multiplatform (Material3).
 */
@Composable
fun VoiceSettingsCard(
    mode: VoiceMode,
    apiKey: String,
    voiceId: String,
    voiceOptions: List<String>,
    voicesLoading: Boolean,
    testing: Boolean,
    onModeChange: (VoiceMode) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onVoiceIdChange: (String) -> Unit,
    onLoadVoices: () -> Unit,
    onSave: () -> Unit,
    onTest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                "Voz de Haru (Opciones de TTS)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Elige la voz del tutor. La voz del sistema funciona offline; la voz neuronal requiere clave de ElevenLabs.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF666666),
            )
            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = mode == VoiceMode.SYSTEM,
                    onClick = { onModeChange(VoiceMode.SYSTEM) },
                )
                Text(
                    "Voz del sistema (Offline / Nativa)",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = mode == VoiceMode.ELEVEN_LABS,
                    onClick = { onModeChange(VoiceMode.ELEVEN_LABS) },
                )
                Text(
                    "Voz Neuronal (ElevenLabs)",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

            if (mode == VoiceMode.ELEVEN_LABS) {
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = {
                    openExternalLink("https://elevenlabs.io/app/settings/api-keys")
                }) {
                    Text("Obtener clave de ElevenLabs")
                }
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = onApiKeyChange,
                    label = { Text("Clave de API de ElevenLabs") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = voiceId,
                        onValueChange = onVoiceIdChange,
                        label = { Text("ID de Voz (Voice ID)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onLoadVoices,
                        enabled = apiKey.isNotBlank() && !voicesLoading,
                        modifier = Modifier.padding(start = 8.dp),
                    ) {
                        Text(if (voicesLoading) "..." else "Buscar")
                    }
                }

                if (voiceOptions.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Box {
                        Button(
                            onClick = { expanded = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Seleccionar voz de la lista")
                        }
                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                        ) {
                            voiceOptions.forEach { voice ->
                                DropdownMenuItem(
                                    text = { Text(voice) },
                                    onClick = {
                                        val idPart = voice.substringAfter("(").substringBefore(")")
                                        if (idPart.isNotBlank()) {
                                            onVoiceIdChange(idPart)
                                        }
                                        expanded = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onSave,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Guardar Voz")
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onTest,
                    enabled = !testing,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp),
                ) {
                    Text(if (testing) "Probando..." else "Probar Voz")
                }
            }
        }
    }
}
