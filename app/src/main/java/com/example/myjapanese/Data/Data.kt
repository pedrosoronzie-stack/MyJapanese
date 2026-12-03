package com.example.myjapanese.Data

import android.content.Context
import com.example.myjapanese.Model.CharacterStats
import com.example.myjapanese.Model.KanaItem
import com.example.myjapanese.Model.LearningLanguage
import com.example.myjapanese.Model.QuizRecord
import com.example.myjapanese.Model.ScriptType
import com.example.myjapanese.Theme.AccentAmber
import com.example.myjapanese.Theme.AccentMint
import org.json.JSONArray
import org.json.JSONObject

private val hiraganaList = listOf(
    KanaItem("あ", "a", "ah"),
    KanaItem("い", "i", "ee"),
    KanaItem("う", "u", "oo (unrounded)"),
    KanaItem("え", "e", "eh"),
    KanaItem("お", "o", "oh"),
    KanaItem("か", "ka", "ka"),
    KanaItem("き", "ki", "ki"),
    KanaItem("く", "ku", "ku"),
    KanaItem("け", "ke", "ke"),
    KanaItem("こ", "ko", "ko"),
    KanaItem("さ", "sa", "sa"),
    KanaItem("し", "shi", "shi"),
    KanaItem("す", "su", "su"),
    KanaItem("せ", "se", "se"),
    KanaItem("そ", "so", "so"),
    KanaItem("た", "ta", "ta"),
    KanaItem("ち", "chi", "chi"),
    KanaItem("つ", "tsu", "tsu"),
    KanaItem("て", "te", "te"),
    KanaItem("と", "to", "to"),
    KanaItem("な", "na", "na"),
    KanaItem("に", "ni", "ni"),
    KanaItem("ぬ", "nu", "nu"),
    KanaItem("ね", "ne", "ne"),
    KanaItem("の", "no", "no"),
    KanaItem("は", "ha", "ha"),
    KanaItem("ひ", "hi", "hi"),
    KanaItem("ふ", "fu", "fu (soft bilabial)"),
    KanaItem("へ", "he", "he"),
    KanaItem("ほ", "ho", "ho"),
    KanaItem("ま", "ma", "ma"),
    KanaItem("み", "mi", "mi"),
    KanaItem("む", "mu", "mu"),
    KanaItem("め", "me", "me"),
    KanaItem("も", "mo", "mo"),
    KanaItem("や", "ya", "ya"),
    KanaItem("ゆ", "yu", "yu"),
    KanaItem("よ", "yo", "yo"),
    KanaItem("ら", "ra", "ra (light tap)"),
    KanaItem("り", "ri", "ri"),
    KanaItem("る", "ru", "ru"),
    KanaItem("れ", "re", "re"),
    KanaItem("ろ", "ro", "ro"),
    KanaItem("わ", "wa", "wa"),
    KanaItem("を", "wo / o", "object particle"),
    KanaItem("ん", "n", "syllabic nasal")
)

private val katakanaList = listOf(
    KanaItem("ア", "a", "ah"),
    KanaItem("イ", "i", "ee"),
    KanaItem("ウ", "u", "oo (unrounded)"),
    KanaItem("エ", "e", "eh"),
    KanaItem("オ", "o", "oh"),
    KanaItem("カ", "ka", "ka"),
    KanaItem("キ", "ki", "ki"),
    KanaItem("ク", "ku", "ku"),
    KanaItem("ケ", "ke", "ke"),
    KanaItem("コ", "ko", "ko"),
    KanaItem("サ", "sa", "sa"),
    KanaItem("シ", "shi", "shi"),
    KanaItem("ス", "su", "su"),
    KanaItem("セ", "se", "se"),
    KanaItem("ソ", "so", "so"),
    KanaItem("タ", "ta", "ta"),
    KanaItem("チ", "chi", "chi"),
    KanaItem("ツ", "tsu", "tsu"),
    KanaItem("テ", "te", "te"),
    KanaItem("ト", "to", "to"),
    KanaItem("ナ", "na", "na"),
    KanaItem("ニ", "ni", "ni"),
    KanaItem("ヌ", "nu", "nu"),
    KanaItem("ネ", "ne", "ne"),
    KanaItem("ノ", "no", "no"),
    KanaItem("ハ", "ha", "ha"),
    KanaItem("ヒ", "hi", "hi"),
    KanaItem("フ", "fu", "fu (soft bilabial)"),
    KanaItem("ヘ", "he", "he"),
    KanaItem("ホ", "ho", "ho"),
    KanaItem("マ", "ma", "ma"),
    KanaItem("ミ", "mi", "mi"),
    KanaItem("ム", "mu", "mu"),
    KanaItem("メ", "me", "me"),
    KanaItem("モ", "mo", "mo"),
    KanaItem("ヤ", "ya", "ya"),
    KanaItem("ユ", "yu", "yu"),
    KanaItem("ヨ", "yo", "yo"),
    KanaItem("ラ", "ra", "ra (light tap)"),
    KanaItem("リ", "ri", "ri"),
    KanaItem("ル", "ru", "ru"),
    KanaItem("レ", "re", "re"),
    KanaItem("ロ", "ro", "ro"),
    KanaItem("ワ", "wa", "wa"),
    KanaItem("ヲ", "wo / o", "object particle"),
    KanaItem("ン", "n", "syllabic nasal")
)

