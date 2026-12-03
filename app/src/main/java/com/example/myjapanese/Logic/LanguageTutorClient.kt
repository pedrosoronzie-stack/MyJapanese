package com.example.myjapanese.Logic

import android.util.Base64
import com.example.myjapanese.Data.AppSettings
import com.example.myjapanese.Model.KanaItem
import com.example.myjapanese.Model.LearningLanguage
import com.example.myjapanese.Model.MasteryTier
import com.example.myjapanese.Model.ScriptType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class TutorMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String
)

/** How close the learner's spoken phrase was to the target. */
data class PronunciationResult(
    val heard: String,
    val score: Int,
    val feedback: String
)

/** Result of a spoken turn: what the learner said (transcribed by Gemini) and the tutor's answer. */
data class TutorVoiceReply(
    val heard: String,
    val reply: String,
    val emotion: TutorEmotion = TutorEmotion.NEUTRAL,
    /** A single character the tutor wants shown as a flashcard, or "" for none. */
    val flashcard: String = ""
)

/** Talks to Gemini as a tutor for whichever language the learner picked. */
object LanguageTutorClient {
    /** Models the tutor can use, in the order "Auto" tries them. */
    val MODEL_OPTIONS = listOf(
        "gemini-3.5-flash-lite",
        "gemini-3.1-flash-lite",
        "gemini-3.8-flash"
    )

    const val MISSING_KEY_MESSAGE =
        "No Gemini API key yet. Open Settings from the main menu and paste your key at the bottom."

