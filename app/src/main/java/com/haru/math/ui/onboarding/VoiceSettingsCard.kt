package com.haru.math.ui.onboarding

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Button
import androidx.compose.material.Card
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.RadioButton
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.haru.math.data.voice.ElevenLabsVoiceOption
import com.haru.math.data.voice.VoiceMode

/** Tarjeta parental compartida por onboarding y ajustes protegidos por PIN. */
@Composable
fun VoiceSettingsCard(
    mode: VoiceMode,
    apiKey: String,
    voiceId: String,
    voiceOptions: List<ElevenLabsVoiceOption> = emptyList(),
    voicesLoading: Boolean = false,
    testing: Boolean = false,
    onModeChange: (VoiceMode) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onVoiceIdChange: (String) -> Unit,
    onLoadVoices: () -> Unit,
    onSave: () -> Unit,
    onTest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var apiKeyFocused by remember { mutableStateOf(false) }
    var voiceIdFocused by remember { mutableStateOf(false) }
    var revealKey by remember { mutableStateOf(false) }
    var voicesExpanded by remember { mutableStateOf(false) }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        elevation = 2.dp,
        backgroundColor = Color.White,
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Voz de Haru (Opcional)", style = MaterialTheme.typography.h6)
            Spacer(Modifier.height(4.dp))
            Text(
                "Elige cómo quiere escuchar a Haru. Sin configurar nada, usamos la voz de tu dispositivo.",
                style = MaterialTheme.typography.body2,
                color = Color(0xFF666666),
            )
            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = mode == VoiceMode.SYSTEM,
                    onClick = { onModeChange(VoiceMode.SYSTEM) },
                )
                Text("Voz del Sistema (Gratis)")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = mode == VoiceMode.ELEVEN_LABS,
                    onClick = { onModeChange(VoiceMode.ELEVEN_LABS) },
                )
                Text("Voz Neuronal ElevenLabs")
            }

            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://elevenlabs.io/app/settings/api-keys")),
                    )
                },
            ) {
                Text("Abrir elevenlabs.io/app/settings/api-keys")
            }

            OutlinedTextField(
                value = apiKey,
                onValueChange = onApiKeyChange,
                label = { Text("API Key de ElevenLabs (xi-api-key)") },
                singleLine = true,
                visualTransformation = if (revealKey) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    TextButton(onClick = { revealKey = !revealKey }) {
                        Text(if (revealKey) "Ocultar" else "Mostrar")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focus ->
                        if (focus.isFocused) apiKeyFocused = true
                        else if (apiKeyFocused) {
                            apiKeyFocused = false
                            onSave()
                        }
                    },
            )
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = voiceId,
                    onValueChange = onVoiceIdChange,
                    label = { Text("Voice ID de ElevenLabs") },
                    singleLine = true,
                    isError = voiceId.length > 40,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focus ->
                            if (focus.isFocused) voiceIdFocused = true
                            else if (voiceIdFocused) {
                                voiceIdFocused = false
                                onSave()
                            }
                        },
                )
                DropdownMenu(
                    expanded = voicesExpanded && voiceOptions.isNotEmpty(),
                    onDismissRequest = { voicesExpanded = false },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    voiceOptions.forEach { option ->
                        DropdownMenuItem(
                            onClick = {
                                onVoiceIdChange(option.id)
                                voicesExpanded = false
                                onSave()
                            },
                        ) {
                            Text("${option.name} · ${option.id}")
                        }
                    }
                }
            }
            TextButton(
                onClick = {
                    onLoadVoices()
                    voicesExpanded = true
                },
                enabled = !voicesLoading,
            ) {
                Text(if (voicesLoading) "Buscando voces…" else "Obtener mis voces")
            }
            Text(
                "Pega un Voice ID de tu biblioteca o elige una de la lista. Las voces femeninas aparecen primero.",
                style = MaterialTheme.typography.caption,
                color = Color(0xFF666666),
            )
            if (voiceId.length > 40) {
                Text(
                    "Eso parece una API Key, no un Voice ID. Pega el ID de una voz de tu biblioteca.",
                    style = MaterialTheme.typography.caption,
                    color = Color(0xFFD32F2F),
                )
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    onSave()
                    onTest()
                },
                enabled = !testing,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(if (testing) "Hablando…" else "Guardar y Probar")
            }
        }
    }
}
