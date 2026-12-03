package com.example.myjapanese.Logic

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException

/**
 * Turns text into speech with the Fish Audio API (POST https://api.fish.audio/v1/tts).
 * The API key and voice ID are typed in by the learner in Settings.
 */
object FishAudioClient {
    private const val ENDPOINT = "https://api.fish.audio/v1/tts"
    private const val MODEL = "s3-pro-free"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    /** Returns mp3 audio bytes for [text] spoken in the voice model [voiceId]. */
    suspend fun synthesize(
        text: String,
        apiKey: String,
        voiceId: String,
        speed: Float
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        val key = apiKey.trim()
        val voice = voiceId.trim()
        if (key.isEmpty()) return@withContext Result.failure(IllegalStateException("No Fish Audio API key yet. Add it in Settings."))
        if (voice.isEmpty()) return@withContext Result.failure(IllegalStateException("No Fish Audio voice ID yet. Add it in Settings."))
        if (text.isBlank()) return@withContext Result.failure(IllegalStateException("Nothing to say."))

        try {
            val body = JSONObject().apply {
                put("text", text)
                put("reference_id", voice)
                put("format", "mp3")
                put("mp3_bitrate", 128)
                put("normalize", true)
                put("latency", "balanced")
                put("prosody", JSONObject().apply {
                    put("speed", speed.coerceIn(0.5f, 2.0f).toDouble())
                    put("volume", 0)
                })
            }
            val request = Request.Builder()
                .url(ENDPOINT)
                .header("Authorization", "Bearer $key")
                .header("model", MODEL)
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val bytes = response.body?.bytes()
                    if (bytes == null || bytes.isEmpty()) {
                        Result.failure(RuntimeException("Fish Audio sent back no audio."))
                    } else {
                        Result.success(bytes)
                    }
                } else {
                    val message = when (response.code) {
                        401 -> "Fish Audio rejected your API key. Check it in Settings."
                        402 -> "Fish Audio says your account is out of credit."
                        400, 404, 422 -> "Fish Audio couldn't use that voice ID or text (HTTP ${response.code}). Check the voice ID in Settings."
                        503 -> "Fish Audio is busy right now. Try again in a moment."
                        else -> "Fish Audio error (HTTP ${response.code})."
                    }
                    Result.failure(RuntimeException(message))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(RuntimeException("Couldn't reach Fish Audio. Check your internet connection."))
        }
    }
}
