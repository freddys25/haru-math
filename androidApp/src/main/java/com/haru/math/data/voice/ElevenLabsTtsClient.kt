package com.haru.math.data.voice

import android.content.Context
import android.media.MediaPlayer
import android.util.Log
import com.haru.math.domain.tutor.HaruEmotion
import com.haru.math.domain.tutor.VoiceOutput
import com.haru.math.state.SyntheticEnvelope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class ElevenLabsVoiceOption(val id: String, val name: String, val female: Boolean)

/** Catálogo de voces que puede consultar la pantalla parental. */
fun interface ElevenLabsVoiceCatalog {
    suspend fun fetch(apiKey: String): List<ElevenLabsVoiceOption>
}

/** Voz de ElevenLabs. Si falla, el propio adaptador devuelve el control al TTS nativo. */
class ElevenLabsTtsClient(
    context: Context,
    private val apiKeyProvider: () -> String,
    private val voiceIdProvider: () -> String,
    private val nativeFallback: () -> NativeTtsEngine,
    private val model: String = ElevenLabsDefaults.MODEL_ID,
    private val onError: (String) -> Unit = {},
) : VoiceOutput, ElevenLabsVoiceCatalog {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var player: MediaPlayer? = null
    private var amplitudeJob: Job? = null

    fun isConfigured(): Boolean =
        apiKeyProvider().isNotBlank() && voiceIdProvider().isNotBlank()

    override fun speak(
        text: String,
        emotion: HaruEmotion,
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit,
    ) {
        stop()
        if (!isConfigured()) {
            nativeFallback().speak(text, emotion, onAmplitude, onDone)
            return
        }
        scope.launch {
            runCatching { download(text, onAmplitude, onDone) }
                .onFailure { error ->
                    val raw = error.message.orEmpty()
                    Log.w(TAG, "ElevenLabs falló; uso TTS nativo: $raw")
                    onError(friendlyMessage(raw))
                    nativeFallback().speak(text, emotion, onAmplitude, onDone)
                }
        }
    }

    private fun download(
        text: String,
        onAmplitude: (Float) -> Unit,
        onDone: () -> Unit,
    ) {
        val key = apiKeyProvider()
        val voiceId = voiceIdProvider()
        val url = URL("https://api.elevenlabs.io/v1/text-to-speech/$voiceId/stream")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 12_000
            readTimeout = 20_000
            setRequestProperty("xi-api-key", key)
            setRequestProperty("Accept", "audio/mpeg")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        val body = JSONObject()
            .put("text", text)
            .put("model_id", model)
            .toString()
        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        if (code !in 200..299) {
            val detail = runCatching {
                connection.errorStream?.use { String(it.readBytes(), Charsets.UTF_8) }
            }.getOrNull().orEmpty().take(300)
            connection.disconnect()
            error("ElevenLabs devolvió HTTP $code${if (detail.isBlank()) "" else ": $detail"}")
        }
        val bytes = connection.inputStream.use { it.readBytes() }
        connection.disconnect()

        val file = File(appContext.cacheDir, "haru_hint.mp3")
        file.writeBytes(bytes)
        player = MediaPlayer().apply {
            setDataSource(file.path)
            setOnPreparedListener { start() }
            setOnCompletionListener {
                onAmplitude(0f)
                onDone()
            }
            setOnErrorListener { _, _, _ ->
                onAmplitude(0f)
                onDone()
                false
            }
            prepareAsync()
        }
        val estimatedDuration = (text.length * 62L).coerceIn(700L, 9_000L)
        amplitudeJob = scope.launch {
            val start = System.currentTimeMillis()
            while (true) {
                val elapsed = System.currentTimeMillis() - start
                if (elapsed >= estimatedDuration) break
                onAmplitude(SyntheticEnvelope.value(elapsed, text))
                delay(55)
            }
        }
    }

    override suspend fun fetch(apiKey: String): List<ElevenLabsVoiceOption> =
        withContext(Dispatchers.IO) {
            val key = apiKey.trim()
            if (key.isBlank()) throw IllegalStateException("Falta la API Key de ElevenLabs.")
            val connection = (URL("https://api.elevenlabs.io/v1/voices").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 20_000
                setRequestProperty("xi-api-key", key)
                setRequestProperty("Accept", "application/json")
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                val detail = runCatching {
                    connection.errorStream?.use { String(it.readBytes(), Charsets.UTF_8) }
                }.getOrNull().orEmpty().take(300)
                connection.disconnect()
                error("ElevenLabs devolvió HTTP $code${if (detail.isBlank()) "" else ": $detail"}")
            }
            val raw = connection.inputStream.use { String(it.readBytes(), Charsets.UTF_8) }
            connection.disconnect()
            val voices = JSONObject(raw).optJSONArray("voices") ?: return@withContext emptyList()
            (0 until voices.length()).mapNotNull { index ->
                val voice = voices.optJSONObject(index) ?: return@mapNotNull null
                val id = voice.optString("voice_id").trim()
                if (id.isBlank()) return@mapNotNull null
                val name = voice.optString("name").ifBlank { id }
                val female = voice.optJSONObject("labels")
                    ?.optString("gender")
                    .equals("female", ignoreCase = true)
                ElevenLabsVoiceOption(id, name, female)
            }.sortedWith(compareByDescending<ElevenLabsVoiceOption> { it.female }.thenBy { it.name })
        }

    private fun friendlyMessage(raw: String): String = when {
        raw.contains("missing_permissions") || raw.contains("text_to_speech") ->
            "Tu API Key de ElevenLabs no tiene el permiso Text to Speech. " +
                "Ábrela en elevenlabs.io/app/settings/api-keys, activa ese permiso y guarda."
        raw.contains("HTTP 401") ->
            "ElevenLabs rechazó la API Key. Cópiala completa desde elevenlabs.io/app/settings/api-keys."
        raw.contains("HTTP 402") || raw.contains("paid_plan_required") ->
            "Ese Voice ID requiere un plan de pago en ElevenLabs. Elige otra voz de la lista o usa la del teléfono."
        raw.contains("HTTP 404") ->
            "El Voice ID no existe en tu biblioteca de ElevenLabs. Pega un Voice ID válido."
        raw.contains("HTTP 429") ->
            "Se agotó la cuota de ElevenLabs. Revisa tu cuenta o usa la voz del sistema."
        else -> "ElevenLabs no pudo generar la voz; se usó la del teléfono."
    }

    override fun playTest(onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        nativeFallback().playTest(onAmplitude, onDone)
    }

    override fun speakReply(raw: String, onAmplitude: (Float) -> Unit, onDone: () -> Unit) {
        nativeFallback().speakReply(raw, onAmplitude, onDone)
    }

    override fun stop() {
        amplitudeJob?.cancel()
        runCatching { player?.stop() }
        player?.release()
        player = null
    }

    private companion object {
        const val TAG = "HaruVoice"
    }
}
