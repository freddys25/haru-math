package com.haru.avatar

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun AvatarTestSandboxScreen(
    assets: HaruAvatarAssetSet,
    modifier: Modifier = Modifier,
) {
    val controller = remember { AIAvatarController() }
    var isSimulatingSpeech by remember { mutableStateOf(false) }

    // Simulador de onda de voz TTS para probar Lip-Sync sin necesitar API key.
    LaunchedEffect(isSimulatingSpeech) {
        if (!isSimulatingSpeech) {
            controller.setSpeakingAmplitude(0f)
            return@LaunchedEffect
        }
        var t = 0f
        while (isSimulatingSpeech) {
            val syllableEnvelope = (sin(t * 9f) * 0.5f + 0.5f) * (sin(t * 2.3f) * 0.4f + 0.6f)
            val jitter = Random.nextFloat() * 0.15f
            controller.setSpeakingAmplitude((syllableEnvelope + jitter).coerceIn(0f, 1f))
            t += 0.03f
            delay(30L)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF1A1C24))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Sandbox de Articulación 2.5D — Profe Haru",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
        )
        Text(
            text = "Arrastra el dedo sobre el área para probar seguimiento de mirada",
            style = MaterialTheme.typography.bodySmall,
            color = Color.LightGray,
        )

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF252834), shape = MaterialTheme.shapes.medium)
                .pointerInput(Unit) {
                    detectDragGestures(onDragEnd = { controller.lookAt(0f, 0f) }) { change, _ ->
                        change.consume()
                        val normX = ((change.position.x / size.width) * 2f - 1f)
                        val normY = ((change.position.y / size.height) * 2f - 1f)
                        controller.lookAt(normX, normY)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            HaruAvatar25D(
                controller = controller,
                assets = assets,
                modifier = Modifier.size(300.dp, 400.dp),
                onAvatarTapped = { controller.setEmotion(AvatarEmotion.SURPRISED) },
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AvatarEmotion.entries.forEach { emo ->
                FilterChip(
                    selected = controller.emotion == emo,
                    onClick = { controller.setEmotion(emo) },
                    label = { Text(emo.name.take(5)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            androidx.compose.material3.Button(onClick = { controller.triggerEnergeticGesture(EnergeticGesture.POINT_BOARD) }) { Text("Señalar") }
            androidx.compose.material3.Button(onClick = { controller.triggerEnergeticGesture(EnergeticGesture.CELEBRATE) }) { Text("Celebrar") }
            androidx.compose.material3.Button(onClick = { controller.triggerEnergeticGesture(EnergeticGesture.WAVE) }) { Text("Saludar") }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Simular Voz (Lip-Sync RMS)", color = Color.White)
            Switch(checked = isSimulatingSpeech, onCheckedChange = { isSimulatingSpeech = it })
        }
    }
}
