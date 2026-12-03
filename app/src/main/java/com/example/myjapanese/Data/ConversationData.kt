package com.example.myjapanese.Data

import com.example.myjapanese.Model.LearningLanguage

/**
 * One phrase to learn. [id] is also the key used to save mastery progress for it.
 * [text] is the phrase in the language being learned; [romaji] is its romanization (romaji, Korean romanization or pinyin).
 */
data class Phrase(
    val id: String,
    val text: String,
    val romaji: String,
    val english: String,
    val note: String = ""
)

data class ConversationLesson(
    val id: String,
    val title: String,
    /** The scene the AI tutor plays out with the learner in Roleplay. */
    val scenario: String,
    val phrases: List<Phrase>
)

data class ConversationUnit(
    val number: Int,
    val title: String,
    val nativeTitle: String,
    val blurb: String,
    val lessons: List<ConversationLesson>
) {
    /** Units with no lessons yet are shown as "Coming soon". */
    val isAvailable: Boolean get() = lessons.isNotEmpty()
}

private fun phrase(
    key: String,
    text: String,
    romaji: String,
    english: String,
    note: String = ""
) = Phrase(id = "talk:$key", text = text, romaji = romaji, english = english, note = note)

/** Units that are planned but not written yet, with their title in each language. */
private data class PlannedUnit(val number: Int, val title: String, val blurb: String, val ja: String, val ko: String, val zh: String)

private val plannedUnits = listOf(
    PlannedUnit(2, "Introducing yourself", "Name, where you are from, what you do", "じこしょうかい", "자기소개", "自我介绍"),
    PlannedUnit(3, "Numbers & counting", "Numbers, prices and counting things", "かず", "숫자", "数字"),
    PlannedUnit(4, "Time, days & dates", "What time is it, days of the week, dates", "じかん", "시간", "时间"),
    PlannedUnit(5, "Asking & being polite", "Asking for things and being polite", "おねがい", "부탁", "请求"),
    PlannedUnit(6, "Directions", "Where is it, left, right, straight", "みちあんない", "길 찾기", "问路"),
    PlannedUnit(7, "Getting around", "Trains, buses and taxis", "のりもの", "교통", "交通"),
    PlannedUnit(8, "Shopping & money", "How much is it, paying, sizes", "かいもの", "쇼핑", "购物"),
    PlannedUnit(9, "Food & restaurants", "Ordering, allergies, paying the bill", "しょくじ", "식당", "吃饭"),
    PlannedUnit(10, "Hotel, health & emergencies", "Check-in, feeling sick, asking for help", "こまったとき", "도움 요청", "求助"),
    PlannedUnit(11, "Small talk & friends", "Hobbies, weather and making friends", "ともだち", "친구", "朋友")
)

private fun plannedUnitsFor(language: LearningLanguage): List<ConversationUnit> = plannedUnits.map {
    val nativeTitle = when (language) {
        LearningLanguage.JAPANESE -> it.ja
        LearningLanguage.KOREAN -> it.ko
        LearningLanguage.CHINESE -> it.zh
    }
    ConversationUnit(it.number, it.title, nativeTitle, it.blurb, emptyList())
}

