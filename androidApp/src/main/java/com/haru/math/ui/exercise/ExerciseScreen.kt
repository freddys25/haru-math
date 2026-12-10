package com.haru.math.ui.exercise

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
import androidx.compose.material.Card
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.haru.math.graphics.ProceduralVisual
import com.haru.math.graphics.TracingCanvas
import com.haru.math.state.ExerciseViewModel
import com.haru.math.ui.components.HaruButton
import com.haru.math.ui.qaTag

@Composable
fun ExerciseScreen(
    viewModel: ExerciseViewModel,
    onOpenLab: () -> Unit,
    onObjectTapped: (Int) -> Unit = {},
    onStageElementTapped: (Int) -> Unit = {},
) {
    val state = viewModel.state
    val exercise = state.exercise ?: return

    // LessonScreen ya reserva el espacio inferior: repetir el padding aquí
    // expulsaba el botón ± (y luego Pista/Laboratorio) de la pantalla cuando
    // aparecía la tarjeta de feedback tras una respuesta equivocada.
    Column(
        Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "Nivel ${exercise.levelId}  ·  ${state.solvedInLesson}/${state.lessonTotal} aciertos",
            style = MaterialTheme.typography.body2,
            color = Color(0xFF888888),
            modifier = Modifier.qaTag("progress_text"),
        )
        Text(
            exercise.prompt,
            style = MaterialTheme.typography.h6,
            color = Color(0xFF333333),
            modifier = Modifier.padding(vertical = 10.dp),
        )
        if (state.levelGoal.isNotBlank()) {
            Text(
                state.levelGoal,
                style = MaterialTheme.typography.body2,
                color = Color(0xFF1CB0F6),
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }

        Card(
            shape = RoundedCornerShape(28.dp),
            backgroundColor = Color(0xFFF7F7F7),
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
            onStrokesChanged = viewModel::onStrokes,
            onFingerMove = viewModel::onFinger,
            onStrokeEnd = viewModel::onStrokeEnd,
        )

        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (state.recognition != null) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    backgroundColor = Color(0xFFE8F6D8),
                    modifier = Modifier.qaTag("recognized_haru_text"),
                ) {
                    Text(
                        "Haru lee: ${state.recognition} (${(state.recognitionConfidence * 100).toInt()}%)",
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        color = Color(0xFF3D6A12),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = state.answer,
            onValueChange = viewModel::onAnswerChanged,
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
                    viewModel::clear,
                    qaLabel = "btn_clear_canvas",
                    color = Color(0xFFFF8A80),
                    fontSize = 16,
                )
            }
            Spacer(Modifier.padding(horizontal = 6.dp))
            BoxWeighted {
                HaruButton(
                    if (state.busy) "Haru piensa…" else "Comprobar",
                    viewModel::check,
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
                backgroundColor = if (result.correct) Color(0xFFE8F6D8) else Color(0xFFFFF1D6),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).qaTag("result_feedback"),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        if (result.correct) "¡Muy bien!" else "Casi, casi…",
                        style = MaterialTheme.typography.h6,
                    )
                    Text(result.explanation, style = MaterialTheme.typography.body2)
                    Text(
                        if (state.lessonCompleted) "¡Nivel superado! El siguiente nodo ya está abierto."
                        else "Aciertos en este nivel: ${state.solvedInLesson} de ${state.lessonTotal}.",
                        style = MaterialTheme.typography.caption,
                        color = Color(0xFF666666),
                    )
                }
            }
        }

        state.tutorReply?.let { reply ->
            Card(
                shape = RoundedCornerShape(20.dp),
                backgroundColor = Color(0xFFE7F4FF),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Haru [${reply.emotion.tag}]", style = MaterialTheme.typography.body2, color = Color(0xFF1CB0F6))
                    Text(reply.text, style = MaterialTheme.typography.body1)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth()) {
            BoxWeighted {
                HaruButton(
                    if (state.signNegative) "+ / −" else "±",
                    viewModel::toggleSign,
                    qaLabel = "btn_minus_sign",
                    color = Color(0xFF9B7BFF),
                    fontSize = 16,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            BoxWeighted { HaruButton("Pista", viewModel::requestHint, color = Color(0xFF1CB0F6), fontSize = 16) }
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
                viewModel::nextAttempt,
                modifier = Modifier.fillMaxWidth(),
                qaLabel = "btn_next_attempt",
            )
        }
    }
}

@Composable
private fun RowScope.BoxWeighted(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { content() }
}
