package com.example.myjapanese.Logic

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Records the microphone directly (no Google speech popup / SpeechRecognizer).
 * Stops by itself after the speaker pauses, or when shouldStop() returns true.
 * Returns a 16 kHz mono 16-bit WAV, or null if no speech was detected.
 */
data class RecordResult(
    val wav: ByteArray?,        // null = nothing usable was recorded
    val peakLevel: Float,       // loudest chunk heard (0..1), for diagnosing a dead mic
    val speechDetected: Boolean,
    val error: String? = null
)

object VoiceRecorder {
    private const val SAMPLE_RATE = 16_000
    private const val CALIBRATION_MS = 300L        // measures background noise at the start
    private const val MIN_SPEECH_MS = 250L         // how much loud audio counts as "speech started"
    private const val SILENCE_END_MS = 1_500L      // pause length that ends the recording
    private const val NO_SPEECH_TIMEOUT_MS = 8_000L
    private const val MAX_RECORD_MS = 30_000L

    @SuppressLint("MissingPermission") // caller checks RECORD_AUDIO before calling
    suspend fun record(
        onLevel: (Float) -> Unit,
        onSpeechStarted: () -> Unit,
        shouldStop: () -> Boolean
    ): RecordResult = withContext(Dispatchers.IO) {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) return@withContext RecordResult(null, 0f, false, "Mic not supported (buffer $minBuf)")

        val bufferBytes = max(minBuf, SAMPLE_RATE / 5 * 2)
        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes
            )
        } catch (e: Exception) {
            return@withContext RecordResult(null, 0f, false, "Couldn't open mic: ${e.message}")
        }
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return@withContext RecordResult(null, 0f, false, "Mic failed to start (is another app using it?)")
        }

        val pcm = ByteArrayOutputStream()
        val chunk = ShortArray(bufferBytes / 2)

        var elapsedMs = 0L
        var calibMs = 0L
        var noiseSum = 0.0
        var noiseCount = 0
        var threshold = 0.012
        var peak = 0.0
        var speechMs = 0L
        var silenceMs = 0L
        var speechDetected = false

        try {
            recorder.startRecording()
            while (true) {
                ensureActive()
                val n = recorder.read(chunk, 0, chunk.size)
                if (n <= 0) break

                val chunkMs = n * 1000L / SAMPLE_RATE
                elapsedMs += chunkMs

                var sum = 0.0
                for (i in 0 until n) {
                    val s = chunk[i] / 32768.0
                    sum += s * s
                }
                val rms = sqrt(sum / n)
                if (rms > peak) peak = rms
                onLevel((rms * 10.0).toFloat().coerceIn(0f, 1f))

                val bb = ByteBuffer.allocate(n * 2).order(ByteOrder.LITTLE_ENDIAN)
                for (i in 0 until n) bb.putShort(chunk[i])
                pcm.write(bb.array())

                if (calibMs < CALIBRATION_MS) {
                    calibMs += chunkMs
                    noiseSum += rms
                    noiseCount++
                    if (calibMs >= CALIBRATION_MS) {
                        val noiseFloor = noiseSum / noiseCount
                        threshold = min(max(0.01, noiseFloor * 2.5), 0.03)
                    }
                    if (shouldStop()) break
                    continue
                }

                if (rms > threshold) {
                    speechMs += chunkMs
                    silenceMs = 0L
                    if (!speechDetected && speechMs >= MIN_SPEECH_MS) {
                        speechDetected = true
                        onSpeechStarted()
                    }
                } else if (speechDetected) {
                    silenceMs += chunkMs
                }

                if (shouldStop()) break
                if (speechDetected && silenceMs >= SILENCE_END_MS) break
                if (!speechDetected && elapsedMs >= NO_SPEECH_TIMEOUT_MS) break
                if (elapsedMs >= MAX_RECORD_MS) break
            }
        } finally {
            try {
                recorder.stop()
            } catch (_: Exception) {
            }
            recorder.release()
        }

        // Even if the threshold never tripped, send the audio when there was *some* sound
        // and let Gemini decide whether anything was said.
        val usable = speechDetected || peak >= 0.008
        RecordResult(
            wav = if (usable) toWav(pcm.toByteArray()) else null,
            peakLevel = peak.toFloat(),
            speechDetected = speechDetected
        )
    }

    private fun toWav(pcm: ByteArray): ByteArray {
        val byteRate = SAMPLE_RATE * 2 // mono, 16-bit
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + pcm.size)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1)                    // PCM
            putShort(1)                    // mono
            putInt(SAMPLE_RATE)
            putInt(byteRate)
            putShort(2)                    // block align
            putShort(16)                   // bits per sample
            put("data".toByteArray())
            putInt(pcm.size)
        }
        return header.array() + pcm
    }
}