package com.haru.math.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haru.math.graphics.ProceduralVisual
import com.haru.math.graphics.TracingCanvas
import com.haru.math.presentation.ExercisePresenter
import com.haru.math.ui.components.Duolingo3DButton
import com.haru.math.ui.components.HaruAvatarBubble
import com.haru.math.ui.components.HaruGlyph
import com.haru.math.ui.components.HaruIcon
import com.haru.math.ui.components.HaruSpeechBubble
import com.haru.math.ui.graphics.HaruBackground
import com.haru.math.ui.graphics.HaruBlue
import com.haru.math.ui.graphics.HaruBlueSoft
import com.haru.math.ui.graphics.HaruCoral
import com.haru.math.ui.graphics.HaruCoralShadow
import com.haru.math.ui.graphics.HaruFaceMood
import com.haru.math.ui.graphics.HaruGreen
import com.haru.math.ui.graphics.HaruGreenSoft
import com.haru.math.ui.graphics.HaruInk
import com.haru.math.ui.graphics.HaruLocked
import com.haru.math.ui.graphics.HaruTextMuted
import com.haru.math.ui.graphics.HaruWarmSoft
import com.haru.math.ui.graphics.HaruYellow
import com.haru.math.ui.qaTag
import com.haru.math.ui.theme.HaruDimens
import com.haru.math.ui.theme.HaruType

