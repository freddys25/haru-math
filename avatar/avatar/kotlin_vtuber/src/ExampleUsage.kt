package com.haru.avatar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

// Reemplaza com.your.app.R por el R de tu aplicación.
/*
import com.your.app.R

@Composable
fun HaruAvatarScreen() {
    val controller = remember { HaruAvatarController() }
    val lipSync = remember { LipSyncProcessor() }

    // Ejemplo: la IA/envía actualizaciones de estado.
    LaunchedEffect(Unit) {
        while (true) {
            // Aquí conectarías TTS/audio real -> mouthOpen
            // val mouth = lipSync.processPcm16Buffer(buffer, bytesRead)
            // controller.setMouthOpen(mouth)
            controller.apply(headYaw = 4f, headPitch = -1f, armRaise = 0.2f)
            delay(16)
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
        HaruAvatar(
            painters = HaruAvatarPainters(
                cuerpoBase = painterResource(R.drawable.cuerpo_base),
                cabelloTrasero = painterResource(R.drawable.cabello_trasero),
                cabezaRostro = painterResource(R.drawable.cabeza_rostro),
                cabelloFrontal = painterResource(R.drawable.cabello_frontal),
                brazoVarita = painterResource(R.drawable.brazo_varita),
                bocaAbierta = painterResource(R.drawable.boca_abierta),
                ojosCerrados = painterResource(R.drawable.ojos_cerrados),
            ),
            controller = controller,
            modifier = Modifier.size(width = 320.dp, height = 180.dp).padding(16.dp),
            autoBlink = true,
            autoBreath = true,
        )
    }
}
*/
