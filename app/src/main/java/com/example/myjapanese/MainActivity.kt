package com.example.myjapanese

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.example.myjapanese.Data.AppSettings
import com.example.myjapanese.Logic.FishVoicePlayer
import com.example.myjapanese.Logic.StudyReminderScheduler
import com.example.myjapanese.Model.LearningLanguage
import com.example.myjapanese.Theme.MyJapaneseTheme
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    private val fishPlayer by lazy { FishVoicePlayer(this) }
    private val japaneseLocale: Locale = Locale.JAPANESE
    private val koreanLocale: Locale = Locale.KOREAN
    private val chineseLocale: Locale = Locale.SIMPLIFIED_CHINESE
    private val englishLocale: Locale = Locale.US
    private val readyVoices = mutableSetOf<Locale>()

    /** The language picked on the start screen; decides how Chinese characters (漢字 / 汉字) are read. */
    private var activeLanguage = LearningLanguage.JAPANESE

    // Mixed English + target-language speech is spoken one segment at a time, each in the right voice
    private data class Segment(val text: String, val locale: Locale)

    private val segmentQueue = ArrayDeque<Segment>()
    private var speechGeneration = 0

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppSettings.init(this)

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                listOf(japaneseLocale, koreanLocale, chineseLocale, englishLocale).forEach { locale ->
                    if (engine.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE) {
                        readyVoices.add(locale)
                    }
                }

                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        advanceAfter(utteranceId)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        advanceAfter(utteranceId)
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        advanceAfter(utteranceId)
                    }
                })
            }
        }

        // Android 13+ needs this permission before study reminders can show
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            MyJapaneseTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    JapaneseAppRoot(
                        onSpeak = { text -> speakMixed(text) },
                        onLanguageChanged = { language -> activeLanguage = language }
                    )
                }
            }
        }
    }

    // Opening the app clears any reminder and restarts the 24h countdown...
    override fun onStart() {
        super.onStart()
        StudyReminderScheduler.recordAppActivityAndReschedule(this)
    }

    // ...and leaving the app restarts it again, so "last studied" is the last time you used the app
    override fun onStop() {
        StudyReminderScheduler.recordAppActivityAndReschedule(this)
        super.onStop()
    }

    // ---------- Speech ----------

    /**
     * Speaks text. When the Fish Audio voice is switched on in Settings it speaks the whole line;
     * if that fails (no internet, bad key, out of credit) the phone's own voice takes over.
     * Empty text = stop.
     */
    private fun speakMixed(text: String) {
        fishPlayer.stop()
        val cleaned = text.trim()
        if (cleaned.isNotEmpty() && AppSettings.fishReady) {
            // Stop the phone voice, then let Fish speak the line without the "(romaji)" brackets
            speechGeneration++
            segmentQueue.clear()
            tts?.stop()
            fishPlayer.speak(
                text = cleaned.replace(romanizationAfterNative, "\$1"),
                onFailed = { reason ->
                    Toast.makeText(this, "$reason Using the phone voice instead.", Toast.LENGTH_SHORT).show()
                    speakWithPhoneVoice(cleaned)
                }
            )
            return
        }
        speakWithPhoneVoice(text)
    }

    /** Speaks with the phone's voices: Japanese, Korean or Chinese for those parts, English for the rest. */
    private fun speakWithPhoneVoice(text: String) {
        val engine = tts ?: return
        speechGeneration++
        segmentQueue.clear()
        engine.stop()

        val cleaned = text.trim()
        if (cleaned.isEmpty()) return

        splitByLanguage(cleaned).forEach { segmentQueue.add(it) }
        speakNextSegment()
    }

    private fun speakNextSegment() {
        val engine = tts ?: return
        val next = segmentQueue.removeFirstOrNull() ?: return
        engine.language = next.locale
        engine.setSpeechRate(AppSettings.speechRate)
        engine.speak(next.text, TextToSpeech.QUEUE_FLUSH, null, speechGeneration.toString())
    }

    private fun advanceAfter(utteranceId: String?) {
        val generation = utteranceId?.toIntOrNull() ?: return
        runOnUiThread {
            // Ignore callbacks from speech that was already replaced or stopped
            if (generation == speechGeneration) speakNextSegment()
        }
    }

    private fun isKana(c: Char): Boolean =
        c in '\u3040'..'\u30FF' ||   // hiragana + katakana
                c in '\uFF66'..'\uFF9F'     // half-width katakana

    private fun isHan(c: Char): Boolean =
        c in '\u3400'..'\u4DBF' ||   // CJK extension A
                c in '\u4E00'..'\u9FFF' ||   // CJK unified ideographs
                c == '\u3005'                // 々

    private fun isHangul(c: Char): Boolean =
        c in '\uAC00'..'\uD7AF' ||   // syllable blocks 가-힣
                c in '\u1100'..'\u11FF' ||   // jamo
                c in '\u3130'..'\u318F'     // compatibility jamo ㄱ ㅏ

    /** Which voice a character needs, or null for spaces and punctuation. */
    private fun voiceFor(c: Char): Locale? = when {
        isKana(c) -> japaneseLocale
        isHangul(c) -> koreanLocale
        isHan(c) -> if (activeLanguage == LearningLanguage.CHINESE) chineseLocale else japaneseLocale
        c.isLetterOrDigit() -> englishLocale
        else -> null // spaces and punctuation stay with whatever is being spoken
    }

    // "あ (a)", "안녕 (annyeong)", "你好 (nǐ hǎo)" -> keep only the native script:
    // the romanization in brackets is for reading on screen, not for the voice
    private val romanizationAfterNative =
        Regex("([\\u3040-\\u30FF\\u3400-\\u4DBF\\u4E00-\\u9FFF\\uAC00-\\uD7AF\\u3130-\\u318F？?！!。，、]+)\\s*[(（][A-Za-zāáǎàēéěèīíǐìōóǒòūúǔùǖǘǚǜüĀÁǍÀĒÉĚÈĪÍǏÌŌÓǑÒŪÚǓÙÜ\\s'’·\\-/,.?!]+[)）]")

    private fun splitByLanguage(text: String): List<Segment> {
        val prepared = text.replace(romanizationAfterNative, "\$1")
        val result = mutableListOf<Segment>()
        val buffer = StringBuilder()
        var currentVoice: Locale? = null

        fun flush() {
            val piece = buffer.toString().trim()
            val voice = currentVoice
            if (voice != null && piece.isNotEmpty() && piece.any { it.isLetterOrDigit() } && voice in readyVoices) {
                result.add(Segment(piece, voice))
            }
            buffer.clear()
        }

        for (c in prepared) {
            val voice = voiceFor(c)
            if (voice != null && currentVoice != null && voice != currentVoice) {
                flush()
            }
            if (voice != null) currentVoice = voice
            buffer.append(c)
        }
        flush()
        return result
    }

    override fun onDestroy() {
        fishPlayer.release()
        segmentQueue.clear()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}