private val kanjiList = listOf(
    KanaItem("日", "nichi / hi", "Sun / Day"),
    KanaItem("月", "getsu / tsuki", "Moon / Month"),
    KanaItem("火", "ka / hi", "Fire"),
    KanaItem("水", "sui / mizu", "Water"),
    KanaItem("木", "moku / ki", "Tree / Wood"),
    KanaItem("金", "kin / kane", "Gold / Money"),
    KanaItem("土", "do / tsuchi", "Earth / Soil"),
    KanaItem("山", "san / yama", "Mountain"),
    KanaItem("川", "sen / kawa", "River"),
    KanaItem("人", "jin / hito", "Person"),
    KanaItem("本", "hon / moto", "Book / Origin"),
    KanaItem("語", "go / kataru", "Language / Word")
)

// ---------- Korean (Hangul) ----------
// Romanization follows the Revised Romanization of Korean (the system used on Korean road signs).
// A lone vowel is spoken with the silent ㅇ in front (ㅏ -> 아), and a lone consonant with ㅏ after it (ㄱ -> 가).

private val hangulVowelList = listOf(
    KanaItem("ㅏ", "a", "a as in 'father'", speech = "아"),
    KanaItem("ㅓ", "eo", "open 'uh', like 'up'", speech = "어"),
    KanaItem("ㅗ", "o", "rounded 'oh'", speech = "오"),
    KanaItem("ㅜ", "u", "'oo' as in 'moon'", speech = "우"),
    KanaItem("ㅡ", "eu", "'oo' with flat, unrounded lips", speech = "으"),
    KanaItem("ㅣ", "i", "'ee' as in 'see'", speech = "이"),
    KanaItem("ㅑ", "ya", "ㅏ with a y-sound: 'ya'", speech = "야"),
    KanaItem("ㅕ", "yeo", "ㅓ with a y-sound: 'yuh'", speech = "여"),
    KanaItem("ㅛ", "yo", "ㅗ with a y-sound: 'yo'", speech = "요"),
    KanaItem("ㅠ", "yu", "ㅜ with a y-sound: 'you'", speech = "유"),
    KanaItem("ㅐ", "ae", "'e' as in 'bed' (ㅏ + ㅣ)", speech = "애"),
    KanaItem("ㅔ", "e", "'e' as in 'bed' (ㅓ + ㅣ)", speech = "에"),
    KanaItem("ㅒ", "yae", "'ye' as in 'yes' (rare)", speech = "얘"),
    KanaItem("ㅖ", "ye", "'ye' as in 'yes'", speech = "예"),
    KanaItem("ㅘ", "wa", "ㅗ + ㅏ: 'wa'", speech = "와"),
    KanaItem("ㅙ", "wae", "ㅗ + ㅐ: 'we' as in 'wet'", speech = "왜"),
    KanaItem("ㅚ", "oe", "ㅗ + ㅣ: usually said 'we'", speech = "외"),
    KanaItem("ㅝ", "wo", "ㅜ + ㅓ: 'wuh'", speech = "워"),
    KanaItem("ㅞ", "we", "ㅜ + ㅔ: 'we' as in 'wet'", speech = "웨"),
    KanaItem("ㅟ", "wi", "ㅜ + ㅣ: 'wee'", speech = "위"),
    KanaItem("ㅢ", "ui", "ㅡ + ㅣ: 'eu-ee' in one beat", speech = "의")
)

