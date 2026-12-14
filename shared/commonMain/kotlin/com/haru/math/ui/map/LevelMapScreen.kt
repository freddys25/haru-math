package com.haru.math.ui.map

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haru.math.domain.curriculum.CurriculumNode
import com.haru.math.domain.curriculum.CurriculumUnit
import com.haru.math.domain.curriculum.NodeType
import com.haru.math.graphics.drawChest
import com.haru.math.graphics.drawCrown
import com.haru.math.graphics.drawFlask
import com.haru.math.presentation.MapViewModel
import com.haru.math.presentation.NodeVisualState
import com.haru.math.ui.components.Duolingo3DButton
import com.haru.math.ui.components.HaruAvatarBubble
import com.haru.math.ui.components.HaruGlyph
import com.haru.math.ui.components.HaruIcon
import com.haru.math.ui.components.TopStatusBar
import com.haru.math.ui.components.drawHaruGlyph
import com.haru.math.ui.graphics.HaruBackground
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruCard
import com.haru.math.ui.graphics.HaruFaceMood
import com.haru.math.ui.graphics.HaruGreen
import com.haru.math.ui.graphics.HaruInk
import com.haru.math.ui.graphics.HaruLocked
import com.haru.math.ui.graphics.HaruPurple
import com.haru.math.ui.graphics.HaruTextMuted
import com.haru.math.ui.graphics.HaruYellow
import com.haru.math.ui.graphics.HaruYellowShadow
import com.haru.math.ui.graphics.drawStar
import com.haru.math.ui.theme.HaruDimens
import com.haru.math.ui.theme.HaruType

/**
 * Mapa de niveles compartido: cinco unidades, camino serpenteante y 50 nodos.
 *
 * Consume exclusivamente [MapViewModel] como fuente de estado. La pantalla no
 * calcula progreso ni reglas: solo traduce el estado ya resuelto a la capa
 * visual gamificada y emite la intencion del menor mediante [onNodeClick].
 */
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
    val allNodes = remember(state.units) { state.units.flatMap { it.nodes } }
    val currentNode = allNodes.firstOrNull {
        val visual = viewModel.nodeState(it)
        visual == NodeVisualState.CURRENT || visual == NodeVisualState.AVAILABLE_QA
    }
    val currentNumber = currentNode?.let { viewModel.globalNumber(it.id) }

    Box(Modifier.fillMaxSize().background(HaruBackground)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = HaruDimens.MapMaxWidth)
                    .fillMaxWidth()
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                contentPadding = PaddingValues(bottom = 156.dp),
            ) {
                item(key = "map-header") {
                    Column(Modifier.fillMaxWidth()) {
                        TopStatusBar(
                            title = "El camino de Haru",
                            streak = streak,
                            stars = stars,
                            showBack = false,
                            onBack = {},
                            onSettings = onSettings,
                        )
                        MapProgressHero(
                            completed = state.completed.size,
                            total = allNodes.size,
                            currentNumber = currentNumber,
                        )
                        Spacer(Modifier.height(HaruDimens.SpaceSm))
                    }
                }

                if (state.qaUnlocked) {
                    item(key = "qa-pill") {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = HaruDimens.SpaceLg)
                                .clip(RoundedCornerShape(50))
                                .background(HaruPurple)
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "MODO PRUEBA: 50 NIVELES ABIERTOS",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Spacer(Modifier.height(HaruDimens.SpaceSm))
                    }
                }

                state.units.forEach { unit ->
                    val unitCompleted = unit.nodes.count { it.id in state.completed }
                    item(key = "banner-${unit.theme.index}") {
                        UnitBanner(
                            unit = unit,
                            completed = unitCompleted,
                            onGuide = { guideUnit = unit },
                        )
                    }
                    unit.nodes.forEachIndexed { index, node ->
                        item(key = node.id) {
                            val visualState = viewModel.nodeState(node)
                            val previousState = if (index > 0) {
                                viewModel.nodeState(unit.nodes[index - 1])
                            } else {
                                visualState
                            }
                            val shift = if (index % 2 == 0) (-36).dp else 36.dp
                            val previousShift = if (index == 0) {
                                shift
                            } else if ((index - 1) % 2 == 0) {
                                (-36).dp
                            } else {
                                36.dp
                            }
                            NodeRow(
                                node = node,
                                number = viewModel.globalNumber(node.id),
                                unitColor = Color(unit.theme.bannerArgb),
                                state = visualState,
                                previousState = previousState,
                                shift = shift,
                                previousShift = previousShift,
                                onClick = {
                                    if (visualState != NodeVisualState.LOCKED) onNodeClick(node)
                                },
                            )
                        }
                    }
                    item(key = "spacer-${unit.theme.index}") {
                        Spacer(Modifier.height(HaruDimens.SpaceXl))
                    }
                }
            }
        }

        ContinueCard(
            current = currentNode,
            number = currentNumber,
            onContinue = { currentNode?.let(onNodeClick) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = HaruDimens.SpaceLg, vertical = HaruDimens.SpaceMd)
                .widthIn(max = HaruDimens.MapMaxWidth)
                .fillMaxWidth(),
        )

        guideUnit?.let { unit ->
            AlertDialog(
                onDismissRequest = { guideUnit = null },
                shape = RoundedCornerShape(HaruDimens.CardRadius),
                containerColor = HaruCard,
                icon = {
                    HaruAvatarBubble(
                        size = HaruDimens.AvatarLarge,
                        mood = HaruFaceMood.CHEER,
                    )
                },
                title = {
                    Text(
                        text = "Guia rapida · Unidad ${unit.theme.index}",
                        color = HaruInk,
                        fontWeight = FontWeight.ExtraBold,
                    )
                },
                text = {
                    Column {
                        Text(
                            text = unit.theme.title,
                            color = HaruBlue,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Spacer(Modifier.height(HaruDimens.SpaceSm))
                        Text(unit.theme.subtitle, color = HaruInk)
                        Spacer(Modifier.height(HaruDimens.SpaceSm))
                        Text(unit.theme.description, color = HaruTextMuted)
                    }
                },
                confirmButton = {
                    Duolingo3DButton(
                        text = "Entendido",
                        onClick = { guideUnit = null },
                        color = Color(unit.theme.bannerArgb),
                        height = HaruDimens.TouchTarget,
                        fontSize = 16,
                    )
                },
            )
        }
    }
}

