package com.haru.math.ui.components.board

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haru.math.presentation.BoardTheme
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruGreen
import com.haru.math.ui.graphics.HaruInk
import com.haru.math.ui.graphics.HaruYellow
import com.haru.math.ui.theme.HaruDimens
import com.haru.math.ui.theme.HaruType

private val ObjectTileSize = 64.dp
private val ObjectTileShape = RoundedCornerShape(16.dp)

/** Tablero de conteo: cada objeto es un objetivo tactil grande e independiente. */
@Composable
fun ObjectsCountBoard(
    objectCount: Int,
    countedIndices: Set<Int>,
    theme: BoardTheme,
    highlightIndices: Set<Int>,
    instruction: String,
    onObjectTapped: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = theme.colors()
    val safeCount = objectCount.coerceIn(0, 20)
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(HaruDimens.CardRadius),
        colors = CardDefaults.cardColors(containerColor = Color.White),
    ) {
        Column(
            modifier = Modifier.padding(HaruDimens.SpaceLg),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = instruction.ifBlank { "Toca cada objeto para contar" },
                style = MaterialTheme.typography.bodyMedium,
                fontSize = HaruType.Body,
                textAlign = TextAlign.Center,
                color = HaruInk,
            )
            Spacer(Modifier.height(HaruDimens.SpaceMd))
            Text(
                text = "Objetos del reto: $safeCount",
                style = MaterialTheme.typography.labelMedium,
                color = HaruInk,
            )
            Spacer(Modifier.height(HaruDimens.SpaceSm))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(HaruDimens.SpaceSm),
            ) {
                (0 until safeCount).chunked(4).forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(HaruDimens.SpaceSm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        row.forEach { index ->
                            CountableObjectTile(
                                index = index,
                                label = theme.objectLabel(),
                                counted = index in countedIndices,
                                highlighted = index in highlightIndices,
                                colors = colors,
                                onObjectTapped = onObjectTapped,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(HaruDimens.SpaceSm))
            Text(
                text = "Contados: ${countedIndices.size} de $safeCount",
                style = MaterialTheme.typography.labelMedium,
                color = HaruInk,
            )
        }
    }
}

@Composable
private fun CountableObjectTile(
    index: Int,
    label: String,
    counted: Boolean,
    highlighted: Boolean,
    colors: BoardColors,
    onObjectTapped: (Int) -> Unit,
) {
    val background = when {
        counted -> colors.primary
        highlighted -> colors.accent
        else -> Color(0xFFF1F3F5)
    }
    val borderColor = when {
        counted -> HaruInk
        highlighted -> colors.primary
        else -> Color(0xFFB8C0C8)
    }
    val contentColor = if (counted) Color.White else HaruInk
    Box(
        modifier = Modifier
            .size(ObjectTileSize)
            .clip(ObjectTileShape)
            .background(background, ObjectTileShape)
            .border(2.dp, borderColor, ObjectTileShape)
            .clickable(role = Role.Button) { onObjectTapped(index) }
            .semantics { contentDescription = "$label ${index + 1}" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = (index + 1).toString(),
            color = contentColor,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

private data class BoardColors(val primary: Color, val accent: Color)

@Composable
private fun BoardTheme.colors(): BoardColors = when (this) {
    BoardTheme.APPLES -> BoardColors(HaruGreen, HaruYellow)
    BoardTheme.STARS -> BoardColors(HaruYellow, HaruBlue)
    BoardTheme.MANGOS -> BoardColors(HaruYellow, HaruGreen)
}

private fun BoardTheme.objectLabel(): String = when (this) {
    BoardTheme.APPLES -> "Manzana"
    BoardTheme.STARS -> "Estrella"
    BoardTheme.MANGOS -> "Mango"
}
