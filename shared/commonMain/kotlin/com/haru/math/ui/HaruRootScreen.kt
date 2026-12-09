package com.haru.math.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haru.math.domain.curriculum.CurriculumNode
import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.curriculum.CurriculumUnit
import com.haru.math.domain.progress.InMemoryProgressRepository
import com.haru.math.presentation.MapViewModel

/**
 * Paleta canonica (ver .antigravity/conventions.md seccion 3.1).
 * Se declara aqui porque el modulo :app todavia no se comparte por completo.
 */
private val HaruBackground = Color(0xFFF7F9FA)
private val HaruGreen = Color(0xFF58CC02)
private val HaruTrack = Color(0xFFE5E5E5)
private val HaruInk = Color(0xFF3C3C3C)
private val HaruMuted = Color(0xFF777777)

/**
 * Pantalla raiz compartida del vertical slice visual web.
 *
 * Es la primera UI de Compose en commonMain: renderiza el mapa resumido de las
 * cinco unidades a partir de [MapViewModel] y permite avanzar un nodo para
 * demostrar que el estado compartido viaja del dominio a la interfaz.
 */
@Composable
fun HaruRootScreen() {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = HaruGreen,
            background = HaruBackground,
            surface = Color.White,
        ),
    ) {
        val scope = rememberCoroutineScope()
        val progress = remember { InMemoryProgressRepository() }
        val curriculum = remember { CurriculumRepository(progress) }
        val viewModel = remember {
            MapViewModel(curriculum = curriculum, progress = progress, scope = scope)
        }
        val state by viewModel.state.collectAsState()

        val totalNodes = remember(curriculum) { curriculum.allNodes() }
        val currentNode: CurriculumNode? = remember(state.completed) {
            totalNodes.firstOrNull { node ->
                node.id !in state.completed && viewModel.isUnlocked(node.id)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(HaruBackground),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 24.dp),
            ) {
                HaruHeader()
                Spacer(Modifier.height(20.dp))
                ProgressSummary(
                    completed = state.completed.size,
                    total = totalNodes.size,
                )
                Spacer(Modifier.height(16.dp))
                CurrentLevelCard(
                    currentNode = currentNode,
                    levelNumber = currentNode?.let { viewModel.globalNumber(it.id) },
                    onPractice = currentNode?.let { node ->
                        {
                            progress.markComplete(node.id)
                            viewModel.refresh()
                        }
                    },
                )
                Spacer(Modifier.height(24.dp))
                Text(
                    text = "Unidades",
                    color = HaruInk,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.height(12.dp))
                state.units.forEach { unit ->
                    UnitCard(
                        unit = unit,
                        completed = unit.nodes.count { it.id in state.completed },
                    )
                    Spacer(Modifier.height(12.dp))
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Haru Math en el navegador. La logica matematica vive en el dispositivo.",
                    color = HaruMuted,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun HaruHeader() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(HaruGreen),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "H",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                text = "Haru Math",
                color = HaruInk,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "Aprende matematicas jugando",
                color = HaruMuted,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun ProgressSummary(completed: Int, total: Int) {
    val fraction = if (total == 0) 0f else (completed.toFloat() / total).coerceIn(0f, 1f)
    Column {
        Text(
            text = "$completed de $total niveles completados",
            color = HaruInk,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(50))
                .background(HaruTrack),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(HaruGreen),
            )
        }
    }
}

@Composable
private fun CurrentLevelCard(
    currentNode: CurriculumNode?,
    levelNumber: Int?,
    onPractice: (() -> Unit)?,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White)
            .padding(20.dp),
    ) {
        Column {
            Text(
                text = if (currentNode == null) "Camino completado" else "Tu siguiente nodo",
                color = HaruMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = when (currentNode) {
                    null -> "Completaste todos los niveles disponibles."
                    is CurriculumNode.Lesson -> currentNode.lesson.title
                    is CurriculumNode.Lab -> currentNode.lab.title
                    is CurriculumNode.Chest -> currentNode.chest.title
                },
                color = HaruInk,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { onPractice?.invoke() },
                enabled = onPractice != null,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HaruGreen),
                modifier = Modifier.height(48.dp),
            ) {
                Text(
                    text = when (levelNumber) {
                        null -> "Todo listo"
                        else -> "Practicar nivel $levelNumber"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

@Composable
private fun UnitCard(unit: CurriculumUnit, completed: Int) {
    val unitColor = Color(unit.theme.bannerArgb)
    val total = unit.nodes.size
    val fraction = if (total == 0) 0f else (completed.toFloat() / total).coerceIn(0f, 1f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(unitColor),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = unit.theme.index.toString(),
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                text = unit.theme.title,
                color = HaruInk,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "$completed de $total nodos",
                color = HaruMuted,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(HaruTrack),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(unitColor),
                )
            }
        }
    }
}