private val hangulConsonantList = listOf(
    KanaItem("ㄱ", "g", "giyeok • g in 'go' (k at a syllable's end)", speech = "가"),
    KanaItem("ㄴ", "n", "nieun • n in 'no'", speech = "나"),
    KanaItem("ㄷ", "d", "digeut • d in 'do' (t at a syllable's end)", speech = "다"),
    KanaItem("ㄹ", "r", "rieul • light r/l tap (l at a syllable's end)", speech = "라"),
    KanaItem("ㅁ", "m", "mieum • m in 'me'", speech = "마"),
    KanaItem("ㅂ", "b", "bieup • b in 'bus' (p at a syllable's end)", speech = "바"),
    KanaItem("ㅅ", "s", "siot • s in 'sun' (sh before ㅣ)", speech = "사"),
    KanaItem("ㅇ", "ng", "ieung • silent at the start, 'ng' at the end", speech = "아"),
    KanaItem("ㅈ", "j", "jieut • j in 'jam'", speech = "자"),
    KanaItem("ㅎ", "h", "hieut • h in 'hat'", speech = "하"),
    KanaItem("ㅊ", "ch", "chieut • ch with a puff of air", speech = "차"),
    KanaItem("ㅋ", "k", "kieuk • k with a puff of air", speech = "카"),
    KanaItem("ㅌ", "t", "tieut • t with a puff of air", speech = "타"),
    KanaItem("ㅍ", "p", "pieup • p with a puff of air", speech = "파"),
    KanaItem("ㄲ", "kk", "ssang-giyeok • tense k, no air", speech = "까"),
    KanaItem("ㄸ", "tt", "ssang-digeut • tense t, no air", speech = "따"),
    KanaItem("ㅃ", "pp", "ssang-bieup • tense p, no air", speech = "빠"),
    KanaItem("ㅆ", "ss", "ssang-siot • tense, hissing s", speech = "싸"),
    KanaItem("ㅉ", "jj", "ssang-jieut • tense j, no air", speech = "짜")
)

private val hangulSyllableList = listOf(
    KanaItem("가", "ga", "ㄱ + ㅏ"),
    KanaItem("나", "na", "ㄴ + ㅏ • also means 'I / me'"),
    KanaItem("다", "da", "ㄷ + ㅏ • also means 'all'"),
    KanaItem("라", "ra", "ㄹ + ㅏ"),
    KanaItem("마", "ma", "ㅁ + ㅏ"),
    KanaItem("바", "ba", "ㅂ + ㅏ"),
    KanaItem("사", "sa", "ㅅ + ㅏ • also means 'four' (Sino-Korean)"),
    KanaItem("아", "a", "silent ㅇ + ㅏ • also 'ah!'"),
    KanaItem("자", "ja", "ㅈ + ㅏ • also means 'ruler'"),
    KanaItem("하", "ha", "ㅎ + ㅏ"),
    KanaItem("고", "go", "ㄱ + ㅗ (vowel goes under)"),
    KanaItem("노", "no", "ㄴ + ㅗ"),
    KanaItem("두", "du", "ㄷ + ㅜ • also means 'two' (native)"),
    KanaItem("무", "mu", "ㅁ + ㅜ • also means 'radish'"),
    KanaItem("기", "gi", "ㄱ + ㅣ (vowel goes beside)"),
    KanaItem("한", "han", "ㅎ + ㅏ + ㄴ • as in 한국 (Korea)"),
    KanaItem("국", "guk", "ㄱ + ㅜ + ㄱ • soup / country"),
    KanaItem("말", "mal", "ㅁ + ㅏ + ㄹ • speech / horse"),
    KanaItem("물", "mul", "ㅁ + ㅜ + ㄹ • water"),
    KanaItem("밥", "bap", "ㅂ + ㅏ + ㅂ • rice / meal")
)

// ---------- Chinese (Mandarin, simplified Hanzi) ----------
// Pinyin is written with tone marks: ā (1st, high) á (2nd, rising) ǎ (3rd, dip) à (4th, falling).

