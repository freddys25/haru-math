package com.haru.math.ui.onboarding

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.haru.math.data.store.DataStorePreferenceSerializer
import com.haru.math.data.store.DataStores
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.HaruPromptBuilder
import com.haru.math.state.OnboardingViewModel
import com.haru.math.ui.components.VoiceSettingsCard
import kotlin.random.Random

/**
 * Onboarding infantil: nombre + edad, sin configuración técnica visible.
 * Los datos se guardan en DataStore y se usan para personalizar las frases
 * de Haru en los 50 niveles ("¡Excelente, [Nombre]!").
 */
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    onComplete: () -> Unit,
) {
    val state = viewModel.state
    val context = LocalContext.current

    // Estado local para nombre y edad
    var nombre by remember { mutableStateOf("") }
    var edadSeleccionada by remember { mutableStateOf<Int?>(null) }

    // Tarjetas de edad (4, 5, 6, 7, 8+)
    val edadOpciones = mutableListOf(
        Pair(4, "4 años"),
        Pair(5, "5 años"),
        Pair(6, "6 años"),
        Pair(7, "7 años"),
        Pair(8, "8+ años")
    )

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Saludo inicial de Haru (voz femenina)
        HaruMascot()
        Spacer(Modifier.height(24.dp))

        // Tarjeta de nombre
        Card(
            shape = RoundedCornerShape(20.dp),
            elevation = 2.dp,
            backgroundColor = Color.White,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    "¡Hola! Soy Haru, tu compañera de aprendizaje.",
                    style = MaterialTheme.typography.h5,
                    color = Color(0xFF333333),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text("Tu nombre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Name),
                    visualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Haru te recordará tu nombre en cada nivel.",
                    style = MaterialTheme.typography.body2,
                    color = Color(0xFF666666),
                    textAlign = Center,
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        // Tarjeta de edad
        Card(
            shape = RoundedCornerShape(20.dp),
            elevation = 2.dp,
            backgroundColor = Color.White,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    "¿Cuántos años tienes?",
                    style = MaterialTheme.typography.h5,
                    color = Color(0xFF333333),
                    textAlign = Center,
                )
                Spacer(Modifier.height(12.dp))
                // Grid de tarjetas de edad táctiles
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalAlignment(Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.Center,
                    horizontalArrangement = Arrangement.spread,
                ) {
                    for ((edad, label) in edadOpciones) {
                        FilterChip(
                            selected = edadSeleccionada == edad,
                            onSelected = {
                                edadSeleccionada = edad
                                // Efecto de voz al seleccionar edad
                                val emotion = when (edad) {
                                    4, 5 -> HaruEmotion.ANIMO_CURIOSO
                                    6, 7 -> HaruEmotion.EMPATIA_SUAVE
                                    else -> HaruEmotion.EUFORIA
                                }
                                viewModel.onEdadSeleccionada(edad)
                            },
                            label = Text(label),
                            chipBorder = ChipBorder.AllSides,
                            backgroundColor = if (edadSeleccionada == edad) {
                                Color(0xFF4A90E2)
                            } else {
                                Color.White
                            },
                            textColor = if (edadSeleccionada == edad) {
                                Color.White
                            } else {
                                Color(0xFF333333)
                            },
                            selectedIcon = {
                                Icon(
                                    imageVector = androidx.compose.material.icons.filled.Check,
                                    contentDescription = null,
                                    tint = Color.White
                                )
                            }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Haru adaptará su tono y vocabularo para ti.",
                    style = MaterialTheme.typography.body2,
                    color = Color(0xFF666666),
                    textAlign = Center,
                )
            }
        }

        Spacer(Modifier.height(32.dp))

        // Botón completar onboarding
        Button(
            onClick = {
                // Guardar nombre y edad en DataStore
                viewModel.onNombreYEdadGuardados(nombre, edadSeleccionada)
                onComplete()
            },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            enabled = edadSeleccionada != null,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.backgroundColor(
                defaultColor = Color(0xFF4A90E2),
                pressedColor = Color(0xFF357ABD),
            ),
        ) {
            Text(
                "Empezar a aprender",
                style = MaterialTheme.typography.h5,
                color = Color.White,
                textAlign = Center,
            )
        }
    }
}

/** Tarjeta del mascota Haru en onboarding (versión simplificada). */
@Composable
fun HaruMascot() {
    Canvas(Modifier.size(120.dp)) {
        drawCircle(Color(0xFFFFC800), radius = 48.dp.toPx(), center = Offset(size.width / 2, size.height / 2))
        drawCircle(Color.White, radius = 10.dp.toPx(), center = Offset(size.width / 2 - 20.dp.toPx(), size.height / 2 - 10.dp.toPx()))
        drawCircle(Color.White, radius = 10.dp.toPx(), center = Offset(size.width / 2 + 20.dp.toPx(), size.height / 2 - 10.dp.toPx()))
        drawCircle(Color(0xFF2B70C9), radius = 6.dp.toPx(), center = Offset(size.width / 2 - 20.dp.toPx(), size.height / 2 - 10.dp.toPx()))
        drawCircle(Color(0xFF2B70C9), radius = 6.dp.toPx(), center = Offset(size.width / 2 + 20.dp.toPx(), size.height / 2 - 10.dp.toPx()))
    }
}