@Composable
private fun MapProgressHero(
    completed: Int,
    total: Int,
    currentNumber: Int?,
) {
    val fraction = if (total == 0) 0f else completed.toFloat() / total
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = HaruDimens.SpaceLg, vertical = HaruDimens.SpaceSm)
            .clip(RoundedCornerShape(HaruDimens.CardRadius))
            .background(Color.White)
            .padding(HaruDimens.SpaceLg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HaruAvatarBubble(
                size = HaruDimens.AvatarMedium,
                mood = if (currentNumber != null) HaruFaceMood.CHEER else HaruFaceMood.HAPPY,
            )
            Spacer(Modifier.width(HaruDimens.SpaceMd))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "TU AVENTURA",
                    color = HaruBlue,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = when {
                        currentNumber == null -> "Camino completado"
                        else -> "Siguiente: nivel $currentNumber"
                    },
                    color = HaruInk,
                    fontSize = HaruType.Subtitle,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "$completed de $total niveles completados",
                    color = HaruTextMuted,
                    fontSize = HaruType.Caption,
                )
            }
            Box(
                Modifier
                    .size(HaruDimens.TouchTarget)
                    .clip(CircleShape)
                    .background(HaruYellow.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                HaruIcon(
                    glyph = HaruGlyph.TROPHY,
                    tint = HaruYellowShadow,
                    modifier = Modifier.size(26.dp),
                    contentDescription = "Niveles completados: $completed",
                )
            }
        }
        Spacer(Modifier.height(HaruDimens.SpaceMd))
        MapProgressBar(fraction = fraction, color = HaruGreen)
    }
}

@Composable
private fun MapProgressBar(fraction: Float, color: Color, height: androidx.compose.ui.unit.Dp = 14.dp) {
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(650),
        label = "mapProgress",
    )
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(HaruLocked),
    ) {
        Box(
            Modifier
                .fillMaxWidth(animated)
                .fillMaxHeight()
                .clip(RoundedCornerShape(50))
                .background(color),
        )
    }
}