    /** The model picked in Settings goes first; the others stay as backups. */
    private fun modelCandidates(): List<String> {
        val chosen = AppSettings.tutorModel
        return if (chosen in MODEL_OPTIONS) listOf(chosen) + MODEL_OPTIONS.filter { it != chosen } else MODEL_OPTIONS
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun buildSystemNote(
        language: LearningLanguage,
        activeScript: ScriptType?,
        focusItem: KanaItem?,
        focusTier: MasteryTier?,
        learnerReport: String?,
        focusOnly: Boolean,
        scenarioNote: String?
    ): String = buildString {
        val lang = language.label
        val roman = language.romanizationName
        append("You are a live voice $lang tutor inside a language learning app. ")
        append("Teach $lang clearly, concisely, and naturally as if speaking out loud. ")
        append("Never use asterisks, bullet symbols, markdown formatting, or symbols that sound awkward when read aloud. ")
        append("When you say a $lang word, write it in $lang script followed by its $roman in parentheses, for example ${language.tutorExample}, so the app's voice can pronounce it properly. ")
        if (language == LearningLanguage.CHINESE) {
            append("Teach Mandarin with simplified characters, and always write pinyin with tone marks. ")
        }
        if (activeScript != null) {
            append("Current script: ${activeScript.label}. ")
        }
        if (focusItem != null) {
            append("Current character in focus: '${focusItem.char}' (${focusItem.romaji}, hint: ${focusItem.hint}). ")
        }
        if (focusTier != null) {
            append("Learner mastery tier for this character: ${focusTier.label}. ")
        }
        if (focusOnly && activeScript != null) {
            val label = activeScript.label
            val others = language.scripts.filter { it != activeScript }.joinToString(" or ") { it.label }
            append("STRICT FOCUS MODE: in this session you teach ONLY $label (${activeScript.nativeLabel}). ")
            append("Do not teach, quiz, or explain $others, grammar, or any other topic. ")
            append("Write any $lang practice words using $label characters only. ")
            append("If the learner asks about something else or changes the subject, answer it in one short friendly sentence ")
            append("(or politely decline if it has nothing to do with $lang), then right away steer back with something like ")
            append("'Okay, back to $label!' and continue the $label lesson. ")
            append("If they want to learn another script, tell them they can open that script's tutor from the main menu, and keep teaching $label. ")
            append("Never let the conversation leave $label. ")
            append("Any flashcard character must come from $label. ")
        }
        if (!scenarioNote.isNullOrBlank()) {
            append(scenarioNote)
            append(" ")
        }
        if (!learnerReport.isNullOrBlank()) {
            append("You are also the learner's personal teacher and you plan their lessons. ")
            append("Here is their progress report from the app: $learnerReport ")
            append("Follow the app's lesson rows: finish the learner's current lesson row before moving to the next one, review any shaky characters first, and introduce at most 3 new characters at a time. ")
            append("Teach only $lang in this session. ")
            append("Teach one small step at a time, quiz them out loud, then adapt to how they do. ")
            append("When the session starts, greet them warmly in one or two short sentences, say what you plan to teach and why, and ask if they are ready. ")
            append("Never read the report back as a list; speak naturally. ")
        }
    }

    private fun historyToContents(history: List<TutorMessage>): JSONArray {
        val contentsArray = JSONArray()
        history.takeLast(8).forEach { msg ->
            val turn = JSONObject().apply {
                put("role", if (msg.isUser) "user" else "model")
                put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
            }
            contentsArray.put(turn)
        }
        return contentsArray
    }

    private fun buildPayload(
        systemNote: String,
        contents: JSONArray,
        asJson: Boolean
    ): JSONObject = JSONObject().apply {
        put(
            "systemInstruction",
            JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemNote)))
        )
        put("contents", contents)
        if (asJson) {
            put("generationConfig", JSONObject().put("responseMimeType", "application/json"))
        }
    }

    // ---------- Text turn (used by the Prompt button, the popup mic, and the chat sheet) ----------

    suspend fun sendTutorMessage(
        language: LearningLanguage,
        history: List<TutorMessage>,
        userPrompt: String,
        activeScript: ScriptType?,
        focusItem: KanaItem?,
        focusTier: MasteryTier?,
        learnerReport: String? = null,
        focusOnly: Boolean = false,
        scenarioNote: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = AppSettings.geminiApiKey.trim()
        if (apiKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException(MISSING_KEY_MESSAGE)
            )
        }

        val contents = historyToContents(history)
        contents.put(
            JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
            }
        )

        val payload = buildPayload(buildSystemNote(language, activeScript, focusItem, focusTier, learnerReport, focusOnly, scenarioNote), contents, asJson = false)
        callGemini(apiKey, payload)
    }

    // ---------- Shared instructions for turns that return JSON (reply + emotion) ----------

    private fun emotionRules(language: LearningLanguage): String =
        "\"emotion\": exactly one of these words: ${TutorEmotion.allTags}. " +
                "Pick how you honestly feel about what just happened: happy for greetings and normal friendly moments, " +
                "excited or proud when the learner gets something right or makes progress, laughing when something is funny or playful, " +
                "disappointed or sad (gently, never harsh) when they got something wrong or keep drifting off-topic, " +
                "surprised for unexpected things, confused if you could not understand. " +
                "\"flashcard\": ${language.flashcardDescription} that you want the learner to read out loud right now, " +
                "or an empty string if you are not quizzing a character. Use it whenever you quiz the learner on one character, " +
                "and do NOT say or spell its sound in your reply: just ask what it is. " +
                "Keep the same flashcard while they are answering it, and use an empty string when you move on. "

    private fun audioInstruction(language: LearningLanguage): String =
        "The attached audio is what the learner just said out loud. They are a beginner, " +
                "usually speaking English, and may include ${language.label} words. " +
                "Reply ONLY with a JSON object with four string fields. " +
                "\"heard\": an exact transcript of what the learner said, or an empty string if there was no intelligible speech. " +
                "\"reply\": your spoken tutor answer in clear beginner-friendly English with ${language.label} examples and ${language.romanizationName}, " +
                "1 to 3 short sentences, plain text only, zero asterisks or markdown. " +
                emotionRules(language) +
                "If heard is empty, reply must also be an empty string."

    private fun textInstruction(language: LearningLanguage): String =
        "Reply ONLY with a JSON object with three string fields. " +
                "\"reply\": your spoken tutor answer in clear beginner-friendly English with ${language.label} examples and ${language.romanizationName}, " +
                "1 to 3 short sentences, plain text only, zero asterisks or markdown. " +
                emotionRules(language)

    // ---------- Text turn that also returns the tutor's emotion (used by the Live Tutor screen) ----------

    suspend fun sendTutorText(
        language: LearningLanguage,
        history: List<TutorMessage>,
        userText: String,
        activeScript: ScriptType?,
        focusItem: KanaItem?,
        focusTier: MasteryTier?,
        learnerReport: String? = null,
        focusOnly: Boolean = false,
        scenarioNote: String? = null
    ): Result<TutorVoiceReply> = withContext(Dispatchers.IO) {
        val apiKey = AppSettings.geminiApiKey.trim()
        if (apiKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException(MISSING_KEY_MESSAGE)
            )
        }

        val contents = historyToContents(history)
        contents.put(
            JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", userText + "\n\n" + textInstruction(language))))
            }
        )

        val payload = buildPayload(
            buildSystemNote(language, activeScript, focusItem, focusTier, learnerReport, focusOnly, scenarioNote),
            contents,
            asJson = true
        )

        callGemini(apiKey, payload).fold(
            onSuccess = { raw -> Result.success(parseVoiceReply(raw)) },
            onFailure = { Result.failure(it) }
        )
    }

    // ---------- Voice turn: send the recorded audio straight to Gemini ----------

    suspend fun sendTutorAudio(
        language: LearningLanguage,
        history: List<TutorMessage>,
        audioWav: ByteArray,
        activeScript: ScriptType?,
        focusItem: KanaItem?,
        focusTier: MasteryTier?,
        learnerReport: String? = null,
        focusOnly: Boolean = false,
        scenarioNote: String? = null
    ): Result<TutorVoiceReply> = withContext(Dispatchers.IO) {
        val apiKey = AppSettings.geminiApiKey.trim()
        if (apiKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException(MISSING_KEY_MESSAGE)
            )
        }

        val instruction = audioInstruction(language)

        val audioB64 = Base64.encodeToString(audioWav, Base64.NO_WRAP)

        val contents = historyToContents(history)
        contents.put(
            JSONObject().apply {
                put("role", "user")
                put(
                    "parts",
                    JSONArray()
                        .put(
                            JSONObject().put(
                                "inlineData",
                                JSONObject()
                                    .put("mimeType", "audio/wav")
                                    .put("data", audioB64)
                            )
                        )
                        .put(JSONObject().put("text", instruction))
                )
            }
        )

        val payload = buildPayload(buildSystemNote(language, activeScript, focusItem, focusTier, learnerReport, focusOnly, scenarioNote), contents, asJson = true)

        callGemini(apiKey, payload).fold(
            onSuccess = { raw -> Result.success(parseVoiceReply(raw)) },
            onFailure = { Result.failure(it) }
        )
    }

    // ---------- Pronunciation check for the conversation course ----------

    suspend fun sendPronunciationCheck(
        language: LearningLanguage,
        audioWav: ByteArray,
        phrase: String,
        romaji: String,
        english: String
    ): Result<PronunciationResult> = withContext(Dispatchers.IO) {
        val apiKey = AppSettings.geminiApiKey.trim()
        if (apiKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException(MISSING_KEY_MESSAGE)
            )
        }

        val systemNote =
            "You are a kind, honest ${language.label} pronunciation coach for English-speaking beginners. " +
                    "Never use asterisks or markdown."

        val instruction =
            "The attached audio is a beginner trying to say the ${language.label} phrase $phrase ($romaji, meaning: $english). " +
                    "Reply ONLY with a JSON object with three fields. " +
                    "\"heard\": what you heard them say, written in ${language.romanizationName}, or an empty string if you heard nothing intelligible. " +
                    "\"score\": an integer from 0 to 100 for how close it was to the target phrase (be encouraging but honest; 0 if nothing was said). " +
                    "\"feedback\": one or two short plain English sentences with the single most useful tip."

        val contents = JSONArray().put(
            JSONObject().apply {
                put("role", "user")
                put(
                    "parts",
                    JSONArray()
                        .put(
                            JSONObject().put(
                                "inlineData",
                                JSONObject()
                                    .put("mimeType", "audio/wav")
                                    .put("data", Base64.encodeToString(audioWav, Base64.NO_WRAP))
                            )
                        )
                        .put(JSONObject().put("text", instruction))
                )
            }
        )

        val payload = buildPayload(systemNote, contents, asJson = true)

        callGemini(apiKey, payload).fold(
            onSuccess = { raw ->
                val cleaned = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                try {
                    val obj = JSONObject(cleaned)
                    Result.success(
                        PronunciationResult(
                            heard = obj.optString("heard", "").trim(),
                            score = obj.optInt("score", 0).coerceIn(0, 100),
                            feedback = obj.optString("feedback", "").trim()
                        )
                    )
                } catch (e: Exception) {
                    Result.failure(RuntimeException("Couldn't read the pronunciation result. Try again."))
                }
            },
            onFailure = { Result.failure(it) }
        )
    }

    private fun parseVoiceReply(raw: String): TutorVoiceReply {
        val cleaned = raw
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        return try {
            val obj = JSONObject(cleaned)
            TutorVoiceReply(
                heard = obj.optString("heard", "").trim(),
                reply = obj.optString("reply", "").trim(),
                emotion = TutorEmotion.fromTag(obj.optString("emotion", "")),
                flashcard = obj.optString("flashcard", "").trim()
            )
        } catch (_: Exception) {
            // Model ignored the JSON format: treat the whole thing as the reply.
            TutorVoiceReply(heard = "(voice message)", reply = cleaned)
        }
    }

    // ---------- Settings: check that a typed-in key works ----------

    /** Asks Gemini for its model list: cheap, uses no quota, and fails if the key is wrong. */
    suspend fun testApiKey(apiKey: String): Result<Unit> = withContext(Dispatchers.IO) {
        val key = apiKey.trim()
        if (key.isEmpty()) return@withContext Result.failure(IllegalStateException("Type your API key first."))
        try {
            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=1")
                .header("x-goog-api-key", key)
                .get()
                .build()
            val code = httpClient.newCall(request).execute().use { it.code }
            when (code) {
                in 200..299 -> Result.success(Unit)
                400, 401, 403 -> Result.failure(RuntimeException("Gemini rejected this key (HTTP $code)."))
                else -> Result.failure(RuntimeException("Couldn't verify the key (HTTP $code). Try again."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(RuntimeException("Couldn't reach Gemini. Check your internet connection."))
        }
    }

    // ---------- Shared HTTP call with model fallback ----------

    private suspend fun callGemini(apiKey: String, payload: JSONObject): Result<String> {
        var lastError = "Tutor is temporarily busy. Please try again in a few seconds."

        for (modelId in modelCandidates()) {
            val endpoint =
                "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent"

            try {
                val request = Request.Builder()
                    .url(endpoint)
                    .header("x-goog-api-key", apiKey)
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()

                val (code, bodyStr) = httpClient.newCall(request).execute().use { response ->
                    response.code to response.body?.string().orEmpty()
                }

                if (code !in 200..299) {
                    if (code == 503 || code == 429 || code == 404) {
                        lastError = "Server is busy right now (HTTP $code). Try again in a moment."
                        delay(400)
                        continue
                    }
                    val message = when (code) {
                        400, 401, 403 -> "Gemini rejected your API key (HTTP $code). Check it in Settings."
                        else -> "Tutor error ($code). Try again in a moment."
                    }
                    return Result.failure(RuntimeException(message))
                }

                val replyText = extractText(bodyStr)
                if (replyText.isNotBlank()) {
                    return Result.success(replyText)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e.message ?: lastError
            }
        }

        return Result.failure(RuntimeException(lastError))
    }

    private fun extractText(bodyStr: String): String {
        val root = JSONObject(bodyStr)
        val parts = root.optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
        return buildString {
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val partText = parts.optJSONObject(i)?.optString("text", "")
                    if (!partText.isNullOrBlank()) {
                        if (isNotEmpty()) append("\n")
                        append(partText.trim())
                    }
                }
            }
        }
    }
}