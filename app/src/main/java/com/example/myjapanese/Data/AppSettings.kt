package com.example.myjapanese.Data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * App-wide settings, saved on the device.
 *
 * The Gemini API key is typed in by the learner (Settings → bottom of the page) instead of being
 * built into the app, so it never ships inside the APK or lives in the GitHub repo.
 *
 * Every value is Compose state, so screens update the moment a setting changes.
 * Call [init] once (MainActivity.onCreate does this) before reading anything.
 */
/** Visual themes the learner can switch between in Settings. */
enum class AppTheme(val label: String, val blurb: String) {
    MIDNIGHT("Midnight Indigo", "Deep navy with a pink-orange glow"),
    POP("Pop Tiles", "Slate background with bright pastel tiles")
}

object AppSettings {
    const val MODEL_AUTO = "auto"

    /** The Fish Audio voice the app starts with. The learner can swap it in Settings. */
    const val DEFAULT_FISH_VOICE_ID = "858b24cb9342444f92da080e768a10e2"

    private const val PREFS_NAME = "myjapanese_settings"
    private const val KEY_API_KEY = "gemini_api_key"
    private const val KEY_MODEL = "tutor_model"
    private const val KEY_SOUND = "sound_effects"
    private const val KEY_REMINDERS = "study_reminders"
    private const val KEY_TUTOR_SPEAKS = "tutor_speaks"
    private const val KEY_CAPTIONS = "captions_default"
    private const val KEY_SPEECH_RATE = "speech_rate"
    private const val KEY_THEME = "app_theme"
    private const val KEY_FISH_ENABLED = "fish_enabled"
    private const val KEY_FISH_API_KEY = "fish_api_key"
    private const val KEY_FISH_VOICE = "fish_voice_id"

    private var prefs: SharedPreferences? = null

    var geminiApiKey by mutableStateOf("")
        private set
    var tutorModel by mutableStateOf(MODEL_AUTO)
        private set
    var soundEffects by mutableStateOf(true)
        private set
    var studyReminders by mutableStateOf(true)
        private set
    var tutorSpeaksReplies by mutableStateOf(true)
        private set
    var captionsByDefault by mutableStateOf(true)
        private set
    var speechRate by mutableStateOf(1.0f)
        private set
    var theme by mutableStateOf(AppTheme.MIDNIGHT)
        private set
    var fishEnabled by mutableStateOf(false)
        private set
    var fishApiKey by mutableStateOf("")
        private set
    var fishVoiceId by mutableStateOf(DEFAULT_FISH_VOICE_ID)
        private set

    val hasApiKey: Boolean get() = geminiApiKey.isNotBlank()

    /** True when the Fish Audio voice is switched on and has everything it needs. */
    val fishReady: Boolean
        get() = fishEnabled && fishApiKey.isNotBlank() && fishVoiceId.isNotBlank()

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = p
        geminiApiKey = p.getString(KEY_API_KEY, "").orEmpty()
        tutorModel = p.getString(KEY_MODEL, MODEL_AUTO) ?: MODEL_AUTO
        soundEffects = p.getBoolean(KEY_SOUND, true)
        studyReminders = p.getBoolean(KEY_REMINDERS, true)
        tutorSpeaksReplies = p.getBoolean(KEY_TUTOR_SPEAKS, true)
        captionsByDefault = p.getBoolean(KEY_CAPTIONS, true)
        speechRate = p.getFloat(KEY_SPEECH_RATE, 1.0f)
        fishEnabled = p.getBoolean(KEY_FISH_ENABLED, false)
        fishApiKey = p.getString(KEY_FISH_API_KEY, "").orEmpty()
        fishVoiceId = p.getString(KEY_FISH_VOICE, DEFAULT_FISH_VOICE_ID) ?: DEFAULT_FISH_VOICE_ID
        theme = AppTheme.entries.firstOrNull { it.name == p.getString(KEY_THEME, null) } ?: AppTheme.MIDNIGHT
    }

    fun saveApiKey(key: String) {
        // Keys are pasted, so strip stray spaces, line breaks and quotes
        val cleaned = key.trim().trim('"', '\'').trim()
        geminiApiKey = cleaned
        prefs?.edit()?.putString(KEY_API_KEY, cleaned)?.apply()
    }

    fun clearApiKey() = saveApiKey("")

    fun updateTutorModel(value: String) {
        tutorModel = value
        prefs?.edit()?.putString(KEY_MODEL, value)?.apply()
    }

    fun updateSoundEffects(value: Boolean) {
        soundEffects = value
        prefs?.edit()?.putBoolean(KEY_SOUND, value)?.apply()
    }

    fun updateStudyReminders(value: Boolean) {
        studyReminders = value
        prefs?.edit()?.putBoolean(KEY_REMINDERS, value)?.apply()
    }

    fun updateTutorSpeaksReplies(value: Boolean) {
        tutorSpeaksReplies = value
        prefs?.edit()?.putBoolean(KEY_TUTOR_SPEAKS, value)?.apply()
    }

    fun updateCaptionsByDefault(value: Boolean) {
        captionsByDefault = value
        prefs?.edit()?.putBoolean(KEY_CAPTIONS, value)?.apply()
    }

    fun updateSpeechRate(value: Float) {
        speechRate = value.coerceIn(0.5f, 1.5f)
        prefs?.edit()?.putFloat(KEY_SPEECH_RATE, speechRate)?.apply()
    }

    fun updateTheme(value: AppTheme) {
        theme = value
        prefs?.edit()?.putString(KEY_THEME, value.name)?.apply()
    }

    fun updateFishEnabled(value: Boolean) {
        fishEnabled = value
        prefs?.edit()?.putBoolean(KEY_FISH_ENABLED, value)?.apply()
    }

    fun saveFishApiKey(key: String) {
        val cleaned = key.trim().trim('"', '\'').trim()
        fishApiKey = cleaned
        prefs?.edit()?.putString(KEY_FISH_API_KEY, cleaned)?.apply()
    }

    fun clearFishApiKey() = saveFishApiKey("")

    /** Accepts a bare ID, or a whole fish.audio link (the ID is picked out of it). */
    fun updateFishVoiceId(input: String) {
        val trimmed = input.trim()
        val id = when {
            "modelId=" in trimmed -> trimmed.substringAfter("modelId=").substringBefore("&").substringBefore("#")
            "/m/" in trimmed -> trimmed.substringAfter("/m/").substringBefore("?").substringBefore("/").substringBefore("#")
            else -> trimmed
        }
        fishVoiceId = id
        prefs?.edit()?.putString(KEY_FISH_VOICE, id)?.apply()
    }

    /** Back to defaults. Deliberately leaves the API key alone. */
    fun resetPreferences() {
        updateTutorModel(MODEL_AUTO)
        updateSoundEffects(true)
        updateStudyReminders(true)
        updateTutorSpeaksReplies(true)
        updateCaptionsByDefault(true)
        updateSpeechRate(1.0f)
        updateTheme(AppTheme.MIDNIGHT)
        updateFishEnabled(false)
        updateFishVoiceId(DEFAULT_FISH_VOICE_ID)
    }
}