private val hanziNumberList = listOf(
    KanaItem("一", "yī", "One"),
    KanaItem("二", "èr", "Two"),
    KanaItem("三", "sān", "Three"),
    KanaItem("四", "sì", "Four"),
    KanaItem("五", "wǔ", "Five"),
    KanaItem("六", "liù", "Six"),
    KanaItem("七", "qī", "Seven"),
    KanaItem("八", "bā", "Eight"),
    KanaItem("九", "jiǔ", "Nine"),
    KanaItem("十", "shí", "Ten"),
    KanaItem("零", "líng", "Zero"),
    KanaItem("百", "bǎi", "Hundred"),
    KanaItem("千", "qiān", "Thousand"),
    KanaItem("万", "wàn", "Ten thousand")
)

private val hanziCoreList = listOf(
    KanaItem("日", "rì", "Sun / Day"),
    KanaItem("月", "yuè", "Moon / Month"),
    KanaItem("山", "shān", "Mountain"),
    KanaItem("水", "shuǐ", "Water"),
    KanaItem("火", "huǒ", "Fire"),
    KanaItem("木", "mù", "Tree / Wood"),
    KanaItem("人", "rén", "Person"),
    KanaItem("口", "kǒu", "Mouth"),
    KanaItem("大", "dà", "Big"),
    KanaItem("小", "xiǎo", "Small"),
    KanaItem("中", "zhōng", "Middle / China"),
    KanaItem("天", "tiān", "Sky / Day")
)

private val hanziDailyList = listOf(
    KanaItem("我", "wǒ", "I / me"),
    KanaItem("你", "nǐ", "You"),
    KanaItem("他", "tā", "He / him"),
    KanaItem("好", "hǎo", "Good"),
    KanaItem("是", "shì", "To be (am / is / are)"),
    KanaItem("不", "bù", "Not / no"),
    KanaItem("吃", "chī", "To eat"),
    KanaItem("喝", "hē", "To drink"),
    KanaItem("爱", "ài", "To love"),
    KanaItem("学", "xué", "To study"),
    KanaItem("说", "shuō", "To speak"),
    KanaItem("看", "kàn", "To look / watch")
)

fun charactersFor(script: ScriptType): List<KanaItem> = when (script) {
    ScriptType.HIRAGANA -> hiraganaList
    ScriptType.KATAKANA -> katakanaList
    ScriptType.KANJI -> kanjiList
    ScriptType.HANGUL_VOWELS -> hangulVowelList
    ScriptType.HANGUL_CONSONANTS -> hangulConsonantList
    ScriptType.HANGUL_SYLLABLES -> hangulSyllableList
    ScriptType.HANZI_NUMBERS -> hanziNumberList
    ScriptType.HANZI_CORE -> hanziCoreList
    ScriptType.HANZI_DAILY -> hanziDailyList
}

/** Every character for one language, across all its scripts. */
fun charactersFor(language: LearningLanguage): List<KanaItem> =
    language.scripts.flatMap { charactersFor(it) }

/** The script a character belongs to inside one language, or null if it isn't one of its characters. */
fun scriptOf(char: String, language: LearningLanguage): ScriptType? =
    language.scripts.firstOrNull { script -> charactersFor(script).any { it.char == char } }

data class ScriptLessonRow(
    val title: String,
    val shortName: String,
    val items: List<KanaItem>
)

