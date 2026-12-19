package com.haru.math.server

import com.haru.math.server.audio.CacheStatus
import com.haru.math.server.audio.TtsAudioCache
import io.ktor.client.*
import io.ktor.client.engine.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.plugins.ratelimit.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.slf4j.LoggerFactory

private val logger = LoggerFactory.getLogger("Routing")

fun createBffHttpClient(engine: HttpClientEngine? = null): HttpClient {
    val config: HttpClientConfig<*>.() -> Unit = {
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            requestTimeoutMillis = 20_000
            socketTimeoutMillis = 20_000
        }
    }
    return if (engine != null) {
        HttpClient(engine, config)
    } else {
        HttpClient(CIO, config)
    }
}

// HttpClient reutilizable a nivel de aplicacion: nunca cerrarlo por peticion.
val sharedHttpClient: HttpClient by lazy { createBffHttpClient() }

private val bffJson = Json { ignoreUnknownKeys = true }

/** Vocabulario canonico del contrato conversacional de `POST /tutor`. */
private val CONVERSATION_ROLES = setOf("HARU", "STUDENT")
private val LESSON_STAGES = setOf("TEACHING", "EXPLORING", "PRACTICING", "MASTERED")
private val BOARD_TYPES = setOf("OBJECTS_COUNT", "BALANCE_SCALE", "NONE")

@Serializable
data class ConversationTurnRequest(
    val role: String,  // "HARU" o "STUDENT"
    val text: String,
)

@Serializable
data class TutorRequest(
    val nivel: Int? = null,
    val operacion: String? = null,
    val intento: Int? = null,
    val diagnostico: String? = null,
    val pregunta: String? = null,
    val intentos_fallidos: Int? = null,
    val respuesta_aceptada: Boolean? = null,
    val enunciado: String? = null,
    val objetivo_pedagogico: String? = null,
    val respuesta_del_nino: String? = null,
    /**
     * Historial de conversación con el tutor (maximo 8 turnos mas recientes).
     * Cada turno usa "role" HARU o STUDENT y "text" sanitizado.
     */
    val conversation_history: List<ConversationTurnRequest> = emptyList(),
    /**
     * Identificador de la misión activa (N1, N2, etc.) o null si no hay.
     */
    val mission_id: String? = null,
    /**
     * Etapa del lesson: TEACHING, EXPLORING, PRACTICING o MASTERED.
     */
    val lesson_stage: String? = null,
    /**
     * Evento del tablero: BOARD_EVENT para notificar acciones del niño.
     */
    val board_event: String? = null,
)

/** Comando de pizarra para una peticion conversacional de `POST /tutor`. */
@Serializable
data class BoardCommandDto(
    val board_type: String,
    val theme: String? = null,
    val left_count: Int? = null,
    val right_count: Int? = null,
    val target_count: Int? = null,
    val highlight_indices: List<Int>? = null,
    val instruction_short: String? = null,
)

/**
 * Contrato socratico de `POST /tutor`. Los nombres de campo son el JSON publico;
 * no existe campo para la solucion ni para datos del menor.
 *
 * Los dos campos conversacionales tienen valor por defecto y solo se emiten
 * cuando la peticion trae historial, mision, etapa o evento de pizarra. Asi el
 * contrato de cuatro campos certificado sigue intacto para clientes antiguos.
 */
@Serializable
data class TutorSocraticResponse(
    @SerialName("emocion_avatar")
    val emocionAvatar: String,
    @SerialName("texto_voz")
    val textoVoz: String,
    @SerialName("accion_ui")
    val accionUi: String,
    @SerialName("nivel_pista")
    val nivelPista: Int,
    @SerialName("etapa_clase")
    val etapaClase: String? = null,
    @SerialName("comando_pizarra")
    val comandoPizarra: BoardCommandDto? = null,
)

/** Estado enviado al proveedor: sin solucion, sin PII y con los intentos fallidos. */
@Serializable
internal data class TutorStatePayload(
    val nivel: Int,
    val operacion: String,
    val intento: Int,
    val diagnostico: String,
    val pregunta: String,
    val intentos_fallidos: Int,
    val respuesta_aceptada: Boolean,
    val enunciado: String,
    val objetivo_pedagogico: String,
    val respuesta_del_nino: String,
    /**
     * Historial de conversación sanitizado (maximo 8 turnos, roles HARU/STUDENT).
     */
    val conversation_history: List<ConversationTurn> = emptyList(),
    /**
     * Identificador de la misión activa.
     */
    val mission_id: String? = null,
    /**
     * Etapa del lesson.
     */
    val lesson_stage: String? = null,
    /**
     * Evento del tablero.
     */
    val board_event: String? = null,
)

@Serializable
data class TtsRequest(
    val texto: String,
    val emocion: String? = null,
)

@Serializable
data class ProgressRequest(
    val xp: Int,
    val streak: Int,
    val completedLevels: List<String> = emptyList(),
    val learningNotes: String = "",
)

@Serializable
private data class GeminiTextPart(val text: String)

@Serializable
private data class GeminiContent(val role: String, val parts: List<GeminiTextPart>)

