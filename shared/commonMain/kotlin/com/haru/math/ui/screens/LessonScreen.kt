package com.haru.math.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haru.math.graphics.drawConfetti
import com.haru.math.presentation.ExercisePresenter
import com.haru.math.presentation.ExerciseUiState
import com.haru.math.ui.components.PedagogicalHighlightView
import com.haru.math.ui.components.TopStatusBar
import com.haru.math.ui.graphics.HaruDeepBlue
import com.haru.math.ui.theme.HaruDimens

/**
 * Pantalla de nivel compartida (Android y Web/Wasm).
 *
 * Depende solo de contratos de `presentation/` y componentes de `ui/` presentes
 * en `commonMain`. La superficie interactiva del ejercicio (pizarra, teclado,
 * reconocimiento de tinta) es especifica de cada host y se inyecta mediante
 * [exerciseStage], de modo que aqui no se referencia ninguna API de plataforma.
 */
@Composable
fun LessonScreen(
    presenter: ExercisePresenter,
    levelIdRaw: String,
    streak: Int = 1,
    stars: Int = 0,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onOpenLab: () -> Unit,
    exerciseStage: @Composable (
        state: ExerciseUiState,
        onObjectTapped: (Int) -> Unit,
        onStageElementTapped: (Int) -> Unit,
        onOpenLab: () -> Unit,
    ) -> Unit,
) {
    val state by presenter.uiState.collectAsState()
    val exercise = state.exercise
    val levelId = exercise?.levelId?.raw ?: levelIdRaw
    val objectCount = exercise?.visual?.count ?: 0

    var objectsTapped by remember { mutableStateOf(0) }
    var previousExerciseId by remember { mutableStateOf<String?>(null) }
    var countedIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }

    // Narracion obligatoria al entrar al nivel y en cada ejercicio nuevo.
    LaunchedEffect(levelId) {
        previousExerciseId = null
        presenter.speakWelcome(levelId)
    }
    LaunchedEffect(exercise?.id) {
        val currentId = exercise?.id
        if (currentId != null && previousExerciseId != null && currentId != previousExerciseId) {
            objectsTapped = 0
            countedIndices = emptySet()
            presenter.speakExercisePrompt()
        }
        previousExerciseId = currentId
    }

    val showResetButton = countedIndices.isNotEmpty() && countedIndices.size < objectCount
    val lessonAction = presenter.getTutorUiAction()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = HaruDimens.LessonMaxWidth),
        ) {
            TopStatusBar(
                title = "Nivel $levelId",
                streak = streak,
                stars = stars,
                showBack = true,
                onBack = onBack,
                onSettings = onSettings,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = HaruDimens.SpaceLg)
                    .padding(bottom = HaruDimens.SpaceLg),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
            LessonNarrationCard(
                levelTitle = state.levelTitle,
                haruText = state.haruBubbleText.ifBlank { state.spokenText },
                actionPrompt = state.stageActionPrompt,
            )
            PedagogicalHighlightView(
                action = lessonAction,
                modifier = Modifier.fillMaxWidth(),
                minValue = exercise?.visual?.valueA?.coerceAtLeast(0) ?: 0,
                maxValue = exercise?.visual?.valueB?.coerceAtLeast(20) ?: 20,
                itemCount = objectCount,
                // Calcular tens/units desde el resultado esperado para scaffold descomposición
                tensValue = exercise?.expectedResult?.toIntOrNull()?.let { it / 10 } ?: 0,
                unitsValue = exercise?.expectedResult?.toIntOrNull()?.let { it % 10 } ?: 0,
            )
            if (state.result?.correct == true) {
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
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF46A302),
                )
            }
            if (showResetButton) {
                Spacer(Modifier.height(HaruDimens.SpaceSm))
                Button(
                    onClick = {
                        presenter.reiniciarConteo()
                        objectsTapped = 0
                        countedIndices = emptySet()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "Contar de nuevo",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                }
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
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF6FF)),
                                modifier = Modifier.padding(horizontal = 4.dp),
                            ) {
                                Text(
                                    value,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = HaruDeepBlue,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3D6)),
                            modifier = Modifier.padding(horizontal = 4.dp),
                        ) {
                            Text(
                                "?",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color(0xFFB07700),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
            exerciseStage(
                state,
                { index ->
                    if (objectCount == 0) {
                        presenter.explainZero()
                    } else if (!countedIndices.contains(index)) {
                        countedIndices = countedIndices + index
                        objectsTapped = countedIndices.size
                        presenter.onObjectTapped(objectsTapped)
                    }
                },
                { value -> presenter.onStageElementTapped(value) },
                onOpenLab,
            )
            }
        }
    }
}

/**
 * Tarjeta de narracion pedagogica compartida: titulo del nivel, frase actual de
 * Haru e instruccion concreta de la pizarra. Sustituye al antiguo
 * `PedagogicalCoach`, que solo existia en el host Android.
 */
@Composable
private fun LessonNarrationCard(
    levelTitle: String,
    haruText: String,
    actionPrompt: String,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                text = levelTitle,
                style = MaterialTheme.typography.titleMedium,
                color = HaruDeepBlue,
            )
            Text(
                text = haruText,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                text = actionPrompt,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF777777),
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}
