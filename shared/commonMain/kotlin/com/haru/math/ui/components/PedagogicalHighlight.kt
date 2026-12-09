package com.haru.math.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haru.math.domain.tutor.TutorUiAction

/**
 * Componentes visuales pedagógicos para renderizar las acciones UI solicitadas
 * por el tutor socrático (resaltar objetos, recta numérica, descomposición).
 */

@Composable
fun PedagogicalHighlightView(
    action: TutorUiAction,
    modifier: Modifier = Modifier,
) {
    when (action) {
        TutorUiAction.RESALTAR_OBJETOS -> PulsingObjectHighlight(modifier = modifier)
        TutorUiAction.MOSTRAR_RECTA_NUMERICA -> NumberLineHelper(modifier = modifier)
        TutorUiAction.DESCOMPONER_NUMERO -> NumberDecompositionHelper(modifier = modifier)
        else -> Box(modifier = modifier)
    }
}

@Composable
fun PulsingObjectHighlight(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(600),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scale",
    )

    Box(
        modifier = modifier
            .scale(scale)
            .border(3.dp, Color(0xFFFFC800), RoundedCornerShape(16.dp))
            .background(Color(0xFFFFC800).copy(alpha = 0.15f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Atencion aqui",
            color = Color(0xFF2B70C9),
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
fun NumberLineHelper(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(Color(0xFFF7F9FA), RoundedCornerShape(12.dp))
            .border(2.dp, Color(0xFF1CB0F6), RoundedCornerShape(12.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Recta Numerica",
            fontWeight = FontWeight.Bold,
            color = Color(0xFF2B70C9),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            listOf(0, 5, 10, 15, 20).forEach { num ->
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(Color(0xFFE5E5E5), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = num.toString(), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun NumberDecompositionHelper(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(Color(0xFFF7F9FA), RoundedCornerShape(12.dp))
            .border(2.dp, Color(0xFF58CC02), RoundedCornerShape(12.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Descomposicion (Decenas y Unidades)",
            fontWeight = FontWeight.Bold,
            color = Color(0xFF58CC02),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "Decenas", fontWeight = FontWeight.SemiBold)
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(Color(0xFFCE82FF).copy(alpha = 0.3f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = "D", fontWeight = FontWeight.Bold)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "Unidades", fontWeight = FontWeight.SemiBold)
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(Color(0xFF1CB0F6).copy(alpha = 0.3f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = "U", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}