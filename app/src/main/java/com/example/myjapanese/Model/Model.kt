package com.example.myjapanese.Model

import androidx.compose.ui.graphics.Color
import com.example.myjapanese.Theme.AccentAmber
import com.example.myjapanese.Theme.AccentMint
import com.example.myjapanese.Theme.AccentRose
import com.example.myjapanese.Theme.AccentViolet
import com.example.myjapanese.Theme.TextMuted

/**
 * The language the learner chose on the start screen.
 * Every screen, quiz, tutor prompt and voice reads from this, and each language keeps its own saved progress.
 */
enum class LearningLanguage(
    val label: String,
    val nativeName: String,
    /** One big character shown on the language picker card. */
    val glyph: String,
    val greeting: String,
    val appTitle: String,
    /** What the Latin spelling is called: romaji, romanization or pinyin. */
    val romanizationName: String,
    val examTitle: String,
    val examShortLabel: String,
    val conversationNativeLabel: String,
    /** Example the AI tutor copies for "native script (romanization)". */
    val tutorExample: String,
    /** How the AI tutor should describe a single flashcard character. */
    val flashcardDescription: String,
    val politeNote: String,
    val pickerBlurb: String,
    /** BCP-47 tag for text-to-speech and the Google voice dialog. */
    val localeTag: String
) {
    JAPANESE(
        label = "Japanese",
        nativeName = "日本語",
        glyph = "あ",
        greeting = "こんにちは",
        appTitle = "NIHONGO WORKBENCH",
        romanizationName = "romaji",
        examTitle = "Kana Mastery Exam",
        examShortLabel = "Kana Exam",
        conversationNativeLabel = "かいわ",
        tutorExample = "こんにちは (konnichiwa)",
        flashcardDescription = "a single Japanese character (one hiragana, katakana or kanji)",
        politeNote = "Polite Japanese that works with anyone.",
        pickerBlurb = "Hiragana, Katakana & Kanji",
        localeTag = "ja-JP"
    ),
    KOREAN(
        label = "Korean",
        nativeName = "한국어",
        glyph = "한",
        greeting = "안녕하세요",
        appTitle = "HANGUL WORKBENCH",
        romanizationName = "romanization",
        examTitle = "Hangul Mastery Exam",
        examShortLabel = "Hangul Exam",
        conversationNativeLabel = "회화",
        tutorExample = "안녕하세요 (annyeonghaseyo)",
        flashcardDescription = "a single Korean Hangul letter or syllable block (for example ㄱ, ㅏ or 가)",
        politeNote = "Polite Korean (-요 / -니다 endings) that works with anyone.",
        pickerBlurb = "Hangul vowels, consonants & syllables",
        localeTag = "ko-KR"
    ),
    CHINESE(
        label = "Chinese",
        nativeName = "中文",
        glyph = "中",
        greeting = "你好",
        appTitle = "ZHONGWEN WORKBENCH",
        romanizationName = "pinyin",
        examTitle = "Hanzi Mastery Exam",
        examShortLabel = "Hanzi Exam",
        conversationNativeLabel = "会话",
        tutorExample = "你好 (nǐ hǎo)",
        flashcardDescription = "a single simplified Chinese character (hanzi)",
        politeNote = "Mandarin in simplified characters, polite enough for anyone.",
        pickerBlurb = "Mandarin • Pinyin & simplified Hanzi",
        localeTag = "zh-CN"
    );

    /** Follows the active theme, so it can't be a constructor value. */
    val accent: Color
        get() = when (this) {
            JAPANESE -> AccentAmber
            KOREAN -> AccentViolet
            CHINESE -> AccentRose
        }

    /** The script menus shown for this language, in lesson order. */
    val scripts: List<ScriptType>
        get() = ScriptType.entries.filter { it.language == this }

    /** Scripts mixed together in this language's mastery exam. */
    val examScripts: List<ScriptType>
        get() = when (this) {
            JAPANESE -> listOf(ScriptType.HIRAGANA, ScriptType.KATAKANA)
            KOREAN -> listOf(ScriptType.HANGUL_VOWELS, ScriptType.HANGUL_CONSONANTS)
            CHINESE -> scripts
        }

    /** "romaji" -> "Romaji" for buttons and labels. */
    val romanizationLabel: String
        get() = romanizationName.replaceFirstChar { it.uppercase() }

    companion object {
        fun fromName(name: String?): LearningLanguage? = entries.firstOrNull { it.name == name }
    }
}

