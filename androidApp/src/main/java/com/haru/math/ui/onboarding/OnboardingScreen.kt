package com.haru.math.ui.onboarding

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Card
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haru.math.ui.graphics.HaruBackground
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruCoral
import com.haru.math.ui.graphics.HaruDeepBlue
import com.haru.math.ui.graphics.HaruGreen
import com.haru.math.ui.graphics.HaruYellow
import com.haru.math.presentation.ConnectionStatus
import com.haru.math.presentation.VoiceMode
import com.haru.math.state.OnboardingViewModel
import com.haru.math.ui.components.Duolingo3DButton

/**
 * Pantalla de bienvenida y configuracion inicial.
 * Combina datos opcionales del menor (nombre y edad) con la configuracion parental
 * (clave Gemini, voz opcional con fallback nativo y PIN de 4 digitos).
 */
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    onComplete: () -> Unit,
) {
    val state = viewModel.state
    val context = LocalContext.current
    var nombre by remember(state.nombre) { mutableStateOf(state.nombre) }
    var edadSeleccionada by remember(state.edad) { mutableStateOf(state.edad) }
    var revealGemini by remember { mutableStateOf(false) }

    val edadOpciones = listOf(
        4 to "4 anos",
        5 to "5 anos",
        6 to "6 anos",
        7 to "7 anos",
        8 to "8+ anos",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HaruBackground)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HaruMascot()
        Spacer(Modifier.height(12.dp))
        Text(
            "Hola, soy Haru",
            style = MaterialTheme.typography.h4,
            color = HaruDeepBlue,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Para despertar a Haru con voz y pistas personalizadas puedes pedir ayuda a un adulto, o empezar ahora mismo sin conexion.",
            style = MaterialTheme.typography.body2,
            color = Color(0xFF555555),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))

        Card(
            shape = RoundedCornerShape(20.dp),
            elevation = 2.dp,
            backgroundColor = Color.White,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Sobre quien aprende", style = MaterialTheme.typography.h6)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text("Nombre (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                )
                Spacer(Modifier.height(12.dp))
                Text("Edad (opcional)", style = MaterialTheme.typography.body2, color = Color(0xFF666666))
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    edadOpciones.forEach { (edad, label) ->
                        val selected = edadSeleccionada == edad
                        if (selected) {
                            Button(
                                onClick = {
                                    edadSeleccionada = edad
                                    viewModel.onEdadSeleccionada(edad)
                                },
                                colors = ButtonDefaults.buttonColors(backgroundColor = HaruBlue),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Text(label, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    edadSeleccionada = edad
                                    viewModel.onEdadSeleccionada(edad)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Text(label, color = Color(0xFF333333))
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Card(
            shape = RoundedCornerShape(20.dp),
            elevation = 2.dp,
            backgroundColor = Color.White,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Conexion con Haru (Gemini, opcional)", style = MaterialTheme.typography.h6)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Paso 1: abre Google AI Studio. Paso 2: crea una clave. Paso 3: pegala aqui.",
                    style = MaterialTheme.typography.body2,
                    color = Color(0xFF666666),
                )
                TextButton(onClick = {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/app/apikey")),
                    )
                }) {
                    Text("Obtener API Key de Gemini")
                }
                OutlinedTextField(
                    value = state.geminiKey,
                    onValueChange = viewModel::onGeminiKey,
                    label = { Text("API Key de Gemini") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = if (revealGemini) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        TextButton(onClick = { revealGemini = !revealGemini }) {
                            Text(if (revealGemini) "Ocultar" else "Mostrar")
                        }
                    },
                )
                Spacer(Modifier.height(10.dp))
                Duolingo3DButton(
                    text = if (state.status == ConnectionStatus.VALIDATING) "Conectando..." else "Probar Conexion con Haru",
                    onClick = {
                        viewModel.saveGeminiSettings()
                        viewModel.testConnection()
                    },
                    enabled = state.status != ConnectionStatus.VALIDATING,
                    color = HaruBlue,
                    modifier = Modifier.fillMaxWidth(),
                    height = 48.dp,
                    fontSize = 15,
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        VoiceSettingsCard(
            mode = state.voiceMode,
            apiKey = state.elevenLabsKey,
            voiceId = state.elevenLabsVoiceId,
            voiceOptions = state.voiceOptions,
            voicesLoading = state.voicesLoading,
            testing = state.voiceTesting,
            onModeChange = viewModel::onVoiceMode,
            onApiKeyChange = viewModel::onElevenLabsKey,
            onVoiceIdChange = viewModel::onVoiceId,
            onLoadVoices = viewModel::loadVoices,
            onSave = viewModel::saveVoiceSettings,
            onTest = viewModel::testVoice,
        )

        Spacer(Modifier.height(14.dp))
        Card(
            shape = RoundedCornerShape(20.dp),
            elevation = 2.dp,
            backgroundColor = Color.White,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("PIN parental (opcional)", style = MaterialTheme.typography.h6)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = state.pin,
                    onValueChange = viewModel::onPin,
                    label = { Text("PIN de 4 digitos") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = viewModel::savePin,
                    enabled = state.pin.length == 4,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Guardar PIN")
                }
            }
        }

        if (state.message.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = state.message,
                style = MaterialTheme.typography.body2,
                color = if (state.status == ConnectionStatus.ERROR) HaruCoral else HaruDeepBlue,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.height(18.dp))
        Duolingo3DButton(
            text = "Empezar a aprender",
            onClick = {
                viewModel.completeOnboarding(nombre = nombre, edad = edadSeleccionada)
                onComplete()
            },
            color = HaruGreen,
            modifier = Modifier.fillMaxWidth(),
            height = 54.dp,
            fontSize = 18,
        )
        Spacer(Modifier.height(24.dp))
    }
}

/** Avatar procedural simplificado para la cabecera del onboarding. */
@Composable
fun HaruMascot() {
    Canvas(Modifier.size(110.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        drawCircle(HaruYellow, radius = 44.dp.toPx(), center = Offset(cx, cy))
        drawCircle(Color.White, radius = 9.dp.toPx(), center = Offset(cx - 16.dp.toPx(), cy - 8.dp.toPx()))
        drawCircle(Color.White, radius = 9.dp.toPx(), center = Offset(cx + 16.dp.toPx(), cy - 8.dp.toPx()))
        drawCircle(HaruDeepBlue, radius = 5.dp.toPx(), center = Offset(cx - 16.dp.toPx(), cy - 8.dp.toPx()))
        drawCircle(HaruDeepBlue, radius = 5.dp.toPx(), center = Offset(cx + 16.dp.toPx(), cy - 8.dp.toPx()))
    }
}