// All phrases use polite Japanese (desu/masu style), which is safe with anyone.
// NOTE: please have a Japanese speaker or teacher review the wording before publishing the app.
private val japaneseUnits: List<ConversationUnit> = listOf(
    ConversationUnit(
        number = 1,
        title = "Greetings",
        nativeTitle = "あいさつ",
        blurb = "Say hello, goodbye, thank you and sorry",
        lessons = listOf(
            ConversationLesson(
                id = "greet-1",
                title = "Hello & goodbye",
                scenario = "The learner meets a friendly neighbor outside their apartment in the morning, then again in the afternoon and in the evening, and finally says goodbye for the day.",
                phrases = listOf(
                    phrase("ohayou", "おはようございます", "ohayou gozaimasu", "Good morning",
                        "Used in the morning. With friends you can shorten it to おはよう."),
                    phrase("konnichiwa", "こんにちは", "konnichiwa", "Hello / Good afternoon",
                        "Used from late morning until the evening."),
                    phrase("konbanwa", "こんばんは", "konbanwa", "Good evening"),
                    phrase("oyasumi", "おやすみなさい", "oyasumi nasai", "Good night",
                        "Said when going to bed or when someone else is going to sleep."),
                    phrase("sayounara", "さようなら", "sayounara", "Goodbye",
                        "Sounds fairly final. For people you will see soon, use またあした."),
                    phrase("mataashita", "またあした", "mata ashita", "See you tomorrow")
                )
            ),
            ConversationLesson(
                id = "greet-2",
                title = "Thank you & sorry",
                scenario = "The learner is at a small cafe: they get the waiter's attention, ask for water, say thank you, and apologize after bumping into a chair.",
                phrases = listOf(
                    phrase("arigatou", "ありがとうございます", "arigatou gozaimasu", "Thank you",
                        "The polite form. With close friends you can say ありがとう."),
                    phrase("douitashimashite", "どういたしまして", "dou itashimashite", "You're welcome"),
                    phrase("sumimasen", "すみません", "sumimasen", "Excuse me / I'm sorry",
                        "Also used to call a waiter or get someone's attention."),
                    phrase("gomennasai", "ごめんなさい", "gomennasai", "I'm sorry",
                        "A more personal apology."),
                    phrase("onegaishimasu", "おねがいします", "onegaishimasu", "Please",
                        "Said when asking for something, for example みずをおねがいします (water, please)."),
                    phrase("hai", "はい", "hai", "Yes"),
                    phrase("iie", "いいえ", "iie", "No")
                )
            ),
            ConversationLesson(
                id = "greet-3",
                title = "How are you?",
                scenario = "The learner meets someone for the first time at a friend's party, introduces themselves politely, and then bumps into an old acquaintance they have not seen for a long time.",
                phrases = listOf(
                    phrase("ogenki", "おげんきですか", "ogenki desu ka", "How are you?"),
                    phrase("genki", "はい、げんきです", "hai, genki desu", "Yes, I'm fine"),
                    phrase("maamaa", "まあまあです", "maamaa desu", "I'm so-so"),
                    phrase("hisashiburi", "ひさしぶりですね", "hisashiburi desu ne", "Long time no see"),
                    phrase("hajimemashite", "はじめまして", "hajimemashite", "Nice to meet you",
                        "Said the first time you meet someone."),
                    phrase("yoroshiku", "よろしくおねがいします", "yoroshiku onegaishimasu", "Pleased to meet you",
                        "Said after introducing yourself.")
                )
            )
        )
    )
) + plannedUnitsFor(LearningLanguage.JAPANESE)

