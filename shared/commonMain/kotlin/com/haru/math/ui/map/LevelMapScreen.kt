package com.haru.math.ui.map

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haru.math.domain.curriculum.CurriculumNode
import com.haru.math.domain.curriculum.CurriculumUnit
import com.haru.math.domain.curriculum.NodeType
import com.haru.math.ui.graphics.HaruBackground
import com.haru.math.ui.graphics.HaruCard
import com.haru.math.ui.graphics.HaruMuted
import com.haru.math.ui.graphics.HaruYellow
import com.haru.math.graphics.drawChest
import com.haru.math.graphics.drawCrown
import com.haru.math.graphics.drawFlask
import com.haru.math.ui.graphics.drawStar
import com.haru.math.presentation.MapViewModel
import com.haru.math.presentation.NodeVisualState
import com.haru.math.ui.components.Duolingo3DButton
import com.haru.math.ui.components.TopStatusBar

/** Mapa vertical sinuoso estilo Duolingo, con cinco unidades y 50 nodos. */
@Composable
fun LevelMapScreen(
    viewModel: MapViewModel,
    onNodeClick: (CurriculumNode) -> Unit,
    onSettings: () -> Unit,
    streak: Int = 1,
    stars: Int = 0,
) {
    var guideUnit by remember { mutableStateOf<CurriculumUnit?>(null) }
    val state by viewModel.state.collectAsState()

    Box(Modifier.background(HaruBackground)) {
        LazyColumn(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                TopStatusBar(
                    title = "El camino de Haru",
                    streak = streak,
                    stars = stars,
                    showBack = false,
                    onBack = {},
                    onSettings = onSettings,
                )
                Spacer(Modifier.height(4.dp))
            }
            if (state.qaUnlocked) {
                item(key = "qa-pill") {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF9B7BFF))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text(
                            "MODO PRUEBA: 50 NIVELES ABIERTOS",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
            state.units.forEach { unit ->
                item(key = "banner-${unit.theme.index}") {
                    UnitBanner(unit, onGuide = { guideUnit = unit })
                }
                unit.nodes.forEachIndexed { index, node ->
                    item(key = node.id) {
                        val visualState = viewModel.nodeState(node)
                        val shift = if (index % 2 == 0) (-36).dp else 36.dp
                        NodeRow(
                            node = node,
                            number = viewModel.globalNumber(node.id),
                            unitColor = Color(unit.theme.bannerArgb),
                            state = visualState,
                            modifier = Modifier.offset(x = shift),
                            onClick = {
                                if (visualState != NodeVisualState.LOCKED) onNodeClick(node)
                            },
                        )
                    }
                }
                item(key = "spacer-${unit.theme.index}") { Spacer(Modifier.height(20.dp)) }
            }
        }

        guideUnit?.let { unit ->
            AlertDialog(
                onDismissRequest = { guideUnit = null },
                shape = RoundedCornerShape(24.dp),
                containerColor = HaruCard,
                title = { Text("Guía rápida · Unidad ${unit.theme.index}") },
                text = {
                    Column {
                        Text(unit.theme.title, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.height(8.dp))
                        Text(unit.theme.subtitle)
                        Spacer(Modifier.height(8.dp))
                        Text(unit.theme.description)
                    }
                },
                confirmButton = {
                    Duolingo3DButton(
                        text = "Entendido",
                        onClick = { guideUnit = null },
                        color = Color(unit.theme.bannerArgb),
                        height = 46.dp,
                        fontSize = 15,
                    )
                },
            )
        }
    }
}

@Composable
private fun UnitBanner(unit: CurriculumUnit, onGuide: () -> Unit) {
    val color = Color(unit.theme.bannerArgb)
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(76.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(color),
            contentAlignment = Alignment.CenterStart,
        ) {
            Column(Modifier.padding(horizontal = 18.dp)) {
                Text(
                    "${unit.theme.index}. ${unit.theme.title}",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                )
                Text(
                    unit.theme.subtitle,
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 12.sp,
                )
            }
        }
        Duolingo3DButton(
            text = "Guía rápida",
            onClick = onGuide,
            modifier = Modifier.padding(start = 8.dp, top = 6.dp),
            color = color,
            height = 36.dp,
            fontSize = 12,
        )
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun NodeRow(
    node: CurriculumNode,
    number: Int,
    unitColor: Color,
    state: NodeVisualState,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val pulse by rememberInfiniteTransition(label = "nodePulse").animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
        label = "nodePulse"
    )

    Box(
        modifier
            .fillMaxWidth()
            .height(108.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val start = Offset(size.width / 2f - 36f, 0f)
            val end = Offset(size.width / 2f + 36f, size.height)
            val control = Offset(size.width / 2f + 26f, size.height / 2f)
            drawPath(
                Path().apply {
                    moveTo(start.x, start.y)
                    quadraticTo(control.x, control.y, end.x, end.y)
                },
                HaruMuted,
                style = Stroke(14f),
            )
        }

        val baseColor = when (state) {
            NodeVisualState.LOCKED -> HaruMuted
            NodeVisualState.CURRENT -> unitColor
            NodeVisualState.COMPLETED -> HaruYellow
            NodeVisualState.AVAILABLE_QA -> Color(0xFF9B7BFF)
        }

        Box(contentAlignment = Alignment.Center) {
            // Relieve 3D: sombra inferior oscurecida.
            Box(
                Modifier
                    .size(76.dp)
                    .offset(y = 5.dp)
                    .clip(RoundedCornerShape(38.dp))
                    .background(baseColor.copy(alpha = 0.55f)),
            )
            if (state == NodeVisualState.CURRENT) {
                Canvas(Modifier.size(104.dp)) {
                    drawCircle(unitColor.copy(alpha = 0.22f), size.minDimension / 2f * pulse)
                }
            }
            Canvas(
                Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(38.dp))
                    .background(baseColor),
            ) {
                when {
                    state == NodeVisualState.COMPLETED -> drawCrown(
                        Offset(size.width / 2f, size.height / 2f),
                        size.minDimension * 0.24f,
                        Color.White,
                    )
                    node.kind == NodeType.LAB -> drawFlask(
                        Offset(size.width / 2f, size.height / 2f),
                        size.minDimension * 0.26f,
                        Color.White,
                    )
                    node.kind == NodeType.CHEST_BOSS -> drawChest(
                        Offset(size.width / 2f, size.height / 2f),
                        size.width * 0.58f,
                        size.height * 0.48f,
                    )
                    else -> drawStar(
                        Offset(size.width / 2f, size.height / 2f),
                        size.minDimension * 0.24f,
                        Color.White,
                    )
                }
            }
        }

        if (state == NodeVisualState.CURRENT || state == NodeVisualState.AVAILABLE_QA) {
            Text(
                if (state == NodeVisualState.AVAILABLE_QA) "ABRIR QA" else "¡EMPEZAR!",
                color = if (state == NodeVisualState.AVAILABLE_QA) Color.White else Color(0xFF7A5A00),
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .offset(y = (-52).dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (state == NodeVisualState.AVAILABLE_QA) Color(0xFF6A4C93) else HaruYellow)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }

        Text(
            "N$number · " + when (node.kind) {
                NodeType.LESSON -> (node as CurriculumNode.Lesson).lesson.title
                NodeType.LAB -> (node as CurriculumNode.Lab).lab.title
                NodeType.CHEST_BOSS -> (node as CurriculumNode.Chest).chest.title
            },
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (state == NodeVisualState.LOCKED) Color(0xFF999999) else Color(0xFF555555),
            textAlign = TextAlign.Center,
            modifier = Modifier.offset(y = 48.dp),
        )
    }
}
