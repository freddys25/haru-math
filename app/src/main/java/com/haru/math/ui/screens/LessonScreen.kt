package com.haru.math.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Button
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Card
import androidx.compose.material.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.curriculum.LevelId
import com.haru.math.domain.curriculum.NodeType
import com.haru.math.domain.math.Exercise
import com.haru.math.domain.math.VisualKind
import com.haru.math.state.ExerciseViewModel
import com.haru.math.ui.components.TopStatusBar
import com.haru.math.ui.qaTag

/**
 * Pantalla de nivel con el andamiaje y la regla pedagógica exactas del prompt maestro.
 * Envuelve ExerciseScreen para no duplicar la lógica de recognizer/lip-sync.
 */
@Composable
fun LessonScreen(
    viewModel: ExerciseViewModel,
    levelIdRaw: String,
    streak: Int = 1,
    stars: Int = 0,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onOpenLab: () -> Unit,
) {
    var objectsTapped by remember { mutableStateOf(0) }
    var previousExerciseId by remember { mutableStateOf<String?>(null) }
    val exercise = viewModel.state.exercise
    val levelId = exercise?.levelId?.raw ?: levelIdRaw
    val objectCount = exercise?.visual?.count ?: 0
    val countedIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }

    // Narración obligatoria al entrar al nivel y en cada ejercicio nuevo.
    LaunchedEffect(levelId) {
        previousExerciseId = null
        viewModel.speakWelcome(levelId)
    }
    LaunchedEffect(exercise?.id) {
        val currentId = exercise?.id
        if (currentId != null && previousExerciseId != null && currentId != previousExerciseId) {
            objectsTapped = 0
            viewModel.speakExercisePrompt()
        }
        previousExerciseId = currentId
    }

    // Botón discreto para contar de nuevo (reinicia el conteo desde cero)
    val showResetButton = countedIndices.size > 0 && countedIndices.size < objectCount

    Column(Modifier.fillMaxSize()) {
        TopStatusBar(
            title = "Nivel $levelId",
            streak = streak,
            stars = stars,
            showBack = true,
            onBack = onBack,
            onSettings = onSettings,
        )
        // Sin scroll: las frases y el feedback cambian de altura y un Scroll
        // reajustaba el offset en mitad del trazo, desplazando la pizarra.
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .padding(bottom = 96.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PedagogicalCoach(
                viewModel.state.levelTitle,
                viewModel.state.haruBubbleText.ifBlank { viewModel.state.spokenText },
                viewModel.state.stageActionPrompt,
            )
            if (viewModel.state.result?.correct == true) {
                Canvas(Modifier.fillMaxWidth().height(48.dp)) {
                    drawConfetti(Offset(size.width / 2f, size.height - 6f))
                }
            }
            if (levelId == "1.1") {
                Spacer(Modifier.height(8.dp))
                Text(
                    if (objectCount == 0) "Toca la cesta vacía para descubrir qué significa el cero"
                    else if (objectsTapped == 0) "Toca las manzanas para contar en voz alta."
                    else "Has tocado $objectsTapped objetos. ¡Sigue contando!",
                    style = MaterialTheme.typography.body2,
                    color = Color(0xFF46A302),
                )
            }
            if (levelId == "1.6") {
                val vecinos = exercise?.visual?.label
                    ?.split(',')
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    .orEmpty()
                if (vecinos.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        vecinos.forEach { value ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                backgroundColor = Color(0xFFEAF6FF),
                                modifier = Modifier.padding(horizontal = 4.dp),
                            ) {
                                Text(
                                    value,
                                    style = MaterialTheme.typography.h5,
                                    color = Color(0xFF2B70C9),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            backgroundColor = Color(0xFFFFF3D6),
                            modifier = Modifier.padding(horizontal = 4.dp),
                        ) {
                            Text(
                                "?",
                                style = MaterialTheme.typography.h5,
                                color = Color(0xFFB07700),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
            ExerciseScreen(
                viewModel = viewModel,
                onOpenLab = onOpenLab,
                onObjectTapped = { index ->
                    if (objectCount == 0) {
                        viewModel.explainZero()
                    } else {
                        // Evita contar el mismo índice dos veces
                        if (!countedIndices.contains(index)) {
                            // Marcar este índice como contado
                            viewModel.marcarComoContado(index)
                            objectsTapped = countedIndices.size
                            
                            // Si se presiona "Contar de nuevo", reiniciar todo
                            if (showResetButton && index == -1) {
                                viewModel.reiniciarConteo()
                                objectsTapped = 0
                                countedIndices = emptySet()
                            }
                        }
                    }
                },
                onStageElementTapped = { value -> viewModel.onStageElementTapped(value) },
            )
        }
        // Mostrar botón "Contar de nuevo" cuando hay objetos ya contados
        if (showResetButton) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    viewModel.reiniciarConteo()
                    objectsTapped = 0
                    countedIndices = emptySet()
                },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                colors = ButtonDefaults.backgroundColor(
                    defaultColor = Color(0xFFF57C00),
                    pressedColor = Color(0xFFE65100),
                ),
            ) {
                Text(
                    "Contar de nuevo",
                    style = MaterialTheme.typography.body1,
                    color = Color.White,
                    textAlign = Center,
                )
            }
        }
    }