// All phrases use polite Korean (-요 or -니다 endings), which is safe with anyone.
// NOTE: please have a Korean speaker or teacher review the wording before publishing the app.
private val koreanUnits: List<ConversationUnit> = listOf(
    ConversationUnit(
        number = 1,
        title = "Greetings",
        nativeTitle = "인사",
        blurb = "Say hello, goodbye, thank you and sorry",
        lessons = listOf(
            ConversationLesson(
                id = "ko-greet-1",
                title = "Hello & goodbye",
                scenario = "The learner meets a friendly neighbor outside their apartment in the morning, chats briefly, and in the evening says goodbye and good night.",
                phrases = listOf(
                    phrase("ko-annyeonghaseyo", "안녕하세요", "annyeonghaseyo", "Hello",
                        "Works any time of day, morning or evening."),
                    phrase("ko-joeunachim", "좋은 아침이에요", "joeun achimieyo", "Good morning",
                        "Friendly, but most Koreans simply say 안녕하세요 in the morning too."),
                    phrase("ko-annyeonghigaseyo", "안녕히 가세요", "annyeonghi gaseyo", "Goodbye (to someone leaving)",
                        "Literally 'go in peace'. Say it when the other person is the one leaving."),
                    phrase("ko-annyeonghigyeseyo", "안녕히 계세요", "annyeonghi gyeseyo", "Goodbye (when you leave)",
                        "Literally 'stay in peace'. Say it when you are leaving and they are staying."),
                    phrase("ko-jumuseyo", "안녕히 주무세요", "annyeonghi jumuseyo", "Good night",
                        "Polite. Said when someone is going to bed."),
                    phrase("ko-naeilbwayo", "내일 봐요", "naeil bwayo", "See you tomorrow")
                )
            ),
            ConversationLesson(
                id = "ko-greet-2",
                title = "Thank you & sorry",
                scenario = "The learner is at a small cafe: they call the staff, ask for water, say thank you, and apologize after bumping into a chair.",
                phrases = listOf(
                    phrase("ko-gamsahamnida", "감사합니다", "gamsahamnida", "Thank you",
                        "The standard polite thank you."),
                    phrase("ko-cheonmaneyo", "천만에요", "cheonmaneyo", "You're welcome"),
                    phrase("ko-jeogiyo", "저기요", "jeogiyo", "Excuse me (to get attention)",
                        "Used to call a waiter or get a stranger's attention."),
                    phrase("ko-joesonghamnida", "죄송합니다", "joesonghamnida", "I'm sorry",
                        "A formal, sincere apology."),
                    phrase("ko-mianhaeyo", "미안해요", "mianhaeyo", "Sorry",
                        "A softer, everyday apology."),
                    phrase("ko-juseyo", "물 주세요", "mul juseyo", "Water, please",
                        "주세요 means 'please give me'. Put any noun in front of it."),
                    phrase("ko-ne", "네", "ne", "Yes"),
                    phrase("ko-aniyo", "아니요", "aniyo", "No")
                )
            ),
            ConversationLesson(
                id = "ko-greet-3",
                title = "How are you?",
                scenario = "The learner meets someone for the first time at a friend's party, introduces themselves politely, and then bumps into an old acquaintance they have not seen for a long time.",
                phrases = listOf(
                    phrase("ko-jaljinaesseoyo", "잘 지냈어요?", "jal jinaesseoyo?", "How have you been?",
                        "Koreans usually ask this instead of 'How are you?'."),
                    phrase("ko-ne-jaljinaesseoyo", "네, 잘 지냈어요", "ne, jal jinaesseoyo", "Yes, I've been well"),
                    phrase("ko-geujeogeuraeyo", "그저 그래요", "geujeo geuraeyo", "So-so"),
                    phrase("ko-oraenmanieyo", "오랜만이에요", "oraenmanieyo", "Long time no see"),
                    phrase("ko-cheoeum", "처음 뵙겠습니다", "cheoeum boepgetseumnida", "Nice to meet you (first time)",
                        "Very polite. Said the first time you meet someone."),
                    phrase("ko-bangapseumnida", "반갑습니다", "bangapseumnida", "Pleased to meet you",
                        "Said after introducing yourself.")
                )
            )
        )
    )
) + plannedUnitsFor(LearningLanguage.KOREAN)

