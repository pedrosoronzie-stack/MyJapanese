package com.example.myjapanese.Logic

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.myjapanese.Data.AppSettings
import android.os.Handler
import android.os.Looper
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * Tiny sound effects generated in code, so there are no audio files to add to the project.
 *  playCorrect() = a bright two-note "ding"
 *  playWrong()   = a low, buzzy "error" sound that drops in pitch
 */
object SoundEffects {
    private const val SAMPLE_RATE = 44_100

    private data class Note(
        val startSec: Float,
        val durSec: Float,
        val freq: Float,
        val amp: Float,
        val decay: Float = 0f,
        val buzzy: Boolean = false
    )

    private val dingSamples: ShortArray by lazy {
        synth(
            totalSec = 0.75f,
            notes = listOf(
                Note(startSec = 0.00f, durSec = 0.55f, freq = 1046.5f, amp = 0.40f, decay = 7.0f), // C6
                Note(startSec = 0.09f, durSec = 0.62f, freq = 1568.0f, amp = 0.40f, decay = 6.5f)  // G6
            )
        )
    }

    private val errorSamples: ShortArray by lazy {
        synth(
            totalSec = 0.5f,
            notes = listOf(
                Note(startSec = 0.00f, durSec = 0.17f, freq = 311.1f, amp = 0.35f, buzzy = true), // E-flat 4
                Note(startSec = 0.15f, durSec = 0.30f, freq = 233.1f, amp = 0.35f, buzzy = true)  // B-flat 3
            )
        )
    }

    private val handler = Handler(Looper.getMainLooper())

    fun playCorrect() = play(dingSamples)

    fun playWrong() = play(errorSamples)

    private fun play(samples: ShortArray) {
        if (!AppSettings.soundEffects) return
        try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(samples, 0, samples.size)
            track.play()

            // Free the player once the sound has finished
            val playMs = samples.size * 1000L / SAMPLE_RATE + 150L
            handler.postDelayed({
                try {
                    track.stop()
                } catch (_: Exception) {
                }
                track.release()
            }, playMs)
        } catch (_: Exception) {
            // Sound effects are optional: never crash the quiz because of them
        }
    }

    private fun synth(totalSec: Float, notes: List<Note>): ShortArray {
        val total = (totalSec * SAMPLE_RATE).toInt()
        val mix = FloatArray(total)

        for (note in notes) {
            val start = (note.startSec * SAMPLE_RATE).toInt()
            val length = (note.durSec * SAMPLE_RATE).toInt()
            for (i in 0 until length) {
                val index = start + i
                if (index >= total) break

                val t = i / SAMPLE_RATE.toFloat()
                val w = 2f * PI.toFloat() * note.freq * t
                val wave = if (note.buzzy) {
                    // odd harmonics give a harsh, "wrong answer" buzz
                    sin(w) + 0.33f * sin(3f * w) + 0.2f * sin(5f * w)
                } else {
                    // soft overtones give a bell-like "ding"
                    sin(w) + 0.35f * sin(2f * w) + 0.12f * sin(3f * w)
                }

                val attack = min(1f, t / 0.004f)                       // no click at the start
                val release = min(1f, (note.durSec - t) / 0.05f)        // no click at the end
                val envelope = if (note.buzzy) attack * release else attack * release * exp(-note.decay * t)

                mix[index] += wave * envelope * note.amp
            }
        }

        return ShortArray(total) { i ->
            (mix[i].coerceIn(-1f, 1f) * 0.6f * Short.MAX_VALUE).toInt().toShort()
        }
    }
}