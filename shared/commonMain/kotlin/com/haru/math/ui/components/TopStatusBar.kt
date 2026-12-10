package com.haru.math.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import com.haru.math.ui.components.Duolingo3DButton
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruCard
import com.haru.math.ui.graphics.drawFlame
import com.haru.math.ui.graphics.drawStar

/** Barra superior gamificada: racha, estrellas, regreso y ajustes protegidos. */
@Composable
fun TopStatusBar(
    title: String,
    streak: Int,
    stars: Int,
    showBack: Boolean,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showBack) {
            RoundIcon(
                tint = HaruBlue,
                onClick = onBack,
                glyph = { center, radius ->
                    drawPath(
                        Path().apply {
                            moveTo(center.x + radius * 0.35f, center.y - radius * 0.6f)
                            lineTo(center.x - radius * 0.45f, center.y)
                            lineTo(center.x + radius * 0.35f, center.y + radius * 0.6f)
                        },
                        Color.White,
                        style = Stroke(radius * 0.26f),
                    )
                },
            )
        } else {
            Canvas(Modifier.size(38.dp)) {
                drawFlame(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.42f)
            }
            Spacer(Modifier.width(4.dp))
            Text(streak.toString(), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Color(0xFF555555))
        }

        Spacer(Modifier.width(12.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = Color(0xFF333333),
            modifier = Modifier.weight(1f),
        )

        Canvas(Modifier.size(30.dp)) {
            drawStar(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.42f, Color(0xFFFFC800))
        }
        Spacer(Modifier.width(4.dp))
        Text(stars.toString(), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Color(0xFF555555))
        Spacer(Modifier.width(10.dp))

        RoundIcon(
            tint = HaruBlue,
            onClick = onSettings,
            glyph = { center, radius ->
                drawCircle(Color.White, radius * 0.95f, center, alpha = 0.95f)
                drawCircle(HaruBlue, radius * 0.38f, center)
                repeat(6) { index ->
                    val angle = index * kotlin.math.PI.toFloat() / 3f
                    val x = center.x + kotlin.math.cos(angle) * radius * 0.72f
                    val y = center.y + kotlin.math.sin(angle) * radius * 0.72f
                    drawLine(
                        Color.White,
                        Offset(center.x + kotlin.math.cos(angle) * radius * 0.38f, center.y + kotlin.math.sin(angle) * radius * 0.38f),
                        Offset(x, y),
                        radius * 0.18f,
                    )
                }
            },
        )
    }
}

@Composable
private fun RoundIcon(
    tint: Color,
    onClick: () -> Unit,
    glyph: androidx.compose.ui.graphics.drawscope.DrawScope.(Offset, Float) -> Unit,
) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(tint)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(24.dp)) {
            glyph(Offset(size.width / 2f, size.height / 2f), size.minDimension / 2f)
        }
    }
}
