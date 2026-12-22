package com.haru.math.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haru.math.ui.avatar.AvatarEmotion
import com.haru.math.ui.avatar.HaruAvatar25D
import com.haru.math.ui.avatar.rememberAvatarController
import com.haru.math.ui.avatar.rememberHaruAvatarAssets
import com.haru.math.ui.components.Duolingo3DButton
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruBlueShadow
import com.haru.math.ui.graphics.HaruGreen
import com.haru.math.ui.graphics.HaruOrange
import com.haru.math.ui.graphics.HaruInk
import com.haru.math.ui.graphics.HaruTextMuted
import com.haru.math.ui.layout.HaruWindowSize
import com.haru.math.ui.layout.haruWindowSize

@Composable
fun LoginScreen(
    isLoading: Boolean,
    errorMessage: String?,
    onLogin: (username: String, pin: String) -> Unit,
    onRegister: (username: String, pin: String) -> Unit,
    onOfflineMode: () -> Unit,
) {
    var username by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var isRegisterMode by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val canSubmit = !isLoading && username.isNotBlank() && pin.length >= 4
    val submit = {
        val u = username.trim()
        val p = pin.trim()
        if (u.isNotBlank() && p.length >= 4) {
            if (isRegisterMode) onRegister(u, p) else onLogin(u, p)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF4FAFF))
            .padding(horizontal = 16.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        val sizeClass = haruWindowSize(maxWidth)
        val form: @Composable () -> Unit = {
            LoginForm(
                username = username,
                pin = pin,
                isLoading = isLoading,
                isRegisterMode = isRegisterMode,
                errorMessage = errorMessage,
                onUsernameChange = { username = it },
                onPinChange = { pin = it.filter(Char::isDigit).take(12) },
                onSubmit = submit,
                onToggleMode = { isRegisterMode = !isRegisterMode; focusManager.clearFocus() },
                onOfflineMode = onOfflineMode,
                onNext = { focusManager.moveFocus(FocusDirection.Down) },
                canSubmit = canSubmit,
            )
        }

        when (sizeClass) {
            HaruWindowSize.EXPANDED -> {
                Card(
                    modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth().height(560.dp)) {
                        WelcomePanel(modifier = Modifier.weight(0.45f).fillMaxHeight())
                        Box(
                            modifier = Modifier.weight(0.55f).fillMaxHeight().padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) { form() }
                        }
                    }
                }
            }
            HaruWindowSize.MEDIUM -> {
                Card(
                    modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        HaruAvatar25D(
                            controller = rememberAvatarController(),
                            assets = rememberHaruAvatarAssets(),
                            emotion = AvatarEmotion.ANIMANDO,
                            speechRms = 0f,
                            modifier = Modifier.size(width = 84.dp, height = 84.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("Bienvenido a Haru Math", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = HaruInk, textAlign = TextAlign.Center)
                        Text("Tu aventura de matematicas te espera", fontSize = 14.sp, color = HaruTextMuted, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(20.dp))
                        form()
                    }
                }
            }
            HaruWindowSize.COMPACT -> {
                Column(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    HaruAvatar25D(
                        controller = rememberAvatarController(),
                        assets = rememberHaruAvatarAssets(),
                        emotion = AvatarEmotion.ANIMANDO,
                        speechRms = 0f,
                        modifier = Modifier.size(width = 88.dp, height = 88.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Bienvenido a Haru Math", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = HaruInk, textAlign = TextAlign.Center)
                    Text("Aprende matematicas paso a paso con Haru", fontSize = 14.sp, color = HaruTextMuted, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    ) {
                        Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) { form() }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomePanel(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.background(Color(0xFFEFF8FF)).padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.Start,
    ) {
        HaruAvatar25D(
            controller = rememberAvatarController(),
            assets = rememberHaruAvatarAssets(),
            emotion = AvatarEmotion.ANIMANDO,
            speechRms = 0f,
            modifier = Modifier.size(width = 120.dp, height = 120.dp)
        )
        Spacer(Modifier.height(20.dp))
        Text("Bienvenido a Haru Math", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, color = HaruInk)
        Spacer(Modifier.height(8.dp))
        Text("Una forma amable y divertida de aprender matematicas.", fontSize = 16.sp, color = HaruTextMuted)
        Spacer(Modifier.height(24.dp))
        BenefitRow("Progreso guardado en tu cuenta")
        BenefitRow("Clases guiadas con voz y pistas")
        BenefitRow("Niveles paso a paso para ninos")
    }
}

@Composable
private fun BenefitRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(HaruGreen))
        Spacer(Modifier.size(10.dp))
        Text(text, color = HaruInk, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun LoginForm(
    username: String,
    pin: String,
    isLoading: Boolean,
    isRegisterMode: Boolean,
    errorMessage: String?,
    onUsernameChange: (String) -> Unit,
    onPinChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onToggleMode: () -> Unit,
    onOfflineMode: () -> Unit,
    onNext: () -> Unit,
    canSubmit: Boolean,
) {
    Text(
        text = if (isRegisterMode) "Crear cuenta nueva" else "Iniciar sesion",
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        color = HaruInk,
    )
    Spacer(Modifier.height(16.dp))
    OutlinedTextField(
        value = username,
        onValueChange = onUsernameChange,
        label = { Text("Nombre de usuario") },
        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = HaruBlue) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(onNext = { onNext() }),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
    )
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(
        value = pin,
        onValueChange = onPinChange,
        label = { Text("PIN (4 a 12 digitos)") },
        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = HaruBlue) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onSubmit() }),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
    )

    if (errorMessage != null) {
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFFFF1F0)).padding(12.dp),
        ) {
            Text(text = errorMessage, color = Color(0xFFB42318), fontSize = 13.sp, textAlign = TextAlign.Start)
        }
    }

    Spacer(Modifier.height(20.dp))
    Duolingo3DButton(
        text = if (isLoading) "Cargando..." else if (isRegisterMode) "Crear cuenta" else "Entrar",
        onClick = onSubmit,
        color = if (canSubmit) HaruBlue else Color(0xFFBFD7EA),
        shadowColor = if (canSubmit) HaruBlueShadow else Color(0xFF9BB6CC),
        modifier = Modifier.fillMaxWidth(),
        height = 52.dp,
        fontSize = 17,
    )
    Spacer(Modifier.height(8.dp))
    TextButton(onClick = onToggleMode) {
        Text(
            text = if (isRegisterMode) "Ya tengo cuenta. Iniciar sesion" else "Crear cuenta nueva",
            color = HaruOrange,
            fontWeight = FontWeight.SemiBold,
        )
    }
    TextButton(onClick = onOfflineMode) {
        Text(text = "Usar sin cuenta (este dispositivo)", color = HaruTextMuted, fontSize = 13.sp)
    }
}
