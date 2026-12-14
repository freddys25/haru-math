package com.haru.math.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruInk
import com.haru.math.ui.graphics.HaruOrange
import com.haru.math.ui.graphics.HaruYellow
import com.haru.math.ui.theme.HaruDimens
import com.haru.math.ui.theme.HaruType

/**
 * Barra superior gamificada compartida: racha, titulo, estrellas y ajustes.
 *
 * Todos los iconos accionables tienen area tactil de 48dp y descripcion
 * accesible. No contiene logica de negocio: recibe valores ya calculados.
 */
@Composable
fun TopStatusBar(
    title: String,
    streak: Int,
    stars: Int,
    showBack: Boolean,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    showStreak: Boolean = true,
) {
    Row(
        modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = HaruDimens.SpaceLg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showBack) {
            HaruIconButton(
                glyph = HaruGlyph.BACK,
                contentDescription = "Volver al mapa",
                onClick = onBack,
                containerColor = HaruBlue.copy(alpha = 0.12f),
                tint = HaruBlue,
            )
        } else if (showStreak) {
            MetricPill(
                glyph = HaruGlyph.FLAME,
                value = streak.toString(),
                description = "Racha de $streak dias",
                accent = HaruOrange,
            )
        }

        Spacer(Modifier.width(HaruDimens.SpaceSm))
        Text(
            text = title,
            color = HaruInk,
            fontSize = HaruType.Subtitle,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(HaruDimens.SpaceSm))

        MetricPill(
            glyph = HaruGlyph.STAR,
            value = stars.toString(),
            description = "Estrellas conseguidas: $stars",
            accent = HaruYellow,
        )
        Spacer(Modifier.width(HaruDimens.SpaceXs))
        HaruIconButton(
            glyph = HaruGlyph.SETTINGS,
            contentDescription = "Abrir ajustes parentales",
            onClick = onSettings,
            containerColor = HaruBlue.copy(alpha = 0.12f),
            tint = HaruBlue,
        )
    }
}

@Composable
private fun MetricPill(
    glyph: HaruGlyph,
    value: String,
    description: String,
    accent: Color,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White)
            .border(2.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HaruIcon(glyph, accent, Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text = value,
            color = HaruInk,
            fontSize = HaruType.Label,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}