enum class ScriptType(
    val label: String,
    val nativeLabel: String,
    val subtitle: String,
    val language: LearningLanguage
) {
    HIRAGANA("Hiragana", "ひらがな", "All 46 basic phonetic kana", LearningLanguage.JAPANESE),
    KATAKANA("Katakana", "カタカナ", "All 46 basic loanword kana", LearningLanguage.JAPANESE),
    KANJI("Kanji", "漢字", "Core meaning characters", LearningLanguage.JAPANESE),

    HANGUL_VOWELS("Hangul Vowels", "모음", "All 21 basic & compound vowels", LearningLanguage.KOREAN),
    HANGUL_CONSONANTS("Hangul Consonants", "자음", "All 19 basic, aspirated & tense consonants", LearningLanguage.KOREAN),
    HANGUL_SYLLABLES("Syllable Blocks", "글자", "Put letters together into real blocks", LearningLanguage.KOREAN),

    HANZI_NUMBERS("Numbers", "数字", "Zero to ten thousand", LearningLanguage.CHINESE),
    HANZI_CORE("Core Hanzi", "汉字", "Nature, people & size", LearningLanguage.CHINESE),
    HANZI_DAILY("Everyday Hanzi", "常用字", "Pronouns & everyday verbs", LearningLanguage.CHINESE);

    /** First script of a language is amber, then violet, then rose, in the active theme's colors. */
    val accent: Color
        get() = listOf(AccentAmber, AccentViolet, AccentRose)[language.scripts.indexOf(this).coerceAtLeast(0) % 3]

    /** Hiragana and Katakana use the classic あいうえお grid; everything else is laid out by lesson row. */
    val usesKanaGrid: Boolean
        get() = this == HIRAGANA || this == KATAKANA
}

enum class StudyMode(val label: String) {
    FLASHCARD("Flashcard"),
    WRITING("Writing")
}

enum class QuizMode {
    PROGRESSIVE,
    COMPREHENSIVE_EXAM
}

enum class MasteryTier(
    val label: String,
    val shortBadge: String,
    val color: Color
) {
    UNRANKED("New", "", TextMuted),
    FAMILIAR("Familiar", "I", Color(0xFF38BDF8)),
    PROFICIENT("Proficient", "II", AccentAmber),
    MASTERED_1("Mastered I", "★1", AccentMint),
    MASTERED_2("Mastered II", "★2", Color(0xFF2DD4BF)),
    MASTERED_3("Mastered III", "★3", Color(0xFF818CF8)),
    MASTERED_4("Mastered IV", "★4", Color(0xFFF472B6)),
    MASTERED_5("Mastered V", "★5", Color(0xFFFACC15));

    val isMasteredOrAbove: Boolean
        get() = ordinal >= MASTERED_1.ordinal
}

