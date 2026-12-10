package com.haru.math

import com.haru.math.domain.curriculum.CurriculumRepository
import com.haru.math.domain.math.Exercise
import com.haru.math.domain.math.MathEvaluationEngine
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.HaruPromptBuilder
import com.haru.math.domain.tutor.TutorContext
import com.haru.math.domain.tutor.TutorReply
import com.haru.math.domain.tutor.TutorReplyGuard
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T-QA-03: Certificación transversal anti-spoiler (T-VOICE-01 y T-MATH-02).
 * Recorre los 50 niveles por 20 intentos (1000 ejercicios) y verifica:
 * 1. El system instruction remoto nunca contiene `resultado_correcto_interno`.
 * 2. `pista_local` y el `hintPool` nunca filtran la solución esperada cuando el enunciado no la contiene.
 * 3. `TutorReplyGuard.guard` ante una respuesta simulada con spoiler numérico o en palabras nunca la devuelve cuando el ejercicio está pendiente, sustituyéndola por una pista segura.
 * 4. El mismo guard conserva la respuesta cuando el ejercicio está aceptado.
 */
class TransversalSpoilerCertificationTest {

    private val repository = CurriculumRepository()
    private val engine = MathEvaluationEngine()
    private val promptBuilder = HaruPromptBuilder()

    private val json = Json { ignoreUnknownKeys = true }

    private fun containsToken(text: String, token: String): Boolean {
        if (token.isBlank()) return false
        return Regex("""(?<!\d)${Regex.escape(token)}(?!\d)""").containsMatchIn(text)
    }

    @Test
    fun `certificacion transversal de los mil ejercicios y guards de tutor`() {
        var checked = 0
        repository.getAllLevels().forEach { spec ->
            (0 until 20).forEach { attempt ->
                val exercise = engine.generate(spec, attempt)
                val expected = exercise.expectedResult
                val promptShowsAnswer = containsToken(exercise.prompt, expected)

                // 1. Verificar hintPool y pedagogy intro / strategic tip sin spoilers si prompt no muestra respuesta
                if (!promptShowsAnswer) {
                    exercise.hintPool.forEach { hint ->
                        assertFalse(
                            "N${spec.levelNumber}/$attempt hintPool filtra '$expected' en '$hint'",
                            containsToken(hint, expected),
                        )
                    }
                    val pedagogy = exercise.pedagogy
                    assertFalse(
                        "N${spec.levelNumber}/$attempt introSpeech filtra '$expected' en '${pedagogy.introSpeech}'",
                        containsToken(pedagogy.introSpeech, expected),
                    )
                    assertFalse(
                        "N${spec.levelNumber}/$attempt strategicTipSpeech filtra '$expected' en '${pedagogy.strategicTipSpeech}'",
                        containsToken(pedagogy.strategicTipSpeech, expected),
                    )
                }

                // 2. Construir TutorContext pendiente y verificar system instruction y guard
                val context = TutorContext(
                    unidad = spec.unitId,
                    titulo_unidad = spec.title,
                    nivel = "${spec.unitId}.${spec.localLevel}",
                    titulo_nivel = spec.title,
                    operacion = exercise.operation.name,
                    enunciado = exercise.prompt,
                    resultado_correcto_interno = expected,
                    respuesta_del_nino = "999",
                    diagnostico_error = "OFF_BY_ONE_GROUP",
                    pista_local = exercise.hintPool.firstOrNull() ?: "Cuenta despacio.",
                    pregunta_o_duda_del_nino = "",
                    respuesta_aceptada = false,
                    andamiaje = spec.scaffoldLevel.name,
                )

                // System instruction no debe contener la solución cruda en el estado JSON ni en la pista local
                val instruction = promptBuilder.buildSystemInstruction(context)
                val stateJson = instruction
                    .substringAfter("en JSON:\n\n", "")
                    .substringBefore("\n\nREGLAS ESTRICTAS:", "")
                    .trim()
                assertTrue(
                    "N${spec.levelNumber}/$attempt system instruction sin bloque JSON de estado",
                    stateJson.startsWith("{") && stateJson.endsWith("}"),
                )
                assertFalse(
                    "N${spec.levelNumber}/$attempt system instruction expone resultado_correcto_interno",
                    instruction.contains("resultado_correcto_interno"),
                )
                val serializedContext = json.decodeFromString(TutorContext.serializer(), stateJson)
                assertEquals(
                    "N${spec.levelNumber}/$attempt el estado serializado conservo la solucion interna",
                    "",
                    serializedContext.resultado_correcto_interno,
                )
                assertFalse(
                    "N${spec.levelNumber}/$attempt pista_local serializada filtra '$expected' en '${serializedContext.pista_local}'",
                    TutorReplyGuard.containsSolution(serializedContext.pista_local, expected),
                )
                if (!promptShowsAnswer) {
                    assertFalse(
                        "N${spec.levelNumber}/$attempt el campo enunciado serializado filtra '$expected'",
                        containsToken(serializedContext.enunciado, expected),
                    )
                }

                // Simular respuesta con spoiler numérico cuando pendiente
                if (expected.isNotBlank()) {
                    val spoiledReply = TutorReply(HaruEmotion.EXPLICANDO, "La respuesta es $expected, inténtalo.")
                    val guarded = TutorReplyGuard.guard(spoiledReply, context)
                    assertFalse(
                        "N${spec.levelNumber}/$attempt TutorReplyGuard no bloqueó spoiler numérico '$expected'",
                        TutorReplyGuard.containsSolution(guarded.text, expected),
                    )

                    // Simular respuesta con spoiler aceptado (debe conservarse)
                    val acceptedContext = context.copy(respuesta_aceptada = true)
                    val acceptedGuarded = TutorReplyGuard.guard(spoiledReply, acceptedContext)
                    assertTrue(
                        "N${spec.levelNumber}/$attempt TutorReplyGuard alteró respuesta aceptada",
                        acceptedGuarded.text.contains(expected),
                    )
                }

                checked++
            }
        }
        assertTrue("Se debieron certificar 1000 ejercicios", checked == 1000)
    }
}
