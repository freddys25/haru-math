package com.haru.math.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.haru.math.graphics.ProceduralVisual
import com.haru.math.graphics.TracingCanvas
import com.haru.math.presentation.ExercisePresenter
import com.haru.math.ui.components.HaruButton
import com.haru.math.ui.qaTag

/**
 * Superficie interactiva del ejercicio compartida (pizarra, teclado y acciones).
 *
 * Consume el estado del [ExercisePresenter] y no conoce APIs de plataforma, de
 * modo que Android y Web/Wasm renderizan la misma logica de presentacion.
 */
@Composable
fun ExerciseScreen(
    presenter: ExercisePresenter,
    onOpenLab: () -> Unit,
    onObjectTapped: (Int) -> Unit = {},
    onStageElementTapped: (Int) -> Unit = {},
) {
    val state by presenter.uiState.collectAsState()
    val exercise = state.exercise ?: return

    // LessonScreen ya reserva el espacio inferior: repetir el padding aqui
    // expulsaba los botones inferiores de la pantalla cuando aparecia la
    // tarjeta de feedback tras una respuesta equivocada.
    Column(
        Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "Nivel ${exercise.levelId}  ·  ${state.solvedInLesson}/${state.lessonTotal} aciertos",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF888888),
            modifier = Modifier.qaTag("progress_text"),
        )
        Text(
            exercise.prompt,
            style = MaterialTheme.typography.titleMedium,
            color = Color(0xFF333333),
            modifier = Modifier.padding(vertical = 10.dp),
        )
        if (state.levelGoal.isNotBlank()) {
            Text(
                state.levelGoal,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF1CB0F6),
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }

        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF7F7F7)),
            modifier = Modifier.fillMaxWidth().height(180.dp).qaTag("stage_area"),
        ) {
            ProceduralVisual(
                exercise.visual,
                onObjectTapped = onObjectTapped,
                onStageElementTapped = onStageElementTapped,
            )
        }

        Spacer(Modifier.height(16.dp))
        TracingCanvas(
            scaffold = exercise.scaffold,
            expectedSymbol = exercise.expectedResult,
            clearSignal = state.clearSignal,
            modifier = Modifier.fillMaxWidth().height(260.dp).qaTag("tracing_canvas_box"),
            onStrokesChanged = presenter::onStrokes,
            onFingerMove = presenter::onFinger,
            onStrokeEnd = presenter::onStrokeEnd,
        )

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = state.answer,
            onValueChange = presenter::onAnswerChanged,
            label = { Text("Tu respuesta") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth().qaTag("recognized_answer_text"),
        )

        // Siempre visibles justo debajo de "Tu respuesta", sin depender del scroll.
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            BoxWeighted {
                HaruButton(
                    "Limpiar",
                    presenter::clear,
                    qaLabel = "btn_clear_canvas",
                    color = Color(0xFFFF8A80),
                    fontSize = 16,
                )
            }
            Spacer(Modifier.padding(horizontal = 6.dp))
            BoxWeighted {
                HaruButton(
                    if (state.busy) "Haru piensa…" else "Comprobar",
                    presenter::check,
                    qaLabel = "btn_check_answer",
                    color = Color(0xFF58CC02),
                    enabled = !state.busy && state.answer.isNotBlank(),
                    fontSize = 16,
                )
            }
        }

        state.result?.let { result ->
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (result.correct) Color(0xFFE8F6D8) else Color(0xFFFFF1D6),
                ),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).qaTag("result_feedback"),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        if (result.correct) "¡Muy bien!" else "Casi, casi…",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(result.explanation, style = MaterialTheme.typography.bodySmall)
                    Text(
                        if (state.lessonCompleted) "¡Nivel superado! El siguiente nodo ya está abierto."
                        else "Aciertos en este nivel: ${state.solvedInLesson} de ${state.lessonTotal}.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF666666),
                    )
                }
            }
        }

        state.tutorReply?.let { reply ->
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE7F4FF)),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Haru [${reply.emotion.tag}]",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF1CB0F6),
                    )
                    Text(reply.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth()) {
            BoxWeighted {
                HaruButton(
                    if (state.signNegative) "+ / −" else "±",
                    presenter::toggleSign,
                    qaLabel = "btn_minus_sign",
                    color = Color(0xFF9B7BFF),
                    fontSize = 16,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            BoxWeighted {
                HaruButton("Pista", presenter::requestHint, color = Color(0xFF1CB0F6), fontSize = 16)
            }
            Spacer(Modifier.padding(horizontal = 6.dp))
            BoxWeighted {
                HaruButton(
                    "Laboratorio",
                    onOpenLab,
                    color = Color(0xFFFFC800),
                    fontSize = 16,
                    qaLabel = "btn_open_lab",
                )
            }
        }
        if (state.result?.correct == true && !state.lessonCompleted) {
            Spacer(Modifier.height(12.dp))
            HaruButton(
                "Siguiente reto",
                presenter::nextAttempt,
                modifier = Modifier.fillMaxWidth(),
                qaLabel = "btn_next_attempt",
            )
        }
    }
}

@Composable
private fun RowScope.BoxWeighted(content: @Composable () -> Unit) {
    Box(Modifier.weight(1f)) { content() }
}