fun lessonRowsFor(script: ScriptType): List<ScriptLessonRow> {
    val all = charactersFor(script)
    return when (script) {
        ScriptType.KANJI -> listOf(
            ScriptLessonRow("Nature & Elements", "Elements", all.slice(0..5)),
            ScriptLessonRow("World & People", "World", all.slice(6..11))
        )

        ScriptType.HIRAGANA, ScriptType.KATAKANA -> listOf(
            ScriptLessonRow("Vowels (A · I · U · E · O)", "Vowels", all.slice(0..4)),
            ScriptLessonRow("K-Row (KA · KI · KU · KE · KO)", "K-Row", all.slice(5..9)),
            ScriptLessonRow("S-Row (SA · SHI · SU · SE · SO)", "S-Row", all.slice(10..14)),
            ScriptLessonRow("T-Row (TA · CHI · TSU · TE · TO)", "T-Row", all.slice(15..19)),
            ScriptLessonRow("N-Row (NA · NI · NU · NE · NO)", "N-Row", all.slice(20..24)),
            ScriptLessonRow("H-Row (HA · HI · FU · HE · HO)", "H-Row", all.slice(25..29)),
            ScriptLessonRow("M-Row (MA · MI · MU · ME · MO)", "M-Row", all.slice(30..34)),
            ScriptLessonRow("Y-Row (YA · YU · YO)", "Y-Row", all.slice(35..37)),
            ScriptLessonRow("R-Row (RA · RI · RU · RE · RO)", "R-Row", all.slice(38..42)),
            ScriptLessonRow("W-Row & N (WA · WO · N)", "W-Row", all.slice(43..45))
        )

        ScriptType.HANGUL_VOWELS -> listOf(
            ScriptLessonRow("Basic Vowels (ㅏ ㅓ ㅗ ㅜ ㅡ ㅣ)", "Basic", all.slice(0..5)),
            ScriptLessonRow("Y-Vowels (ㅑ ㅕ ㅛ ㅠ)", "Y-Vowels", all.slice(6..9)),
            ScriptLessonRow("E-Vowels (ㅐ ㅔ ㅒ ㅖ)", "E-Vowels", all.slice(10..13)),
            ScriptLessonRow("W-Vowels (ㅘ ㅙ ㅚ ㅝ ㅞ ㅟ ㅢ)", "W-Vowels", all.slice(14..20))
        )

        ScriptType.HANGUL_CONSONANTS -> listOf(
            ScriptLessonRow("Basic I (ㄱ ㄴ ㄷ ㄹ ㅁ)", "Basic I", all.slice(0..4)),
            ScriptLessonRow("Basic II (ㅂ ㅅ ㅇ ㅈ ㅎ)", "Basic II", all.slice(5..9)),
            ScriptLessonRow("Aspirated (ㅊ ㅋ ㅌ ㅍ)", "Aspirated", all.slice(10..13)),
            ScriptLessonRow("Tense / Double (ㄲ ㄸ ㅃ ㅆ ㅉ)", "Tense", all.slice(14..18))
        )

        ScriptType.HANGUL_SYLLABLES -> listOf(
            ScriptLessonRow("ㅏ Blocks I (가 나 다 라 마)", "ㅏ Blocks I", all.slice(0..4)),
            ScriptLessonRow("ㅏ Blocks II (바 사 아 자 하)", "ㅏ Blocks II", all.slice(5..9)),
            ScriptLessonRow("ㅗ ㅜ ㅣ Blocks (고 노 두 무 기)", "ㅗㅜㅣ Blocks", all.slice(10..14)),
            ScriptLessonRow("Final Consonants • 받침 (한 국 말 물 밥)", "Batchim", all.slice(15..19))
        )

        ScriptType.HANZI_NUMBERS -> listOf(
            ScriptLessonRow("One to Five (一 二 三 四 五)", "1–5", all.slice(0..4)),
            ScriptLessonRow("Six to Ten (六 七 八 九 十)", "6–10", all.slice(5..9)),
            ScriptLessonRow("Big Numbers (零 百 千 万)", "Big Numbers", all.slice(10..13))
        )

        ScriptType.HANZI_CORE -> listOf(
            ScriptLessonRow("Nature (日 月 山 水 火 木)", "Nature", all.slice(0..5)),
            ScriptLessonRow("People & Size (人 口 大 小 中 天)", "People", all.slice(6..11))
        )

        ScriptType.HANZI_DAILY -> listOf(
            ScriptLessonRow("Pronouns & Basics (我 你 他 好 是 不)", "Basics", all.slice(0..5)),
            ScriptLessonRow("Everyday Verbs (吃 喝 爱 学 说 看)", "Verbs", all.slice(6..11))
        )
    }
}

/**
 * Remembers the last language picked on the start screen, so it can be highlighted next time.
 */
class LanguagePreferenceStore(context: Context) {
    private val prefs = context.getSharedPreferences("myjapanese_language", Context.MODE_PRIVATE)

    fun lastLanguage(): LearningLanguage? = LearningLanguage.fromName(prefs.getString("last_language", null))

    fun save(language: LearningLanguage) {
        prefs.edit().putString("last_language", language.name).apply()
    }
}