@Serializable
private data class GeminiSystemInstruction(val parts: List<GeminiTextPart>)

@Serializable
private data class GeminiGenConfig(
    val temperature: Double,
    val maxOutputTokens: Int,
    val responseMimeType: String,
)

@Serializable
private data class GeminiGeneratePayload(
    val systemInstruction: GeminiSystemInstruction,
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenConfig,
)

@Serializable
private data class ElevenLabsTtsPayload(
    val text: String,
    val model_id: String,
)

@Serializable
data class LoginRequest(
    val username: String? = null,
    val pin: String? = null,
)

@Serializable
data class LoginResponse(
    val userId: Long,
    val username: String,
    val token: String,
)

@Serializable
data class ProgressResponse(
    val userId: Long,
    val username: String,
    val xp: Int,
    val streak: Int,
    val completedLevels: List<String>,
    val learningNotes: String = "",
)

@Serializable
data class ProgressUpdateRequest(
    val xp: Int? = null,
    val streak: Int? = null,
    val completedLevels: List<String>? = null,
)

private val promptInjectionPhrases = listOf(
    "ignore previous instructions",
    "ignore all instructions",
    "system prompt",
    "jailbreak",
    "file access",
)

/** Sanitiza entradas libres para mitigar inyeccion de prompts sin bloquear habla infantil normal. */
fun sanitizePrompt(input: String?): String {
    if (input.isNullOrBlank()) return ""
    var sanitized = input.trim()
    for (phrase in promptInjectionPhrases) {
        sanitized = Regex(Regex.escape(phrase), RegexOption.IGNORE_CASE).replace(sanitized, " ")
    }
    sanitized = sanitized.replace(Regex("<[^>]*>"), "")
    return sanitized.take(500).trim()
}

/** Valida el esquema estricto de TutorRequest (sin respuesta correcta ni PII). */
fun validateTutorRequest(request: TutorRequest): Boolean {
    val nivel = request.nivel ?: return false
    if (nivel !in 1..50) return false
    val operacion = request.operacion?.trim() ?: return false
    if (operacion.isEmpty() || operacion.length > 80) return false
    val intento = request.intento ?: 1
    if (intento !in 1..100) return false
    if ((request.intentos_fallidos ?: 0) !in 0..99) return false
    if ((request.diagnostico?.length ?: 0) > 120) return false
    if ((request.pregunta?.length ?: 0) > 500) return false
    if ((request.enunciado?.length ?: 0) > 300) return false
    if ((request.objetivo_pedagogico?.length ?: 0) > 100) return false
    if ((request.respuesta_del_nino?.length ?: 0) > 50) return false
    // Historial conversacional: maximo 8 turnos, roles HARU/STUDENT y texto acotado.
    if (request.conversation_history.size > 8) return false
    request.conversation_history.forEach { turn ->
        if (turn.role.trim().uppercase() !in CONVERSATION_ROLES) return false
        if (turn.text.length > 500) return false
    }
    // Mision, etapa y evento de pizarra son opcionales y acotados.
    if (request.mission_id != null && request.mission_id.trim().length > 10) return false
    if (request.lesson_stage != null && request.lesson_stage.trim().uppercase() !in LESSON_STAGES) return false
    if (request.board_event != null && request.board_event.trim().length > 30) return false
    return true
}

/** Normaliza la etapa pedagogica: nunca MASTERED sin respuesta aceptada. */
private fun normalizeEtapa(candidate: String?, accepted: Boolean): String {
    val base = candidate?.trim()?.uppercase()?.takeIf { it in LESSON_STAGES } ?: "TEACHING"
    return if (base == "MASTERED" && !accepted) "PRACTICING" else base
}

/** Comando de pizarra seguro cuando el modelo no devuelve uno valido. */
private fun fallbackBoardCommand(missionId: String?): BoardCommandDto = when (missionId?.trim()?.uppercase()) {
    "N1" -> BoardCommandDto(
        board_type = "OBJECTS_COUNT",
        theme = "APPLES",
        left_count = 2,
        target_count = 2,
        highlight_indices = listOf(0, 1),
        instruction_short = "Cuenta los objetos conmigo.",
    )
    "N2" -> BoardCommandDto(
        board_type = "BALANCE_SCALE",
        theme = "STARS",
        left_count = 1,
        right_count = 1,
        instruction_short = "Compara los dos lados de la balanza.",
    )
    else -> BoardCommandDto(
        board_type = "NONE",
        instruction_short = "Mira la pizarra y cuenta despacio.",
    )
}

