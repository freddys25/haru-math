package com.haru.math.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haru.math.ui.components.Duolingo3DButton
import com.haru.math.ui.graphics.HaruBackground
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruBlueSoft
import com.haru.math.ui.graphics.HaruCard
import com.haru.math.ui.graphics.HaruCoral
import com.haru.math.ui.graphics.HaruGreen
import com.haru.math.ui.graphics.HaruGreenSoft
import com.haru.math.ui.graphics.HaruInk
import com.haru.math.ui.graphics.HaruOrange
import com.haru.math.ui.graphics.HaruTextMuted
import com.haru.math.ui.theme.HaruDimens

@Composable
fun LoginScreen(
    onRegister: (username: String, pin: String) -> Unit,
    onLogin: (username: String, pin: String) -> Unit,
    onSkipOffline: () -> Unit,
    onToggleMode: () -> Unit = {},
    isLoading: Boolean = false,
    errorMessage: String? = null,
    isRegisterMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var username by rememberSaveable { mutableStateOf("") }
    var pin by rememberSaveable { mutableStateOf("") }

    val trimmedUsername = username.trim()
    val pinIsValid = pin.length in 4..12 && pin.all { it.isDigit() }
    val canSubmit = !isLoading && trimmedUsername.isNotEmpty() && pinIsValid

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(HaruBackground),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = HaruDimens.LessonMaxWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = HaruDimens.ScreenHorizontal, vertical = HaruDimens.Space2Xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MascotBadge()

            Spacer(Modifier.height(HaruDimens.SpaceLg))

            Text(
                text = "Bienvenido a Haru Math",
                color = HaruInk,
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(HaruDimens.SpaceSm))

            Text(
                text = "Entra para guardar tu progreso",
                color = HaruTextMuted,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(HaruDimens.Space2Xl))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(HaruDimens.CardRadiusLarge),
                colors = CardDefaults.cardColors(containerColor = HaruCard),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(HaruDimens.SpaceXl),
                    verticalArrangement = Arrangement.spacedBy(HaruDimens.SpaceMd),
                ) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it.take(24) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !isLoading,
                        label = { Text("Nombre de usuario") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = HaruBlue,
                            )
                        },
                        shape = RoundedCornerShape(HaruDimens.KeyRadius),
                        colors = loginFieldColors(),
                    )

                    OutlinedTextField(
                        value = pin,
                        onValueChange = { input ->
                            pin = input.filter { it.isDigit() }.take(12)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !isLoading,
                        label = { Text("PIN (4 a 12 digitos)") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = HaruGreen,
                            )
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RoundedCornerShape(HaruDimens.KeyRadius),
                        colors = loginFieldColors(),
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage,
                            color = HaruCoral,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Spacer(Modifier.height(HaruDimens.SpaceSm))

                    Duolingo3DButton(
                        text = if (isLoading) "Procesando..." else if (isRegisterMode) "Crear cuenta" else "Entrar",
                        onClick = {
                            if (isRegisterMode) {
                                onRegister(trimmedUsername, pin)
                            } else {
                                onLogin(trimmedUsername, pin)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        color = HaruGreen,
                        enabled = canSubmit,
                        fontSize = 20,
                        height = 56.dp,
                        qaLabel = if (isRegisterMode) "register_submit" else "login_submit",
                    )

                    TextButton(
                        onClick = { onToggleMode() },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(HaruDimens.TouchTarget),
                    ) {
                        Text(
                            text = if (isRegisterMode) "Ya tengo cuenta - Iniciar sesion" else "Crear cuenta nueva",
                            color = HaruBlue,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Spacer(Modifier.height(HaruDimens.SpaceLg))

            Text(
                text = "Tu PIN solo se usa para entrar a tu cuenta.",
                color = HaruTextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = HaruDimens.SpaceMd),
            )
        }
    }
}

@Composable
private fun MascotBadge() {
    Box(
        modifier = Modifier
            .size(120.dp)
            .clip(CircleShape)
            .background(HaruGreenSoft),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(CircleShape)
                .background(HaruBlueSoft),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EarDot(color = HaruOrange)
                    Spacer(Modifier.size(18.dp))
                    EarDot(color = HaruOrange)
                }
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(HaruOrange),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        EyeDot()
                        EyeDot()
                    }
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .size(width = 28.dp, height = 10.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White),
                )
            }
        }
    }
}

@Composable
private fun EarDot(color: Color) {
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
private fun EyeDot() {
    Box(
        modifier = Modifier
            .size(7.dp)
            .clip(CircleShape)
            .background(HaruInk),
    )
}

@Composable
private fun loginFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = HaruBlue,
    unfocusedBorderColor = HaruBlue.copy(alpha = 0.35f),
    focusedLabelColor = HaruBlue,
    unfocusedLabelColor = HaruTextMuted,
    focusedLeadingIconColor = HaruBlue,
    unfocusedLeadingIconColor = HaruBlue,
    cursorColor = HaruBlue,
    focusedTextColor = HaruInk,
    unfocusedTextColor = HaruInk,
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White,
    disabledContainerColor = Color.White,
)
