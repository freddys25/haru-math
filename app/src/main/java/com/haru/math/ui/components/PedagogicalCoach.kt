package com.haru.math.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Card
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Tarjeta pedagogica que muestra el titulo del nivel,
 * el texto del avatar y la instruccion de accion.
 */
@Composable
fun PedagogicalCoach(
    levelTitle: String,
    haruText: String,
    actionPrompt: String,
) {
    Card(
        backgroundColor = MaterialTheme.colors.surface,
        elevation = 4.dp,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.padding(vertical = 8.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                text = levelTitle,
                style = MaterialTheme.typography.h6,
                color = MaterialTheme.colors.primary,
            )
            Text(
                text = haruText,
                style = MaterialTheme.typography.body1,
                color = MaterialTheme.colors.onSurface,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                text = actionPrompt,
                style = MaterialTheme.typography.body2,
                color = MaterialTheme.colors.onSurface.copy(alpha = 0.7f),
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}