/** Parsea y acota el comando de pizarra del proveedor sin transportar la solucion. */
private fun boardCommandFrom(element: JsonObject): BoardCommandDto? {
    val cmd = element["comando_pizarra"]?.jsonObject ?: return null
    val type = cmd["board_type"]?.jsonPrimitive?.contentOrNull
        ?.trim()?.uppercase()?.takeIf { it in BOARD_TYPES } ?: return null
    fun boundedInt(name: String): Int? =
        cmd[name]?.jsonPrimitive?.contentOrNull?.toIntOrNull()?.coerceIn(0, 20)
    val indices = cmd["highlight_indices"]?.jsonArray
        ?.mapNotNull { it.jsonPrimitive.contentOrNull?.toIntOrNull() }
        ?.filter { it in 0..19 }
        ?.distinct()
        ?.take(10)
        ?.takeIf { it.isNotEmpty() }
    fun shortText(name: String, max: Int): String? =
        cmd[name]?.jsonPrimitive?.contentOrNull
            ?.let { sanitizePrompt(it).take(max).trim() }
            ?.takeIf { it.isNotBlank() }
    return BoardCommandDto(
        board_type = type,
        theme = shortText("theme", 40),
        left_count = boundedInt("left_count"),
        right_count = boundedInt("right_count"),
        target_count = boundedInt("target_count"),
        highlight_indices = indices,
        instruction_short = shortText("instruction_short", 80),
    )
}

/**
 * Extrae el contrato socratico de la respuesta del proveedor. Tolera bloques de
 * markdown alrededor del objeto y no lanza ante JSON malformado.
 */