// Mandarin Chinese in simplified characters, with tone-marked pinyin.
// NOTE: please have a Chinese speaker or teacher review the wording before publishing the app.
private val chineseUnits: List<ConversationUnit> = listOf(
    ConversationUnit(
        number = 1,
        title = "Greetings",
        nativeTitle = "问候",
        blurb = "Say hello, goodbye, thank you and sorry",
        lessons = listOf(
            ConversationLesson(
                id = "zh-greet-1",
                title = "Hello & goodbye",
                scenario = "The learner meets a friendly neighbor outside their apartment in the morning, then again in the evening, and finally says goodbye for the day.",
                phrases = listOf(
                    phrase("zh-nihao", "你好", "nǐ hǎo", "Hello",
                        "Works any time of day."),
                    phrase("zh-ninhao", "您好", "nín hǎo", "Hello (polite)",
                        "您 is the respectful 'you', for elders, customers and strangers."),
                    phrase("zh-zaoshanghao", "早上好", "zǎoshang hǎo", "Good morning"),
                    phrase("zh-wanshanghao", "晚上好", "wǎnshang hǎo", "Good evening"),
                    phrase("zh-wanan", "晚安", "wǎn'ān", "Good night",
                        "Said when going to bed."),
                    phrase("zh-zaijian", "再见", "zàijiàn", "Goodbye"),
                    phrase("zh-mingtianjian", "明天见", "míngtiān jiàn", "See you tomorrow")
                )
            ),
            ConversationLesson(
                id = "zh-greet-2",
                title = "Thank you & sorry",
                scenario = "The learner is at a small cafe: they call the waiter, ask for water, say thank you, and apologize after bumping into a chair.",
                phrases = listOf(
                    phrase("zh-xiexie", "谢谢", "xièxie", "Thank you"),
                    phrase("zh-bukeqi", "不客气", "bú kèqi", "You're welcome"),
                    phrase("zh-buhaoyisi", "不好意思", "bù hǎoyìsi", "Excuse me / Sorry",
                        "A light apology, also used to get someone's attention."),
                    phrase("zh-duibuqi", "对不起", "duìbuqǐ", "I'm sorry",
                        "A more serious apology."),
                    phrase("zh-fuwuyuan", "服务员", "fúwùyuán", "Waiter! (to call staff)"),
                    phrase("zh-qinggeiwoshui", "请给我水", "qǐng gěi wǒ shuǐ", "Water, please",
                        "请 means 'please'. 给我 means 'give me'."),
                    phrase("zh-dui", "对", "duì", "Yes / That's right"),
                    phrase("zh-bushi", "不是", "bú shì", "No / It isn't")
                )
            ),
            ConversationLesson(
                id = "zh-greet-3",
                title = "How are you?",
                scenario = "The learner meets someone for the first time at a friend's party, introduces themselves politely, and then bumps into an old acquaintance they have not seen for a long time.",
                phrases = listOf(
                    phrase("zh-nihaoma", "你好吗？", "nǐ hǎo ma?", "How are you?"),
                    phrase("zh-wohenhao", "我很好", "wǒ hěn hǎo", "I'm fine"),
                    phrase("zh-haikeyi", "还可以", "hái kěyǐ", "Not bad / So-so"),
                    phrase("zh-haojiubujian", "好久不见", "hǎojiǔ bú jiàn", "Long time no see"),
                    phrase("zh-nijiaoshenme", "你叫什么名字？", "nǐ jiào shénme míngzi?", "What's your name?"),
                    phrase("zh-renshini", "很高兴认识你", "hěn gāoxìng rènshi nǐ", "Nice to meet you",
                        "Said after you have been introduced.")
                )
            )
        )
    )
) + plannedUnitsFor(LearningLanguage.CHINESE)

/** The conversation course for one language. */
fun conversationUnitsFor(language: LearningLanguage): List<ConversationUnit> = when (language) {
    LearningLanguage.JAPANESE -> japaneseUnits
    LearningLanguage.KOREAN -> koreanUnits
    LearningLanguage.CHINESE -> chineseUnits
}

fun allConversationPhrases(language: LearningLanguage): List<Phrase> =
    conversationUnitsFor(language).flatMap { unit -> unit.lessons.flatMap { it.phrases } }

fun findConversationLesson(id: String, language: LearningLanguage): ConversationLesson? =
    conversationUnitsFor(language).flatMap { it.lessons }.firstOrNull { it.id == id }

/** Extra instructions that turn the AI tutor into a roleplay partner for one lesson. */
fun roleplayNote(lesson: ConversationLesson, language: LearningLanguage): String = buildString {
    val lang = language.label
    append("ROLEPLAY MODE for the lesson '${lesson.title}'. ")
    append("Scene: ${lesson.scenario} ")
    append("You play the friendly $lang-speaking person in the scene and the learner plays themselves. ")
    append("Use polite $lang, mostly from this phrase list: ")
    append(lesson.phrases.joinToString("; ") { "${it.text} (${it.romaji}) = ${it.english}" })
    append(". Say each $lang line first, then its ${language.romanizationName} in parentheses, then a short English hint. ")
    append("Then wait for the learner to answer. If they use a phrase correctly, react warmly and move the scene forward. ")
    append("If it is wrong or unnatural, gently give the correct phrase and ask them to try again. ")
    append("Keep the learner inside this scene. If they change the subject, answer in one short sentence and bring them back to the scene. ")
}