@Composable
private fun UnitBanner(
    unit: CurriculumUnit,
    completed: Int,
    onGuide: () -> Unit,
) {
    val color = Color(unit.theme.bannerArgb)
    val shape = RoundedCornerShape(HaruDimens.CardRadius)
    val total = unit.nodes.size
    val fraction = if (total == 0) 0f else completed.toFloat() / total
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(650),
        label = "unitProgress",
    )
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = HaruDimens.SpaceLg, vertical = HaruDimens.SpaceSm)
            .shadow(6.dp, shape, clip = false)
            .clip(shape)
            .background(color),
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.10f), size.minDimension * 0.95f, Offset(size.width * 0.98f, -size.height * 0.20f))
            drawCircle(Color.White.copy(alpha = 0.08f), size.minDimension * 0.55f, Offset(size.width * 0.78f, size.height * 1.10f))
        }
        Column(Modifier.padding(HaruDimens.SpaceLg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.24f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = unit.theme.index.toString(),
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Spacer(Modifier.width(HaruDimens.SpaceMd))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = unit.theme.title,
                        color = Color.White,
                        fontSize = HaruType.Subtitle,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = unit.theme.subtitle,
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = HaruType.Caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "$completed/$total",
                        color = Color.White,
                        fontSize = HaruType.Label,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "nodos",
                        color = Color.White.copy(alpha = 0.80f),
                        fontSize = 10.sp,
                    )
                }
            }
            Spacer(Modifier.height(HaruDimens.SpaceMd))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.26f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(animated)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(Color.White),
                )
            }
            Spacer(Modifier.height(HaruDimens.SpaceSm))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Row(
                    modifier = Modifier
                        .heightIn(min = HaruDimens.TouchTarget)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.22f))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Abrir la guia de la unidad ${unit.theme.index}",
                            onClick = onGuide,
                        )
                        .semantics {
                            role = Role.Button
                            contentDescription = "Guia rapida de la unidad ${unit.theme.index}"
                        }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HaruIcon(HaruGlyph.LIGHTBULB, Color.White, Modifier.size(18.dp))
                    Spacer(Modifier.width(HaruDimens.SpaceXs))
                    Text(
                        text = "Guia rapida",
                        color = Color.White,
                        fontSize = HaruType.Caption,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun NodeRow(
    node: CurriculumNode,
    number: Int,
    unitColor: Color,
    state: NodeVisualState,
    previousState: NodeVisualState,
    shift: androidx.compose.ui.unit.Dp,
    previousShift: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    val pulse by rememberInfiniteTransition(label = "nodePulse").animateFloat(
        initialValue = 1f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
        label = "nodePulse",
    )
    val baseColor = when (state) {
        NodeVisualState.LOCKED -> HaruLocked
        NodeVisualState.CURRENT -> unitColor
        NodeVisualState.COMPLETED -> HaruYellow
        NodeVisualState.AVAILABLE_QA -> HaruPurple
    }
    val title = nodeTitle(node)
    val description = buildString {
        append("Nivel $number, $title, ")
        append(
            when (state) {
                NodeVisualState.LOCKED -> "bloqueado"
                NodeVisualState.CURRENT -> "disponible"
                NodeVisualState.COMPLETED -> "completado"
                NodeVisualState.AVAILABLE_QA -> "abierto en modo prueba"
            },
        )
    }
    val pathColor = when {
        previousState == NodeVisualState.COMPLETED -> HaruGreen.copy(alpha = 0.55f)
        state == NodeVisualState.COMPLETED -> HaruYellow.copy(alpha = 0.55f)
        state == NodeVisualState.LOCKED -> HaruLocked
        else -> unitColor.copy(alpha = 0.35f)
    }

    Box(
        Modifier
            .fillMaxWidth()
            .height(HaruDimens.NodeSlot)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .clickable(
                enabled = state != NodeVisualState.LOCKED,
                role = Role.Button,
                onClickLabel = if (state == NodeVisualState.LOCKED) "Bloqueado" else "Abrir $title",
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val startX = size.width / 2f + previousShift.toPx()
            val endX = size.width / 2f + shift.toPx()
            val endY = size.height * 0.52f
            drawPath(
                path = Path().apply {
                    moveTo(startX, 0f)
                    quadraticTo((startX + endX) / 2f, endY / 2f, endX, endY)
                },
                color = pathColor,
                style = Stroke(width = 16f, cap = StrokeCap.Round),
            )
        }

        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(HaruDimens.NodeSize)
                    .offset(y = HaruDimens.NodeShadow)
                    .clip(CircleShape)
                    .background(baseColor.copy(alpha = 0.55f)),
            )
            if (state == NodeVisualState.CURRENT || state == NodeVisualState.AVAILABLE_QA) {
                Canvas(Modifier.size(HaruDimens.NodeSlot)) {
                    drawCircle(unitColor.copy(alpha = 0.16f), size.minDimension * 0.50f * pulse)
                    drawCircle(
                        color = unitColor.copy(alpha = 0.35f),
                        radius = size.minDimension * 0.40f,
                        style = Stroke(width = 3f),
                    )
                }
            }
            Box(
                Modifier
                    .size(HaruDimens.NodeSize)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                baseColor.copy(alpha = 0.96f),
                                baseColor,
                            ),
                        ),
                    )
                    .border(
                        width = 3.dp,
                        color = when (state) {
                            NodeVisualState.COMPLETED -> HaruYellowShadow
                            NodeVisualState.LOCKED -> Color.White.copy(alpha = 0.55f)
                            else -> Color.White.copy(alpha = 0.45f)
                        },
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.size(48.dp)) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    when {
                        state == NodeVisualState.COMPLETED -> drawCrown(center, size.minDimension * 0.26f, Color.White)
                        node.kind == NodeType.LAB -> drawFlask(center, size.minDimension * 0.26f, Color.White)
                        node.kind == NodeType.CHEST_BOSS -> drawChest(
                            center,
                            size.width * 0.62f,
                            size.height * 0.50f,
                        )
                        state == NodeVisualState.LOCKED -> drawHaruGlyph(
                            HaruGlyph.LOCK,
                            HaruTextMuted,
                            center,
                            size.minDimension * 0.34f,
                        )
                        else -> drawStar(center, size.minDimension * 0.26f, Color.White)
                    }
                }
            }
        }

        if (state == NodeVisualState.CURRENT || state == NodeVisualState.AVAILABLE_QA) {
            Text(
                text = if (state == NodeVisualState.AVAILABLE_QA) "ABRIR QA" else "¡EMPEZAR!",
                color = if (state == NodeVisualState.AVAILABLE_QA) Color.White else Color(0xFF7A5A00),
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .offset(y = (-56).dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (state == NodeVisualState.AVAILABLE_QA) HaruPurple else HaruYellow)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            )
        }

        Text(
            text = "N$number · $title",
            color = if (state == NodeVisualState.LOCKED) HaruTextMuted else HaruInk,
            fontSize = HaruType.Caption,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .offset(y = 54.dp)
                .widthIn(max = 260.dp),
        )
    }
}

