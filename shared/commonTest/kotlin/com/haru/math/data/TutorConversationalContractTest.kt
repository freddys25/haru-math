package com.haru.math.data

import com.haru.math.data.tutor.BffTutorClient
import com.haru.math.domain.curriculum.MissionBoardType
import com.haru.math.domain.tutor.BoardEvent
import com.haru.math.domain.tutor.ConversationTurn
import com.haru.math.domain.tutor.LessonStage
import com.haru.math.domain.tutor.TutorContext
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** Contrato conversacional compartido Android/Wasm del cliente del BFF. */
class TutorConversationalContractTest {

    private val jsonHeaders =
        headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun context(): TutorContext = TutorContext(
        unidad = 1,
        titulo_unidad = "Conteo",
        nivel = "1.1",
        titulo_nivel = "Contar objetos",
        operacion = "COUNT",
        enunciado = "Cuantos objetos hay?",
        resultado_correcto_interno = "3",
        respuesta_del_nino = "dos",
        diagnostico_error = "GENERAL_MISMATCH",
        pista_local = "Cuenta despacio.",
        pregunta_o_duda_del_nino = "No lo se",
        respuesta_aceptada = false,
        andamiaje = "GUIADO",
    )

    private val conversationalReply = """
        {"emocion_avatar":"animando","texto_voz":"Cuenta los objetos conmigo.",
         "accion_ui":"resaltar_objetos","nivel_pista":1,"etapa_clase":"EXPLORING",
         "comando_pizarra":{"board_type":"OBJECTS_COUNT","theme":"manzanas","left_count":3,
         "right_count":2,"target_count":5,"highlight_indices":[0,2],"instruction_short":"Cuenta las manzanas"}}
    """.trimIndent()

    @Test
    fun `conversational request sends canonical roles stage and mission`() = runTest {
        var captured = ""
        val engine = createBffHttpClient(MockEngine { request ->
            captured = request.body.toByteArray().decodeToString()
            respond(conversationalReply, HttpStatusCode.OK, jsonHeaders)
        })
        val ctx = context().copy(
            conversation_history = (1..10).map { index ->
                ConversationTurn(if (index % 2 == 0) "STUDENT" else "HARU", "turno $index")
            },
            mission_id = "n1",
            lesson_stage = LessonStage.EXPLORING,
            board_event = BoardEvent.OBJECT_PLACED,
        )

        BffTutorClient("http://bff.test", engine).ask(ctx)

        val payload = Json.parseToJsonElement(captured).jsonObject
        assertEquals("N1", payload.getValue("mission_id").jsonPrimitive.content)
        assertEquals("EXPLORING", payload.getValue("lesson_stage").jsonPrimitive.content)
        assertEquals("OBJECT_PLACED", payload.getValue("board_event").jsonPrimitive.content)
        val history = payload.getValue("conversation_history").jsonArray
        assertEquals(8, history.size)
        assertEquals("HARU", history[0].jsonObject.getValue("role").jsonPrimitive.content)
        assertEquals("turno 3", history[0].jsonObject.getValue("text").jsonPrimitive.content)
        assertEquals("STUDENT", history[7].jsonObject.getValue("role").jsonPrimitive.content)
        assertEquals("turno 10", history[7].jsonObject.getValue("text").jsonPrimitive.content)
        assertFalse(captured.contains("resultado_correcto_interno"))
        assertFalse(captured.contains("\"3\""))
    }

    @Test
    fun `conversational reply maps stage and board command into the domain`() = runTest {
        val engine = createBffHttpClient(MockEngine {
            respond(conversationalReply, HttpStatusCode.OK, jsonHeaders)
        })

        val reply = BffTutorClient("http://bff.test", engine).ask(context())

        val socratic = reply.socratic
        assertEquals(LessonStage.EXPLORING, socratic?.etapaClase)
        val board = socratic?.comandoPizarra
        assertEquals(MissionBoardType.OBJECTS_COUNT, board?.boardType)
        assertEquals("manzanas", board?.theme)
        assertEquals(3, board?.leftCount)
        assertEquals(2, board?.rightCount)
        assertEquals(5, board?.targetCount)
        assertEquals(listOf(0, 2), board?.highlightIndices)
        assertEquals("Cuenta las manzanas", board?.instructionShort)
    }

    @Test
    fun `unknown board type degrades to NONE`() = runTest {
        val engine = createBffHttpClient(MockEngine {
            respond(
                """{"emocion_avatar":"pensando","texto_voz":"Cuenta conmigo.",
                   "accion_ui":"ninguna","nivel_pista":1,"etapa_clase":"TEACHING",
                   "comando_pizarra":{"board_type":"DESCONOCIDO"}}""".trimIndent(),
                HttpStatusCode.OK,
                jsonHeaders,
            )
        })

        val reply = BffTutorClient("http://bff.test", engine).ask(context())

        assertEquals(MissionBoardType.NONE, reply.socratic?.comandoPizarra?.boardType)
    }

    @Test
    fun `legacy reply keeps conversational fields absent`() = runTest {
        val engine = createBffHttpClient(MockEngine {
            respond(
                """{"emocion_avatar":"animando","texto_voz":"Buen intento.",
                   "accion_ui":"ninguna","nivel_pista":1}""".trimIndent(),
                HttpStatusCode.OK,
                jsonHeaders,
            )
        })

        val reply = BffTutorClient("http://bff.test", engine).ask(context())

        assertNull(reply.socratic?.etapaClase)
        assertNull(reply.socratic?.comandoPizarra)
    }
}
