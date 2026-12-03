package com.haru.math.data.voice

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.haru.math.domain.tutor.SpeechInput
import com.haru.math.domain.tutor.SpeechResult
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Vosk offline en español.
 *
 * El adaptador se activa solo si (1) el usuario añade la dependencia `net.sf.vosk` y
 * (2) coloca el modelo en `assets/avatar/vosk/<modelDirName>/`. Sin eso, la app sigue
 * funcionando: devuelve una nota amable y Haru continúa con pistas locales.
 */
class VoskSpeechInput(
    context: Context,
    private val modelDirName: String = "vosk-model-small-es-0.42",
) : SpeechInput {

    private val appContext = context.applicationContext
    private val pcm = ByteArrayOutputStream()
    private val sampleBuffer = ShortArray(4_096)
    private var recorder: AudioRecord? = null
    private var lastAmplitude = 0f

    override val available: Boolean
        get() = modelPath() != null && classExists("net.sf.vosk.Recognizer")

    override fun startListening() {
        if (!available) return
        pcm.reset()
        lastAmplitude = 0f
        try {
            val bufferSize = maxOf(
                AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING),
                sampleBuffer.size * 2,
            )
            recorder = AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE, CHANNEL, ENCODING, bufferSize)
            recorder?.startRecording()
        } catch (_: SecurityException) {
            recorder = null
        }
    }

    override fun amplitude(): Float {
        readChunk()
        return lastAmplitude
    }

    override suspend fun stopAndTranscribe(): SpeechResult {
        val activeRecorder = recorder
        if (activeRecorder == null && !available) {
            return SpeechResult(
                null,
                "Todavía no tengo el modelo Vosk. Pongo una pista en la pizarra mientras tanto.",
            )
        }
        activeRecorder?.let {
            runCatching { it.stop() }
            it.release()
        }
        recorder = null

        val modelDir = modelPath() ?: return SpeechResult(null, "Falta el modelo Vosk en assets/avatar/vosk/.")
        if (!classExists("net.sf.vosk.Recognizer")) {
            return SpeechResult(null, "Añade la librería Vosk para que pueda escucharte.")
        }

        return runCatching {
            val modelClass = Class.forName("net.sf.vosk.Model")
            val model = modelClass.getConstructor(String::class.java).newInstance(modelDir.absolutePath)
            val recognizerClass = Class.forName("net.sf.vosk.Recognizer")
            val recognizer = recognizerClass
                .getConstructor(modelClass, Float::class.javaPrimitiveType)
                .newInstance(model, SAMPLE_RATE.toFloat())
            recognizerClass.getMethod("acceptWaveForm", ByteArray::class.java)
                .invoke(recognizer, pcm.toByteArray())
            val raw = recognizerClass.getMethod("getResult").invoke(recognizer) as String
            val text = Json.parseToJsonElement(raw).toString().trim('"')
            SpeechResult(text.takeIf { it.isNotBlank() }, "")
        }.getOrElse {
            SpeechResult(null, "No he entendido la frase. ¿La repetimos despacio?")
        }
    }

    private fun readChunk() {
        val recorder = recorder ?: return
        val read = recorder.read(sampleBuffer, 0, sampleBuffer.size, AudioRecord.READ_NON_BLOCKING)
        if (read <= 0) {
            lastAmplitude *= 0.85f
            return
        }
        val byteBuffer = ByteBuffer.allocate(read * 2).order(ByteOrder.LITTLE_ENDIAN)
        var sum = 0.0
        for (index in 0 until read) {
            val sample = sampleBuffer[index]
            byteBuffer.putShort(sample)
            sum += sample.toDouble() * sample.toDouble()
        }
        pcm.write(byteBuffer.array())
        lastAmplitude = (sqrt(sum / read) / 8_000.0).coerceIn(0.0, 1.0).toFloat()
    }

    private fun modelPath(): File? {
        val target = File(appContext.filesDir, modelDirName)
        if (target.isDirectory && target.list()?.isNotEmpty() == true) return target
        val assetBase = "avatar/vosk/$modelDirName"
        val entries = runCatching { appContext.assets.list(assetBase) }.getOrNull() ?: return null
        if (entries.isEmpty()) return null
        target.mkdirs()
        copyAssetTree(assetBase, target)
        return target
    }

    private fun copyAssetTree(assetPath: String, target: File) {
        val entries = appContext.assets.list(assetPath).orEmpty()
        if (entries.isEmpty()) {
            appContext.assets.open(assetPath).use { input ->
                File(target.parentFile, target.name).outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            return
        }
        target.mkdirs()
        entries.forEach { child -> copyAssetTree("$assetPath/$child", File(target, child)) }
    }

    private fun classExists(name: String): Boolean = runCatching { Class.forName(name) }.isSuccess

    override fun close() {
        recorder?.let { runCatching { it.stop() }; it.release() }
        recorder = null
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
        val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        val ENCODING = AudioFormat.ENCODING_PCM_16BIT
    }
}