@Composable
private fun ContinueCard(
    current: CurriculumNode?,
    number: Int?,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(HaruDimens.CardRadius)
    Column(
        modifier
            .shadow(14.dp, shape, clip = false)
            .clip(shape)
            .background(Color.White)
            .padding(HaruDimens.SpaceLg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HaruAvatarBubble(
                size = HaruDimens.AvatarMedium,
                mood = if (current != null) HaruFaceMood.CHEER else HaruFaceMood.HAPPY,
            )
            Spacer(Modifier.width(HaruDimens.SpaceMd))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (current != null) "SIGUIENTE NIVEL" else "CAMINO COMPLETADO",
                    color = HaruBlue,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = when {
                        current == null -> "Ya abriste todos los niveles."
                        number == null -> "Buen trabajo."
                        else -> "N$number · ${nodeTitle(current)}"
                    },
                    color = HaruInk,
                    fontSize = HaruType.Body,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (current != null) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(HaruGreen.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    HaruIcon(HaruGlyph.CHECK, HaruGreen, Modifier.size(20.dp))
                }
            }
        }
        Spacer(Modifier.height(HaruDimens.SpaceMd))
        Duolingo3DButton(
            text = when {
                current == null -> "Todo listo"
                number == null -> "Continuar"
                else -> "Continuar nivel $number"
            },
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth(),
            color = HaruGreen,
            enabled = current != null,
            fontSize = 18,
            height = 58.dp,
            qaLabel = "btn_continue_level",
        )
    }
}

private fun nodeTitle(node: CurriculumNode): String = when (node) {
    is CurriculumNode.Lesson -> node.lesson.title
    is CurriculumNode.Lab -> node.lab.title
    is CurriculumNode.Chest -> node.chest.title
}
