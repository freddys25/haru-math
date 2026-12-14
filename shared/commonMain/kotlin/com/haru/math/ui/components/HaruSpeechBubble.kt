package com.haru.math.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruFaceMood
import com.haru.math.ui.graphics.HaruInk
import com.haru.math.ui.graphics.HaruTextMuted
import com.haru.math.ui.theme.HaruDimens
import com.haru.math.ui.theme.HaruType

/**
 * Burbuja de dialogo de Haru para consignas y pistas socraticas. El icono de
 * altavoz opcional siempre respeta el area tactil minima.
 */
@Composable
fun HaruSpeechBubble(
    text: String,
    modifier: Modifier = Modifier,
    title: String = "Haru te acompana",
    mood: HaruFaceMood = HaruFaceMood.CURIOUS,
    onSpeak: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(HaruDimens.CardRadius)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White)
            .border(2.dp, HaruBlue.copy(alpha = 0.22f), shape)
            .padding(HaruDimens.SpaceLg),
        verticalAlignment = Alignment.Top,
    ) {
        HaruAvatarBubble(
            size = HaruDimens.AvatarSmall,
            mood = mood,
            description = "Haru",
        )
        Spacer(Modifier.width(HaruDimens.SpaceMd))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = HaruBlue,
                fontSize = HaruType.Caption,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = text,
                color = HaruInk,
                fontSize = HaruType.Body,
                modifier = Modifier.padding(top = HaruDimens.SpaceXs),
            )
            if (text.isBlank()) {
                Text(
                    text = "Escucha la consigna y cuentame que ves.",
                    color = HaruTextMuted,
                    fontSize = HaruType.Caption,
                )
            }
        }
        if (onSpeak != null) {
            HaruIconButton(
                glyph = HaruGlyph.SPEAKER,
                contentDescription = "Escuchar a Haru",
                onClick = onSpeak,
                tint = HaruBlue,
            )
        }
    }
}