/**
 * Superficie interactiva del ejercicio compartida (pizarra, teclado y acciones).
 *
 * Consume el estado del [ExercisePresenter] y no conoce APIs de plataforma, de
 * modo que Android y Web/Wasm renderizan la misma logica de presentacion.
 * La capa visual sigue el sistema gamificado: tarjeta de consigna, escenario de
 * conteo, pizarra, respuesta grande y boton 3D de comprobacion.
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
            .background(HaruBackground)
            .padding(horizontal = HaruDimens.SpaceLg)
            .padding(top = HaruDimens.SpaceSm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ProgressChip(
            levelId = exercise.levelId.raw,
            solved = state.solvedInLesson,
            total = state.lessonTotal,
        )
        Spacer(Modifier.height(HaruDimens.SpaceMd))
        PromptCard(
            prompt = exercise.prompt,
            goal = state.levelGoal,
        )

        Spacer(Modifier.height(HaruDimens.SpaceMd))
        Box(
            Modifier
                .fillMaxWidth()
                .height(HaruDimens.VisualStageHeight)
                .clip(RoundedCornerShape(HaruDimens.CardRadius))
                .background(HaruBlueSoft)
                .border(2.dp, HaruBlue.copy(alpha = 0.20f), RoundedCornerShape(HaruDimens.CardRadius))
                .qaTag("stage_area"),
        ) {
            ProceduralVisual(
                exercise.visual,
                onObjectTapped = onObjectTapped,
                onStageElementTapped = onStageElementTapped,
            )
        }

        Spacer(Modifier.height(HaruDimens.SpaceMd))
        Box(
            Modifier
                .fillMaxWidth()
                .height(HaruDimens.TracingHeight)
                .clip(RoundedCornerShape(HaruDimens.CardRadius))
                .background(Color.White)
                .border(2.dp, HaruLocked, RoundedCornerShape(HaruDimens.CardRadius))
                .qaTag("tracing_canvas_box"),
        ) {
            TracingCanvas(
                scaffold = exercise.scaffold,
                expectedSymbol = exercise.expectedResult,
                clearSignal = state.clearSignal,
                modifier = Modifier.fillMaxSize(),
                onStrokesChanged = presenter::onStrokes,
                onFingerMove = presenter::onFinger,
                onStrokeEnd = presenter::onStrokeEnd,
            )
        }

        Spacer(Modifier.height(HaruDimens.SpaceMd))
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SignToggle(
                active = state.signNegative,
                onToggle = presenter::toggleSign,
            )
            Spacer(Modifier.width(HaruDimens.SpaceSm))
            OutlinedTextField(
                value = state.answer,
                onValueChange = presenter::onAnswerChanged,
                label = { Text("Tu respuesta") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                shape = RoundedCornerShape(HaruDimens.CardRadius),
                textStyle = androidx.compose.ui.text.TextStyle(
                    color = HaruInk,
                    fontSize = HaruType.Answer,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightInAnswer()
                    .qaTag("recognized_answer_text"),
            )
        }

        Spacer(Modifier.height(HaruDimens.SpaceMd))
        Row(Modifier.fillMaxWidth()) {
            BoxWeighted {
                Duolingo3DButton(
                    text = "Limpiar",
                    onClick = presenter::clear,
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFFE5E5E5),
                    shadowColor = Color(0xFFC7C7C7),
                    fontSize = 16,
                    height = HaruDimens.TouchTarget + 8.dp,
                    qaLabel = "btn_clear_canvas",
                )
            }
            Spacer(Modifier.width(HaruDimens.SpaceMd))
            BoxWeighted {
                Duolingo3DButton(
                    text = if (state.busy) "Haru piensa…" else "Comprobar",
                    onClick = presenter::check,
                    modifier = Modifier.fillMaxWidth(),
                    color = HaruGreen,
                    enabled = !state.busy && state.answer.isNotBlank(),
                    fontSize = 18,
                    height = HaruDimens.TouchTarget + 8.dp,
                    qaLabel = "btn_check_answer",
                )
            }
        }

        state.result?.let { result ->
            Spacer(Modifier.height(HaruDimens.SpaceMd))
            FeedbackCard(
                correct = result.correct,
                explanation = result.explanation,
                lessonCompleted = state.lessonCompleted,
                solved = state.solvedInLesson,
                total = state.lessonTotal,
            )
        }

        state.tutorReply?.let { reply ->
            Spacer(Modifier.height(HaruDimens.SpaceMd))
            HaruSpeechBubble(
                text = reply.text,
                title = "Haru te explica",
                mood = if (state.result?.correct == true) HaruFaceMood.CHEER else HaruFaceMood.CURIOUS,
            )
        }

        Spacer(Modifier.height(HaruDimens.SpaceMd))
        Row(Modifier.fillMaxWidth()) {
            BoxWeighted {
                Duolingo3DButton(
                    text = "Pista",
                    onClick = presenter::requestHint,
                    modifier = Modifier.fillMaxWidth(),
                    color = HaruBlue,
                    shadowColor = HaruBlue.copy(red = 0.10f, green = 0.55f, blue = 0.78f),
                    fontSize = 16,
                    height = HaruDimens.TouchTarget,
                    qaLabel = "btn_hint",
                )
            }
            Spacer(Modifier.width(HaruDimens.SpaceMd))
            BoxWeighted {
                Duolingo3DButton(
                    text = "Laboratorio",
                    onClick = onOpenLab,
                    modifier = Modifier.fillMaxWidth(),
                    color = HaruYellow,
                    shadowColor = Color(0xFFE5B400),
                    fontSize = 16,
                    height = HaruDimens.TouchTarget,
                    qaLabel = "btn_open_lab",
                )
            }
        }

        if (state.result?.correct == true && !state.lessonCompleted) {
            Spacer(Modifier.height(HaruDimens.SpaceMd))
            Duolingo3DButton(
                text = "Siguiente reto",
                onClick = presenter::nextAttempt,
                modifier = Modifier.fillMaxWidth(),
                color = HaruGreen,
                fontSize = 18,
                height = 58.dp,
                qaLabel = "btn_next_attempt",
            )
        }
        Spacer(Modifier.height(HaruDimens.SpaceLg))
    }
}

@Composable
private fun ProgressChip(levelId: String, solved: Int, total: Int) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(HaruBlueSoft)
            .padding(horizontal = HaruDimens.SpaceLg, vertical = HaruDimens.SpaceSm)
            .qaTag("progress_text"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HaruAvatarBubble(
            size = HaruDimens.AvatarSmall,
            mood = HaruFaceMood.HAPPY,
            description = "Haru",
        )
        Spacer(Modifier.width(HaruDimens.SpaceSm))
        Column {
            Text(
                text = "NIVEL $levelId",
                color = HaruBlue,
                fontSize = HaruType.Caption,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "$solved de $total aciertos",
                color = HaruInk,
                fontSize = HaruType.Label,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun PromptCard(prompt: String, goal: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(HaruDimens.CardRadius))
            .background(Color.White)
            .border(2.dp, HaruLocked, RoundedCornerShape(HaruDimens.CardRadius))
            .padding(HaruDimens.SpaceLg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = prompt,
            color = HaruInk,
            fontSize = HaruType.Title,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
        )
        if (goal.isNotBlank()) {
            Spacer(Modifier.height(HaruDimens.SpaceXs))
            Text(
                text = goal,
                color = HaruBlue,
                fontSize = HaruType.Caption,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun FeedbackCard(
    correct: Boolean,
    explanation: String,
    lessonCompleted: Boolean,
    solved: Int,
    total: Int,
) {
    val container = if (correct) HaruGreenSoft else HaruWarmSoft
    val accent = if (correct) HaruGreen else HaruCoralShadow
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(HaruDimens.CardRadius))
            .background(container)
            .border(2.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(HaruDimens.CardRadius))
            .padding(HaruDimens.SpaceLg)
            .qaTag("result_feedback"),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .size(HaruDimens.TouchTarget)
                .clip(RoundedCornerShape(HaruDimens.KeyRadius))
                .background(accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            HaruIcon(
                glyph = if (correct) HaruGlyph.CHECK else HaruGlyph.CROSS,
                tint = accent,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.width(HaruDimens.SpaceMd))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (correct) "¡Muy bien!" else "Casi, casi…",
                color = accent,
                fontSize = HaruType.Subtitle,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = explanation,
                color = HaruInk,
                fontSize = HaruType.Body,
                modifier = Modifier.padding(top = HaruDimens.SpaceXs),
            )
            Text(
                text = if (lessonCompleted) {
                    "¡Nivel superado! El siguiente nodo ya está abierto."
                } else {
                    "Aciertos en este nivel: $solved de $total."
                },
                color = HaruTextMuted,
                fontSize = HaruType.Caption,
                modifier = Modifier.padding(top = HaruDimens.SpaceXs),
            )
        }
    }
}

@Composable
private fun SignToggle(active: Boolean, onToggle: () -> Unit) {
    Duolingo3DButton(
        text = "±",
        onClick = onToggle,
        color = if (active) HaruCoral else Color.White,
        shadowColor = if (active) HaruCoralShadow else HaruLocked,
        fontSize = 22,
        height = HaruDimens.TouchTarget + 28.dp,
        cornerRadius = HaruDimens.KeyRadius,
        qaLabel = "btn_minus_sign",
    )
}

@Composable
private fun RowScope.BoxWeighted(content: @Composable () -> Unit) {
    Box(Modifier.weight(1f)) { content() }
}

/** Fuerza la altura tactil de la respuesta sin repetir dp magicos. */
private fun Modifier.heightInAnswer(): Modifier = this.height(HaruDimens.TouchTarget + 28.dp)