/**
 * Each language saves its progress in its own file. Japanese keeps the original file names,
 * so progress saved before Korean and Chinese were added is still there.
 */
private fun prefsNameFor(base: String, language: LearningLanguage): String =
    if (language == LearningLanguage.JAPANESE) base else "${base}_${language.name.lowercase()}"

class QuizRecordStore(context: Context, language: LearningLanguage = LearningLanguage.JAPANESE) {
    private val prefs = context.getSharedPreferences(prefsNameFor("myjapanese_records", language), Context.MODE_PRIVATE)

    fun loadRecords(): MutableList<QuizRecord> {
        val raw = prefs.getString("records_json", null) ?: return mutableListOf()
        return try {
            val arr = JSONArray(raw)
            val result = mutableListOf<QuizRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val label = obj.optString("label", obj.optString("script", "Hiragana"))
                val colorType = obj.optString("colorType", label)
                val accent = when {
                    colorType.contains("Exam", ignoreCase = true) -> AccentMint
                    else -> ScriptType.entries
                        .firstOrNull { colorType.startsWith(it.label, ignoreCase = true) }
                        ?.accent ?: AccentAmber
                }
                result.add(
                    QuizRecord(
                        id = obj.optInt("id", i + 1),
                        label = label,
                        accent = accent,
                        score = obj.optInt("score", 0),
                        total = obj.optInt("total", 10),
                        accuracyPercent = obj.optInt("accuracyPercent", 0)
                    )
                )
            }
            result
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    fun saveRecords(records: List<QuizRecord>) {
        val arr = JSONArray()
        records.forEach { rec ->
            val obj = JSONObject().apply {
                put("id", rec.id)
                put("label", rec.label)
                put("colorType", rec.label)
                put("score", rec.score)
                put("total", rec.total)
                put("accuracyPercent", rec.accuracyPercent)
            }
            arr.put(obj)
        }
        prefs.edit().putString("records_json", arr.toString()).apply()
    }

    fun clearRecords() {
        prefs.edit().remove("records_json").apply()
    }
}

class CharacterMasteryStore(context: Context, language: LearningLanguage = LearningLanguage.JAPANESE) {
    private val prefs = context.getSharedPreferences(prefsNameFor("myjapanese_mastery", language), Context.MODE_PRIVATE)

    fun loadAll(): MutableMap<String, CharacterStats> {
        val raw = prefs.getString("mastery_json", null) ?: return mutableMapOf()
        return try {
            val root = JSONObject(raw)
            val map = mutableMapOf<String, CharacterStats>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val charKey = keys.next()
                val obj = root.getJSONObject(charKey)
                map[charKey] = CharacterStats(
                    char = charKey,
                    attempts = obj.optInt("attempts", 0),
                    correct = obj.optInt("correct", 0),
                    currentStreak = obj.optInt("currentStreak", 0),
                    totalCorrectResponseMs = obj.optLong("totalCorrectResponseMs", 0L),
                    distinctSessionsCorrect = obj.optInt("distinctSessionsCorrect", 0),
                    lastSessionId = obj.optInt("lastSessionId", -1),
                    examAttempts = obj.optInt("examAttempts", 0),
                    examCorrect = obj.optInt("examCorrect", 0),
                    examDistinctSessions = obj.optInt("examDistinctSessions", 0),
                    lastExamSessionId = obj.optInt("lastExamSessionId", -1)
                )
            }
            map
        } catch (_: Exception) {
            mutableMapOf()
        }
    }

    fun saveAll(statsMap: Map<String, CharacterStats>) {
        val root = JSONObject()
        statsMap.forEach { (charKey, stats) ->
            val obj = JSONObject().apply {
                put("attempts", stats.attempts)
                put("correct", stats.correct)
                put("currentStreak", stats.currentStreak)
                put("totalCorrectResponseMs", stats.totalCorrectResponseMs)
                put("distinctSessionsCorrect", stats.distinctSessionsCorrect)
                put("lastSessionId", stats.lastSessionId)
                put("examAttempts", stats.examAttempts)
                put("examCorrect", stats.examCorrect)
                put("examDistinctSessions", stats.examDistinctSessions)
                put("lastExamSessionId", stats.lastExamSessionId)
            }
            root.put(charKey, obj)
        }
        prefs.edit().putString("mastery_json", root.toString()).apply()
    }
}