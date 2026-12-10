package com.haru.math.data.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.haru.math.domain.tutor.SpeechInput
import com.haru.math.domain.tutor.SpeechResult
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.StorageService
import java.io.File
import java.io.IOException
import java.net.URL
import java.util.zip.ZipInputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Reconocimiento de voz offline en español con Vosk.
 *
 * El modelo se descomprime en `context.filesDir/vosk-model-es` desde assets o se
 * descarga en segundo plano (`Dispatchers.IO`). La captura se hace a 16 kHz, mono,
 * PCM de 16 bits, solo por turnos y nunca mientras Haru está hablando.
 */
class VoskVoiceListener(
    context: Context,
    private val speakingProvider: () -> Boolean = { false },
    private val onLevel: (Float) -> Unit = {},
    private val onPartial: (String) -> Unit = {},
) : SpeechInput {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val modelDir = File(appContext.filesDir, MODEL_DIR)

    @Volatile private var model: Model? = null
    @Volatile private var active = false
    @Volatile private var cancelled = false
    @Volatile private var lastVoiceAt = 0L
    @Volatile private var partialText = ""
    @Volatile private var finalText: String? = null
    @Volatile private var note = ""

    private var recorder: AudioRecord? = null
    private var recordJob: Job? = null
    private var warmUpJob: Job? = null
    private var finishSignal = CompletableDeferred<Unit>()

    /** Prepara el modelo en segundo plano durante el arranque, sin bloquear la interfaz. */
    fun warmUp() {
        if (model != null || warmUpJob?.isActive == true) return
        warmUpJob = scope.launch(Dispatchers.IO) {
            runCatching { ensureModel() }
        }
    }

    override val available: Boolean
        get() = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

    override fun startListening() {
        if (!available) {
            note = MIC_PERMISSION_NOTE
            finishSignal.complete(Unit)
            return
        }
        if (speakingProvider()) {
            note = "Espera a que Haru termine de hablar; así evitamos el eco."
            finishSignal.complete(Unit)
            return
        }

        cancelled = false
        active = true
        partialText = ""
        finalText = null
        note = ""
        finishSignal = CompletableDeferred()

        recordJob?.cancel()
        recordJob = scope.launch(Dispatchers.IO) {
            runCatching { captureTurn() }
                .onFailure { error ->
                    note = "No he podido escucharte: ${error.message ?: "error de audio"}."
                    finishSignal.complete(Unit)
                }
        }
    }

    private suspend fun captureTurn() {
        val currentModel = ensureModel()
        if (speakingProvider() || cancelled) {
            note = "Haru seguía hablando. Inténtalo ahora."
            active = false
            finishSignal.complete(Unit)
            return
        }

        val recognizer = Recognizer(currentModel, SAMPLE_RATE.toFloat()).apply {
            setPartialWords(true)
        }
        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufferSize = max(minBuffer, SAMPLE_RATE / 10 * 2)
        if (bufferSize <= 0) throw IOException("Buffer de micrófono no disponible.")

        val audio = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize,
        )
        recorder = audio
        if (audio.state != AudioRecord.STATE_INITIALIZED) {
            audio.release()
            recorder = null
            note = "El micrófono no está disponible ahora. La pizarra sigue funcionando."
            active = false
            finishSignal.complete(Unit)
            return
        }

        audio.startRecording()
        val bytes = ByteArray(bufferSize)
        val shorts = ShortArray(bufferSize / 2)
        val startedAt = SystemClock.elapsedRealtime()

        try {
            while (active && !cancelled && scope.isActive) {
                val read = audio.read(bytes, 0, bytes.size)
                if (read < 0) break
                if (read == 0) {
                    delay(10)
                    continue
                }

                val samples = read / 2
                var energy = 0.0
                for (index in 0 until samples) {
                    val low = bytes[index * 2].toInt() and 0xFF
                    val high = bytes[index * 2 + 1].toInt() shl 8
                    val sample = (low or high).toShort()
                    shorts[index] = sample
                    energy += sample.toDouble() * sample
                }
                val rms = sqrt(energy / max(samples, 1))
                onLevel((rms / 3000.0).toFloat().coerceIn(0f, 1f))

                if (rms > VOICE_THRESHOLD) {
                    lastVoiceAt = SystemClock.elapsedRealtime()
                }

                if (recognizer.acceptWaveForm(shorts, samples)) {
                    finalText = field(recognizer.finalResult, "text")
                    onPartial("")
                    break
                }

                partialText = field(recognizer.partialResult, "partial")
                onPartial(partialText)

                val now = SystemClock.elapsedRealtime()
                if (lastVoiceAt > 0L && now - lastVoiceAt >= SILENCE_MS) break
                if (now - startedAt >= MAX_TURN_MS) {
                    note = "No he oído nada. Puedes tocar el micrófono cuando quieras."
                    break
                }
            }
        } finally {
            runCatching { audio.stop() }
            audio.release()
            recorder = null
            active = false
            onLevel(0f)
            if (finalText.isNullOrBlank()) {
                finalText = field(runCatching { recognizer.finalResult }.getOrDefault("{}"), "text")
            }
            runCatching { recognizer.close() }
            finishSignal.complete(Unit)
        }
    }

    override fun amplitude(): Float = if (active) 0.35f else 0f

    override suspend fun awaitTranscript(): SpeechResult {
        finishSignal.await()
        return SpeechResult(
            transcript = finalText?.trim()?.takeIf { it.isNotBlank() },
            note = note,
        )
    }

    override suspend fun stopAndTranscribe(): SpeechResult {
        cancelled = true
        runCatching { recorder?.stop() }
        recorder?.release()
        recorder = null
        active = false
        recordJob?.join()
        return awaitTranscript()
    }

    override fun close() {
        cancelled = true
        active = false
        recordJob?.cancel()
        warmUpJob?.cancel()
        runCatching { recorder?.stop() }
        recorder?.release()
        recorder = null
        runCatching { model?.close() }
        model = null
    }

    /** Descomprime el modelo desde assets o lo descarga una sola vez, sin bloquear UI. */
    private suspend fun ensureModel(): Model = withContext(Dispatchers.IO) {
        model?.let { return@withContext it }

        val assetName = bundledAssetName()
        if (assetName != null) {
            val unpacked = unpackBundled(assetName)
            model = unpacked
            return@withContext unpacked
        }

        if (!File(modelDir, "conf/vosk.conf").exists()) {
            downloadAndExtract()
        }
        val loaded = Model(modelDir.absolutePath)
        model = loaded
        loaded
    }

    private fun bundledAssetName(): String? {
        val roots = appContext.assets.list("").orEmpty()
        return when {
            roots.contains("$MODEL_ASSET.zip") -> "$MODEL_ASSET.zip"
            roots.contains(MODEL_ASSET) -> MODEL_ASSET
            else -> null
        }
    }

    private suspend fun unpackBundled(assetName: String): Model = suspendCancellableCoroutine { cont ->
        StorageService.unpack(
            appContext,
            assetName,
            MODEL_DIR,
            { unpacked -> cont.resumeSafely(unpacked) },
            { error -> cont.resumeSafely(error) },
        )
    }

    private fun downloadAndExtract() {
        val zip = File(appContext.cacheDir, "$MODEL_ASSET.zip")
        if (!zip.exists()) {
            URL(MODEL_URL).openStream().use { input ->
                zip.outputStream().use { output -> input.copyTo(output) }
            }
        }
        val staging = File(appContext.filesDir, "vosk-model-staging")
        staging.deleteRecursively()
        staging.mkdirs()
        ZipInputStream(zip.inputStream()).use { stream ->
            var entry = stream.nextEntry
            while (entry != null) {
                val target = File(staging, entry.name)
                if (!target.canonicalPath.startsWith(staging.canonicalPath)) {
                    throw IOException("Entrada de modelo no segura: ${entry.name}")
                }
                if (entry.isDirectory) {
                    target.mkdirs()
                } else {
                    target.parentFile?.mkdirs()
                    target.outputStream().use { output -> stream.copyTo(output) }
                }
                stream.closeEntry()
                entry = stream.nextEntry
            }
        }
        val root = staging.listFiles()?.firstOrNull { it.isDirectory } ?: staging
        modelDir.deleteRecursively()
        if (!root.renameTo(modelDir)) {
            root.copyRecursively(modelDir, overwrite = true)
            staging.deleteRecursively()
        }
    }

    private fun field(jsonText: String, key: String): String =
        runCatching { JSONObject(jsonText).optString(key, "").orEmpty() }
            .getOrDefault("")

    private fun <T> CancellableContinuation<T>.resumeSafely(value: T) {
        if (isActive) resume(value)
    }

    private fun <T> CancellableContinuation<T>.resumeSafely(error: Throwable) {
        if (isActive) resumeWithException(error)
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val SILENCE_MS = 1_500L
        const val MAX_TURN_MS = 12_000L
        const val VOICE_THRESHOLD = 220.0
        const val MODEL_DIR = "vosk-model-es"
        const val MODEL_ASSET = "vosk-model-small-es-0.42"
        const val MODEL_URL = "https://alphacephei.com/vosk/models/vosk-model-small-es-0.42.zip"
        const val MIC_PERMISSION_NOTE =
            "Micrófono desactivado. Puedes seguir escribir o usar las pistas; " +
                "para hablar, activa el permiso en Ajustes."
    }
}