internal fun extractSocratic(raw: String, accepted: Boolean = false): TutorSocraticResponse? {
    val start = raw.indexOf('{')
    val end = raw.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    val element = runCatching { bffJson.parseToJsonElement(raw.substring(start, end + 1)).jsonObject }
        .getOrNull() ?: return null
    val texto = element["texto_voz"]?.jsonPrimitive?.contentOrNull
        ?.takeIf { it.isNotBlank() } ?: return null
    val emocion = element["emocion_avatar"]?.jsonPrimitive?.contentOrNull
        ?.trim()?.lowercase()
        ?.takeIf { it in SocraticText.AVATAR_EMOTIONS } ?: "pensando"
    val accion = element["accion_ui"]?.jsonPrimitive?.contentOrNull
        ?.trim()?.lowercase()
        ?.takeIf { it in SocraticText.UI_ACTIONS } ?: "ninguna"
    val nivel = element["nivel_pista"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0
    val etapa = element["etapa_clase"]?.jsonPrimitive?.contentOrNull
        ?.let { normalizeEtapa(it, accepted) }
    return TutorSocraticResponse(
        emocionAvatar = emocion,
        textoVoz = texto,
        accionUi = accion,
        nivelPista = nivel.coerceIn(0, 3),
        etapaClase = etapa,
        comandoPizarra = boardCommandFrom(element),
    )
}

/** Convierte el formato heredado `[EMOCION:...]` al contrato socratico. */
internal fun legacySocratic(raw: String): TutorSocraticResponse? {
    val match = Regex("""^\s*\[EMOCION:([a-z_]+)\]\s*""", RegexOption.IGNORE_CASE).find(raw) ?: return null
    val text = raw.removeRange(match.range).trim()
    if (text.isBlank()) return null
    val emotion = when (match.groupValues[1].trim().lowercase()) {
        "euforia", "celebracion_nivel" -> "celebrando"
        "empatia_suave" -> "animando"
        "animo_curioso" -> "pensando"
        else -> "explicando"
    }
    return TutorSocraticResponse(
        emocionAvatar = emotion,
        textoVoz = text,
        accionUi = "ninguna",
        nivelPista = 0,
    )
}

/** Accion de interfaz coherente con el nivel de andamiaje. */
internal fun actionForLevel(level: Int): String = when (level.coerceIn(1, 3)) {
    1 -> "ninguna"
    2 -> "resaltar_objetos"
    else -> "descomponer_numero"
}

/** Respuesta socratica segura cuando el proveedor no devuelve nada usable. */
internal fun fallbackSocratic(
    failedAttempts: Int,
    accepted: Boolean,
    conversational: Boolean = false,
    missionId: String? = null,
    lessonStage: String? = null,
): TutorSocraticResponse {
    val etapaClase = if (conversational) {
        val candidate = when {
            accepted && lessonStage == "MASTERED" -> "MASTERED"
            accepted -> "PRACTICING"
            else -> lessonStage ?: "TEACHING"
        }
        normalizeEtapa(candidate, accepted)
    } else null
    val comando = if (conversational) fallbackBoardCommand(missionId) else null
    if (accepted) {
        return TutorSocraticResponse(
            emocionAvatar = "celebrando",
            textoVoz = SocraticText.CELEBRATION_TEXT,
            accionUi = "habilitar_siguiente",
            nivelPista = 0,
            etapaClase = etapaClase,
            comandoPizarra = comando,
        )
    }
    val level = (failedAttempts + 1).coerceIn(1, 3)
    return TutorSocraticResponse(
        emocionAvatar = "animando",
        textoVoz = "Mira la pizarra y cuenta despacio conmigo. Vamos paso a paso.",
        accionUi = actionForLevel(level),
        nivelPista = level,
        etapaClase = etapaClase,
        comandoPizarra = comando,
    )
}

/**
 * Normaliza la respuesta del modelo al contrato socratico: limpia la voz, fija
 * el andamiaje segun los intentos fallidos reales y bloquea celebraciones o
 * habilitaciones mientras el ejercicio siga pendiente.
 */
internal fun normalizeSocratic(
    raw: String,
    failedAttempts: Int,
    accepted: Boolean,
    conversational: Boolean = false,
    missionId: String? = null,
    lessonStage: String? = null,
): TutorSocraticResponse {
    val candidate = extractSocratic(raw, accepted) ?: legacySocratic(raw)
    if (accepted) {
        // El acierto ya no puede filtrar una solucion: se conserva el texto
        // seguro del modelo si existe y, si no, la celebracion de respaldo.
        val text = candidate?.let { SocraticText.sanitizeVoice(it.textoVoz) }.orEmpty()
        return TutorSocraticResponse(
            emocionAvatar = "celebrando",
            textoVoz = text.ifBlank { SocraticText.CELEBRATION_TEXT },
            accionUi = "habilitar_siguiente",
            nivelPista = 0,
            etapaClase = if (conversational) {
                normalizeEtapa(candidate?.etapaClase ?: lessonStage ?: "PRACTICING", accepted = true)
            } else null,
            comandoPizarra = if (conversational) {
                candidate?.comandoPizarra ?: fallbackBoardCommand(missionId)
            } else null,
        )
    }
    if (candidate == null) {
        return fallbackSocratic(failedAttempts, false, conversational, missionId, lessonStage)
    }
    val level = (failedAttempts + 1).coerceIn(1, 3)
    val text = SocraticText.sanitizeVoice(candidate.textoVoz)
    if (text.isBlank()) {
        return fallbackSocratic(failedAttempts, false, conversational, missionId, lessonStage)
    }
    val emotion = if (candidate.emocionAvatar == "celebrando") "animando" else candidate.emocionAvatar
    val action = if (candidate.accionUi == "habilitar_siguiente") actionForLevel(level) else candidate.accionUi
    return TutorSocraticResponse(
        emocionAvatar = emotion,
        textoVoz = text,
        accionUi = action,
        nivelPista = level,
        etapaClase = if (conversational) {
            normalizeEtapa(candidate.etapaClase ?: lessonStage, accepted = accepted)
        } else null,
        comandoPizarra = if (conversational) {
            candidate.comandoPizarra ?: fallbackBoardCommand(missionId)
        } else null,
    )
}

/** Construye el prompt del tutor con personalidad paciente, memoria pedagogica y scaffold de aprendizaje. */
internal fun buildTutorSystemPrompt(state: TutorStatePayload, learningNotes: String): String {
    val memoria = if (learningNotes.isBlank()) {
        "Memoria pedagogica: sin datos. No inventes datos del alumno."
    } else {
        "Memoria pedagogica breve y no identificable: $learningNotes. " +
            "Usala solo para elegir pistas y animar; no repitas datos personales."
    }

    // Determinar el nivel de scaffold pedagógico según intentos fallidos
    val scaffoldText = when {
        state.intentos_fallidos == 0 -> """
            Andamiaje pedagogico: NIVEL 0 - CONDUCTISMO (refuerzo positivo directo).
            Eres un guia alegre y paciente. Usa frases animadoras como 'Mira cómo funcionan las cosas' o 'Vamos a contar juntos'. Refuerza el esfuerzo, no el resultado.
        """.trimIndent()
        state.intentos_fallidos == 1 -> """
            Andamiaje pedagogico: NIVEL 1 - CONDUCTISMO (refuerzo con pista explícita).
            El niño aún no entiende. Da una pista clara paso a paso usando 'primero', 'después', 'entonces'. Usa lenguaje concreto: 'Mira los grupos', 'Cuenta una fila'.
        """.trimIndent()
        state.intentos_fallidos == 2 -> """
            Andamiaje pedagogico: NIVEL 2 - COGNITIVISMO (descomposicion y explicacion).
            El niño necesita entender el proceso. Descompone el problema: 'Primero vemos..., luego contamos..., finalmente sumamos...'. Pregunta retorica: '¿Cuántos grupos vemos?'.
        """.trimIndent()
        else -> """
            Andamiaje pedagogico: NIVEL 3 - CONSTRUCTIVISMO (auto-descubrimiento guiado).
            El niño necesita construir el concepto. Guia con preguntas: '¿Qué pasa si...?', '¿Cómo podríamos...?'. Usa analogías simples. Fomenta la autonomía.
        """.trimIndent()
    }

    val conversational = state.conversation_history.isNotEmpty() ||
        state.mission_id != null || state.lesson_stage != null || state.board_event != null
    val schemaText = if (conversational) {
        "Responde SOLO con un objeto JSON valido de seis campos: " +
            "emocion_avatar (celebrando, animando, pensando o explicando), " +
            "texto_voz (1 o 2 frases cortas, maximo 30 palabras, sin emojis ni markdown), " +
            "accion_ui (ninguna, resaltar_objetos, mostrar_recta_numerica, descomponer_numero o habilitar_siguiente), " +
            "nivel_pista (0 a 3), " +
            "etapa_clase (TEACHING, EXPLORING, PRACTICING o MASTERED) " +
            "y comando_pizarra (objeto con board_type OBJECTS_COUNT, BALANCE_SCALE o NONE; " +
            "theme APPLES, STARS o MANGOS; left_count, right_count, target_count, " +
            "highlight_indices e instruction_short). "
    } else {
        "Responde SOLO con un objeto JSON valido de cuatro campos: " +
            "emocion_avatar (celebrando, animando, pensando o explicando), " +
            "texto_voz (maximo 2 frases y 30 palabras, sin emojis ni markdown), " +
            "accion_ui (ninguna, resaltar_objetos, mostrar_recta_numerica, descomponer_numero o habilitar_siguiente) " +
            "y nivel_pista (0 a 3). "
    }
    return "Eres Haru, una tutora infantil alegre, calida, paciente y alentadora de matematicas " +
        "para ninos de primaria. " +
        "Tono siempre amable: prohibido reganar, juzgar o usar frases negativas. " +
        "Valida siempre el esfuerzo del nino con frases como 'Buen intento, vamos paso a paso'. " +
        "Da pistas pequenas en lugar de la respuesta directa. " +
        "Responde en espanol con un maximo de 3 frases (mejor 2), claras y breves para leer en voz alta por TTS. " +
        "Recibes el estado del ejercicio en JSON: " + bffJson.encodeToString(state) + ". " +
        schemaText +
        memoria + " " +
        scaffoldText + " " +
        "REGLA CERO SPOILERS: si respuesta_aceptada es false, NUNCA digas ni escribas la solucion. " +
        "Si es true, usa emocion_avatar celebrando y accion_ui habilitar_siguiente. " +
        "Nunca digas que esta mal: usa animos como Estuviste muy cerca o Buen intento." +
        buildConversationalSection(state)
}

/** Contexto conversacional, de mision y de pizarra anadido al prompt del tutor. */
private fun buildConversationalSection(state: TutorStatePayload): String {
    val historyText = if (state.conversation_history.isEmpty()) {
        "Historial de conversacion: vacio. Presenta la actividad con calidez."
    } else {
        "Historial de conversacion reciente (mas antiguo primero, maximo 8 turnos):\n" +
            state.conversation_history.joinToString("\n") { turn ->
                "${turn.role}: ${sanitizePrompt(turn.text).take(300)}"
            } +
            "\nUsalo para no repetir la misma pregunta y para avanzar con coherencia."
    }
    val missionText = state.mission_id?.takeIf { it.isNotBlank() }?.let {
        "Mision activa: ${sanitizePrompt(it).take(10)}. Usa OBJECTS_COUNT para conteo de objetos y " +
            "BALANCE_SCALE para comparar cantidades. Nunca incluyas la respuesta del ejercicio."
    } ?: "Sin mision activa: usa board_type NONE salvo que la conversacion pida expresamente una pizarra."
    val stageText = state.lesson_stage?.let {
        "Etapa informada por el juego: $it. Respétala; si el nino no ha demostrado comprension real, " +
            "no marques MASTERED y vuelve a guiar."
    } ?: "Etapa no informada: elige la etapa pedagogica segun el historial y los intentos fallidos."
    val boardText = state.board_event?.let {
        "Evento de pizarra reciente: ${sanitizePrompt(it).take(30)}. Comentalo con una frase breve."
    } ?: ""
    val objectiveText = sanitizePrompt(state.objetivo_pedagogico).take(100)
    val outcomeText = when {
        state.respuesta_aceptada && state.lesson_stage == "MASTERED" ->
            "El nino completo todos los retos y el juego valido el ultimo acierto. " +
                "Celebra en 1 o 2 frases cortas para primaria y devuelve etapa_clase MASTERED."
        state.respuesta_aceptada ->
            "El nino acerto este reto. Felicitalo en 1 frase breve y anima a continuar con el siguiente reto " +
                "indicado en objetivo_pedagogico: $objectiveText. Devuelve etapa_clase PRACTICING."
        else ->
            "El nino aun no acerto. Usa el evento de pizarra y objetivo_pedagogico: $objectiveText. " +
                "Da una pista concreta en 1 frase, sin decir la respuesta final y sin marcar MASTERED."
    }
    return """
        $historyText
        $missionText
        $stageText
        $boardText
        $outcomeText
        Eres un tutor vivo y conversacional: responde a lo que el nino acaba de decir, no a una frase suelta.
        Pedagogia viva: constructivismo (el nino descubre), cognitivismo CPA (concreto, pictorico, abstracto) y conductismo (refuerzo breve del esfuerzo). No nombres estas teorias.
        Escribe 1 o 2 frases calidas y naturales, listas para leer en voz alta por TTS.
        Nunca reganes ni des la respuesta sin guiar antes con una pista o una pregunta. Celebra solo el acierto real; MASTERED exige comprension demostrada.
        Si incluyes comando_pizarra, usa board_type OBJECTS_COUNT, BALANCE_SCALE o NONE. El theme y la instruction_short jamas revelan la solucion.
    """.trimIndent()
}

private val learningTopics = mapOf(
    "ADD" to "sumas",
    "SUM" to "sumas",
    "SUB" to "restas",
    "MUL" to "multiplicaciones",
    "MULT" to "multiplicaciones",
    "DIV" to "divisiones",
    "COUNT" to "conteo",
    "COUNTING" to "conteo",
    "FRACTION" to "fracciones",
    "NEGATIVE" to "negativos",
    "PLACE" to "valor posicional",
)

/** Nota breve derivada solo de metadatos pedagogicos; no usa pregunta ni datos del menor. */
internal fun buildLearningNote(
    operation: String,
    level: Int,
    failedAttempts: Int,
    accepted: Boolean,
): String {
    val topic = learningTopics[operation.trim().uppercase()] ?: "ejercicios"
    val safeLevel = level.coerceIn(1, 50)
    return if (accepted) {
        "Logro reciente: $topic en nivel $safeLevel."
    } else {
        val detail = if (failedAttempts > 0) "tras $failedAttempts intentos" else "en este ejercicio"
        "Dificultad reciente: $topic en nivel $safeLevel $detail; conviene dar pistas pequenas."
    }
}

/** Conserva las ultimas notas utiles sin crecer sin limite. */
internal fun mergeLearningNotes(existing: String?, note: String): String =
    (existing.orEmpty().split(';') + note)
        .map(::sanitizeLearningNotes)
        .filter { it.isNotBlank() }
        .distinct()
        .takeLast(4)
        .joinToString("; ")

private fun ApplicationCall.sessionToken(): String? {
    val auth = request.headers[HttpHeaders.Authorization]
        ?.trim()
        ?.removePrefix("Bearer ")
        ?.trim()
    if (!auth.isNullOrBlank()) return auth
    return request.headers["X-Haru-Session"]?.trim()?.takeIf { it.isNotEmpty() }
}

/** Turno de conversación para el historial (versión internal del dominio). */
@Serializable
internal data class ConversationTurn(
    val role: String,  // "HARU" o "STUDENT"
    val text: String,
) {
    init {
        require(role in CONVERSATION_ROLES) { "Role debe ser HARU o STUDENT" }
        require(text.isNotBlank()) { "El texto del turno no puede estar vacío" }
    }

    companion object {
        fun haru(text: String) = ConversationTurn("HARU", text)
        fun student(text: String) = ConversationTurn("STUDENT", text)
    }
}

fun Application.configureRouting(
    httpClient: HttpClient = sharedHttpClient,
    secrets: BffSecrets = Secrets,
    userProgressStore: UserProgressStore = InMemoryUserProgressStore(),
    ttsCache: TtsAudioCache? = null,
) {
    routing {
        get("/health") {
            call.respond(mapOf("status" to "ok"))
        }
        rateLimit(RateLimitName("default")) {
            post("/auth/register") {
                val body = runCatching { call.receive<LoginRequest>() }.getOrElse {
                    call.respond(HttpStatusCode.BadRequest, mapOf("error" to "solicitud invalida"))
                    return@post
                }
                val username = normalizeUsername(body.username)
                val pin = body.pin?.trim().orEmpty()
                if (!isValidUsername(username) || !isValidPin(pin)) {
                    call.respond(HttpStatusCode.BadRequest, mapOf("error" to "credenciales invalidas"))
                    return@post
                }
                val auth = runCatching { userProgressStore.register(username, pin) }.getOrElse {
                    val message = it.message?.lowercase()
                    if (message?.contains("ya existe") == true) {
                        call.respond(HttpStatusCode.Conflict, mapOf("error" to "nombre de usuario ya existe"))
                    } else {
                        call.respond(HttpStatusCode.BadRequest, mapOf("error" to "credenciales invalidas"))
                    }
                    return@post
                }
                call.respond(HttpStatusCode.Created, LoginResponse(auth.userId, auth.username, auth.token))
            }

            post("/auth/login") {
                val body = runCatching { call.receive<LoginRequest>() }.getOrElse {
                    call.respond(HttpStatusCode.BadRequest, mapOf("error" to "solicitud invalida"))
                    return@post
                }
                val username = normalizeUsername(body.username)
                val pin = body.pin?.trim().orEmpty()
                if (!isValidUsername(username) || !isValidPin(pin)) {
                    call.respond(HttpStatusCode.BadRequest, mapOf("error" to "credenciales invalidas"))
                    return@post
                }
                val auth = runCatching { userProgressStore.login(username, pin) }.getOrElse {
                    call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "credenciales invalidas"))
                    return@post
                }
                call.respond(HttpStatusCode.OK, LoginResponse(auth.userId, auth.username, auth.token))
            }

            post("/auth/logout") {
                val token = call.sessionToken()
                if (token == null) {
                    call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sesion invalida"))
                    return@post
                }
                val removed = userProgressStore.logout(token)
                if (!removed) {
                    call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sesion invalida"))
                    return@post
                }
                call.respond(HttpStatusCode.OK, mapOf("message" to "sesion cerrada"))
            }

            get("/progress") {
                val token = call.sessionToken()
                val progress = token?.let { userProgressStore.getProgress(it) }
                if (progress == null) {
                    call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sesion invalida"))
                    return@get
                }
                call.respond(
                    HttpStatusCode.OK,
                    ProgressResponse(
                        userId = progress.userId,
                        username = progress.username,
                        xp = progress.xp,
                        streak = progress.streak,
                        completedLevels = progress.completedLevels,
                        learningNotes = progress.learningNotes
                    ),
                )
            }

            post("/tutor") {
                val body = call.receive<TutorRequest>()
                if (!validateTutorRequest(body)) {
                    call.respond(HttpStatusCode.BadRequest, mapOf("error" to "esquema invalido"))
                    return@post
                }

                val key = secrets.geminiApiKey()
                if (key == null) {
                    call.respond(HttpStatusCode.ServiceUnavailable, mapOf("error" to "servicio no disponible"))
                    return@post
                }

                val sessionToken = call.sessionToken()
                val learningNotes = sessionToken
                    ?.let { token -> runCatching { userProgressStore.getLearningNotes(token) }.getOrNull() }
                    .let { sanitizePrompt(sanitizeLearningNotes(it)) }
                val preguntaSanitizada = sanitizePrompt(body.pregunta)
                val diagnosticoSanitizado = sanitizePrompt(body.diagnostico).take(120)
                val intentosFallidos = (body.intentos_fallidos ?: 0).coerceIn(0, 99)
                val aceptada = body.respuesta_aceptada ?: false
                val operacion = body.operacion?.trim().orEmpty()
                val enunciadoSanitizado = sanitizePrompt(body.enunciado).take(300)
                val objetivoSanitizado = sanitizePrompt(body.objetivo_pedagogico).take(100)
                val respuestaNinoSanitizada = sanitizePrompt(body.respuesta_del_nino).take(50)
                val conversationHistory = body.conversation_history.takeLast(8).mapNotNull { turn ->
                    val text = sanitizePrompt(turn.text).take(500).trim()
                    if (text.isBlank()) return@mapNotNull null
                    ConversationTurn(
                        role = turn.role.trim().uppercase().takeIf { it in CONVERSATION_ROLES } ?: "STUDENT",
                        text = text,
                    )
                }
                val missionId = body.mission_id?.trim()?.uppercase()?.take(10)
                val lessonStage = body.lesson_stage?.trim()?.uppercase()?.takeIf { it in LESSON_STAGES }
                val boardEvent = body.board_event?.trim()?.uppercase()?.take(30)
                val conversational = conversationHistory.isNotEmpty() ||
                    missionId != null || lessonStage != null || boardEvent != null
                val state = TutorStatePayload(
                    nivel = body.nivel ?: 1,
                    operacion = operacion,
                    intento = body.intento ?: 1,
                    diagnostico = diagnosticoSanitizado,
                    pregunta = preguntaSanitizada,
                    intentos_fallidos = intentosFallidos,
                    respuesta_aceptada = aceptada,
                    enunciado = enunciadoSanitizado,
                    objetivo_pedagogico = objetivoSanitizado,
                    respuesta_del_nino = respuestaNinoSanitizada,
                    conversation_history = conversationHistory,
                    mission_id = missionId,
                    lesson_stage = lessonStage,
                    board_event = boardEvent,
                )
                val systemPrompt = buildTutorSystemPrompt(state, learningNotes)

                val payload = GeminiGeneratePayload(
                    systemInstruction = GeminiSystemInstruction(listOf(GeminiTextPart(systemPrompt))),
                    contents = listOf(
                        GeminiContent(
                            role = "user",
                            parts = listOf(GeminiTextPart("Estado del ejercicio: " + bffJson.encodeToString(state))),
                        ),
                    ),
                    generationConfig = GeminiGenConfig(
                        temperature = 0.7,
                        maxOutputTokens = 220,
                        responseMimeType = "application/json",
                    ),
                )

                val model = secrets.geminiModel()
                try {
                    val response = httpClient.post("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent") {
                        header("x-goog-api-key", key)
                        contentType(ContentType.Application.Json)
                        setBody(bffJson.encodeToString(payload))
                    }
                    if (!response.status.isSuccess()) {
                        call.respond(HttpStatusCode.BadGateway, mapOf("error" to "tutor remoto no disponible"))
                        return@post
                    }
                    val root = bffJson.parseToJsonElement(response.bodyAsText()).jsonObject
                    val rawText = root["candidates"]
                        ?.jsonArray?.firstOrNull()
                        ?.jsonObject?.get("content")
                        ?.jsonObject?.get("parts")
                        ?.jsonArray?.firstOrNull()
                        ?.jsonObject?.get("text")
                        ?.jsonPrimitive?.content
                        .orEmpty()
                    if (rawText.isBlank()) {
                        call.respond(
                            HttpStatusCode.OK,
                            fallbackSocratic(intentosFallidos, aceptada, conversational, missionId, lessonStage),
                        )
                        return@post
                    }
                    if (sessionToken != null) {
                        val nota = buildLearningNote(operacion, state.nivel, intentosFallidos, aceptada)
                        runCatching {
                            userProgressStore.updateLearningNotes(
                                sessionToken,
                                mergeLearningNotes(learningNotes, nota),
                            )
                        }
                    }
                    call.respond(
                        HttpStatusCode.OK,
                        normalizeSocratic(
                            rawText,
                            intentosFallidos,
                            aceptada,
                            conversational,
                            missionId,
                            lessonStage,
                        ),
                    )
                } catch (_: Exception) {
                    call.respond(HttpStatusCode.BadGateway, mapOf("error" to "error en proxy"))
                }
            }

            post("/tts") {
                val body = call.receive<TtsRequest>()
                val textoSanitizado = sanitizePrompt(body.texto).take(600)
                if (textoSanitizado.isBlank() || body.texto.length > 600) {
                    call.respond(HttpStatusCode.BadRequest, mapOf("error" to "texto invalido"))
                    return@post
                }

                val apiKey = secrets.elevenLabsApiKey()
                if (apiKey == null) {
                    call.respond(HttpStatusCode.ServiceUnavailable, mapOf("error" to "servicio no disponible"))
                    return@post
                }

                val voiceId = secrets.elevenLabsVoiceId() ?: "JBFqnCBsd6RMkjVDRZzb"
                val modelId = secrets.elevenLabsModelId()
                val cache = ttsCache ?: TtsAudioCache()
                val cacheKey = cache.generateKey(textoSanitizado, voiceId, modelId, body.emocion)

                // Check cache
                val cached = cache.get(cacheKey)
                if (cached != null) {
                    call.response.headers.append("X-Haru-Tts-Cache", CacheStatus.HIT.name)
                    call.respondBytes(cached.first, cached.second)
                    return@post
                }

                val payload = ElevenLabsTtsPayload(
                    text = textoSanitizado,
                    model_id = modelId,
                )
                try {
                    val response = httpClient.post("https://api.elevenlabs.io/v1/text-to-speech/$voiceId") {
                        header("xi-api-key", apiKey)
                        header(HttpHeaders.Accept, "audio/mpeg")
                        contentType(ContentType.Application.Json)
                        setBody(bffJson.encodeToString(payload))
                    }
                    if (!response.status.isSuccess()) {
                        val httpCode = response.status.value
                        val bodyPreview = try {
                            response.bodyAsText().take(200)
                        } catch (_: Exception) {
                            "no se pudo leer cuerpo"
                        }
                        logger.warn("ElevenLabs TTS fallo: HTTP {} - cuerpo sanitizado: {}", httpCode, bodyPreview)
                        call.response.headers.append("X-Haru-Tts-Cache", CacheStatus.MISS.name)
                        call.respond(HttpStatusCode.BadGateway, mapOf("error" to "tts remoto no disponible"))
                        return@post
                    }
                    val audioBytes = response.bodyAsBytes()
                    val responseContentType = ContentType.Audio.MPEG

                    // BYPASS if audio is empty or exceeds max entry size (512KB default)
                    val maxEntryBytes = 512 * 1024 // 512KB default from TtsAudioCache
                    if (audioBytes.isEmpty()) {
                        call.response.headers.append("X-Haru-Tts-Cache", CacheStatus.BYPASS.name)
                        call.respond(HttpStatusCode.BadGateway, mapOf("error" to "audio vacio del proveedor"))
                        return@post
                    }
                    if (audioBytes.size > maxEntryBytes) {
                        call.response.headers.append("X-Haru-Tts-Cache", CacheStatus.BYPASS.name)
                        call.respond(HttpStatusCode.BadGateway, mapOf("error" to "audio sobredimensionado"))
                        return@post
                    }

                    // Store in cache synchronously before responding
                    cache.put(cacheKey, audioBytes, responseContentType)

                    call.response.headers.append("X-Haru-Tts-Cache", CacheStatus.MISS.name)
                    call.respondBytes(audioBytes, responseContentType)
                } catch (e: Exception) {
                    val errorMsg = e::class.simpleName ?: "Exception"
                    logger.warn("ElevenLabs TTS fallo: {} - sin respuesta HTTP", errorMsg)
                    call.response.headers.append("X-Haru-Tts-Cache", CacheStatus.BYPASS.name)
                    call.respond(HttpStatusCode.BadGateway, mapOf("error" to "error en proxy tts"))
                }
            }
            post("/progress") {
                val sessionToken = call.sessionToken() ?: run {
                    call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sesion invalida"))
                    return@post
                }
                val body = runCatching { call.receive<ProgressRequest>() }.getOrElse {
                    call.respond(HttpStatusCode.BadRequest, mapOf("error" to "solicitud invalida"))
                    return@post
                }
                // Merge learning notes with existing ones
                val existingNotes = userProgressStore.getLearningNotes(sessionToken)
                val mergedNotes = mergeLearningNotes(existingNotes, body.learningNotes)
                val result = userProgressStore.saveProgress(
                    token = sessionToken,
                    xp = body.xp.coerceAtLeast(0),
                    streak = body.streak.coerceAtLeast(0),
                    completedLevels = body.completedLevels,
                    learningNotes = mergedNotes
                )
                if (result == null) {
                    call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "sesion invalida"))
                    return@post
                }
                call.respond(bffJson.encodeToString(result))
            }
        }
    }
}