data class CharacterStats(
    val char: String,
    val attempts: Int = 0,
    val correct: Int = 0,
    val currentStreak: Int = 0,
    val totalCorrectResponseMs: Long = 0L,
    val distinctSessionsCorrect: Int = 0,
    val lastSessionId: Int = -1,
    val examAttempts: Int = 0,
    val examCorrect: Int = 0,
    val examDistinctSessions: Int = 0,
    val lastExamSessionId: Int = -1
) {
    val accuracyPercent: Int
        get() = if (attempts == 0) 0 else ((correct.toFloat() / attempts) * 100f).toInt()

    val examAccuracyPercent: Int
        get() = if (examAttempts == 0) 0 else ((examCorrect.toFloat() / examAttempts) * 100f).toInt()

    val avgResponseSeconds: Float
        get() = if (correct == 0) 0f else (totalCorrectResponseMs.toFloat() / correct) / 1000f

    val tier: MasteryTier
        get() {
            val baseMastered = correct >= 8 &&
                    accuracyPercent >= 85 &&
                    currentStreak >= 5 &&
                    distinctSessionsCorrect >= 3 &&
                    avgResponseSeconds in 0.1f..4.0f

            if (baseMastered) {
                if (examCorrect >= 15 && examDistinctSessions >= 10 && examAccuracyPercent >= 96 && avgResponseSeconds <= 2.5f) {
                    return MasteryTier.MASTERED_5
                }
                if (examCorrect >= 10 && examDistinctSessions >= 6 && examAccuracyPercent >= 93 && avgResponseSeconds <= 3.0f) {
                    return MasteryTier.MASTERED_4
                }
                if (examCorrect >= 6 && examDistinctSessions >= 4 && examAccuracyPercent >= 90 && avgResponseSeconds <= 3.5f) {
                    return MasteryTier.MASTERED_3
                }
                if (examCorrect >= 3 && examDistinctSessions >= 2 && examAccuracyPercent >= 85) {
                    return MasteryTier.MASTERED_2
                }
                return MasteryTier.MASTERED_1
            }

            val isProficient = correct >= 5 &&
                    accuracyPercent >= 75 &&
                    currentStreak >= 3

            if (isProficient) return MasteryTier.PROFICIENT

            if (correct >= 2) return MasteryTier.FAMILIAR

            return MasteryTier.UNRANKED
        }

    fun nextTierRequirement(): String = when (tier) {
        MasteryTier.UNRANKED -> "Quiz: get ${2 - correct} more right for Familiar"
        MasteryTier.FAMILIAR -> "Proficient: 5+ right, 75%+ acc & 3 streak"
        MasteryTier.PROFICIENT -> buildList {
            if (correct < 8) add("${8 - correct} more right")
            if (accuracyPercent < 85) add("85%+ acc ($accuracyPercent%)")
            if (currentStreak < 5) add("5 streak ($currentStreak)")
            if (distinctSessionsCorrect < 3) add("${3 - distinctSessionsCorrect} more sessions")
            if (avgResponseSeconds > 4.0f) add("≤ 4.0s (${"%.1f".format(avgResponseSeconds)}s)")
        }.joinToString(" • ").ifEmpty { "Keep streak alive!" }
        MasteryTier.MASTERED_1 -> "Exam for ★2: $examCorrect/3 hits • $examDistinctSessions/2 exams • $examAccuracyPercent%/85% acc"
        MasteryTier.MASTERED_2 -> "Exam for ★3: $examCorrect/6 hits • $examDistinctSessions/4 exams • $examAccuracyPercent%/90% acc"
        MasteryTier.MASTERED_3 -> "Exam for ★4: $examCorrect/10 hits • $examDistinctSessions/6 exams • $examAccuracyPercent%/93% acc"
        MasteryTier.MASTERED_4 -> "Exam for ★5: $examCorrect/15 hits • $examDistinctSessions/10 exams • $examAccuracyPercent%/96% acc"
        MasteryTier.MASTERED_5 -> "PEAK ★5 • Exam Acc: $examAccuracyPercent% ($examCorrect/$examAttempts) •${"%.1f".format(avgResponseSeconds)}s"
    }
}

/**
 * One character to learn. The name is from the Japanese-only days; it's also used for Hangul and Hanzi.
 * [romaji] holds the romanization for every language (romaji, Revised Romanization or pinyin).
 * [speech] is what the voice reads out: e.g. a lone Hangul vowel ㅏ is spoken as the syllable 아.
 */
data class KanaItem(
    val char: String,
    val romaji: String,
    val hint: String,
    val speech: String = char
)

data class QuizRecord(
    val id: Int,
    val label: String,
    val accent: Color,
    val score: Int,
    val total: Int,
    val accuracyPercent: Int
)

data class WritingEvaluation(
    val rating: String,
    val scorePercent: Int,
    val feedback: String,
    val color: Color,
    /** True when the recognizer couldn't judge the writing (messy / scribble / several characters): ask to try again, don't penalize. */
    val needsRetry: Boolean = false,
    /** Pass/fail verdict from the handwriting recognizer; null when the old geometric grader produced this result. */
    val passed: Boolean? = null,
    /** What the recognizer thinks was written (kana only), for feedback and the debug panel. */
    val recognized: String? = null,
    /** Debug-only details (candidates, probabilities, latency). */
    val debugInfo: String? = null
)