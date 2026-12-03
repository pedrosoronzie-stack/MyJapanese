package com.example.myjapanese.Logic

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.example.myjapanese.Data.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Asks Fish Audio for speech and plays it. Starting a new line (or calling [stop]) cuts off
 * whatever was playing. If anything goes wrong, [speak] reports it through onFailed so the
 * caller can fall back to the phone's own voice.
 */
class FishVoicePlayer(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null
    private var player: MediaPlayer? = null
    private var currentFile: File? = null
    private var counter = 0

    fun speak(
        text: String,
        onPlaying: () -> Unit = {},
        onFailed: (String) -> Unit
    ) {
        stop()
        val apiKey = AppSettings.fishApiKey
        val voiceId = AppSettings.fishVoiceId
        val speed = AppSettings.speechRate
        job = scope.launch {
            FishAudioClient.synthesize(text, apiKey, voiceId, speed).fold(
                onSuccess = { bytes -> play(bytes, onPlaying, onFailed) },
                onFailure = { onFailed(it.message ?: "Fish Audio failed.") }
            )
        }
    }

    private suspend fun play(bytes: ByteArray, onPlaying: () -> Unit, onFailed: (String) -> Unit) {
        val file = withContext(Dispatchers.IO) {
            File(appContext.cacheDir, "fish_tts_${++counter}.mp3").also { it.writeBytes(bytes) }
        }
        val mp = MediaPlayer()
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mp.setDataSource(file.path)
            mp.setOnPreparedListener {
                it.start()
                onPlaying()
            }
            mp.setOnCompletionListener { finish(it, file) }
            mp.setOnErrorListener { p, _, _ ->
                finish(p, file)
                onFailed("Couldn't play the Fish Audio clip.")
                true
            }
            player = mp
            currentFile = file
            mp.prepareAsync()
        } catch (e: Exception) {
            runCatching { mp.release() }
            file.delete()
            onFailed("Couldn't play the Fish Audio clip.")
        }
    }

    private fun finish(mp: MediaPlayer, file: File) {
        runCatching { mp.release() }
        if (player === mp) player = null
        if (currentFile == file) currentFile = null
        file.delete()
    }

    fun stop() {
        job?.cancel()
        job = null
        player?.let {
            runCatching { it.stop() }
            runCatching { it.release() }
        }
        player = null
        currentFile?.delete()
        currentFile = null
    }

    fun release() {
        stop()
        scope.cancel()
    }
}
