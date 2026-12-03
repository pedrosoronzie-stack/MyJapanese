package com.example.myjapanese.Logic

import androidx.compose.ui.graphics.Color
import com.example.myjapanese.Data.allConversationPhrases
import com.example.myjapanese.Data.charactersFor
import com.example.myjapanese.Model.CharacterStats
import com.example.myjapanese.Model.MasteryTier
import com.example.myjapanese.Model.LearningLanguage
import com.example.myjapanese.Theme.AccentMint

/**
 * Overall proficiency = the average mastery tier across EVERY item for the chosen language:
 * all its characters (e.g. Hiragana, Katakana, Kanji) and all its Conversation course phrases.
 * Each item's tier already comes from your quizzes (Familiar, Proficient, Mastered I)
 * and, for characters, your exams (Mastered II to V).
 *
 * Level scale: New = 0, Familiar = 1, Proficient = 2, Mastered I ... Mastered V = 7.
 */
val MAX_PROFICIENCY_LEVEL: Float = MasteryTier.MASTERED_5.ordinal.toFloat()

fun tierForLevel(level: Float): MasteryTier =
    MasteryTier.entries[level.toInt().coerceIn(0, MasteryTier.MASTERED_5.ordinal)]

/** One area of study: a script (Hiragana...) or the Conversation course. */
data class GroupProficiency(
    val label: String,
    val nativeLabel: String,
    val accent: Color,
    val averageLevel: Float,
    val totalChars: Int,
    val masteredChars: Int
) {
    val fraction: Float get() = (averageLevel / MAX_PROFICIENCY_LEVEL).coerceIn(0f, 1f)
    val tier: MasteryTier get() = tierForLevel(averageLevel)
}

data class OverallProficiency(
    val averageLevel: Float,
    val totalChars: Int,
    val masteredChars: Int,
    val tierCounts: Map<MasteryTier, Int>,
    val scripts: List<GroupProficiency>,
    val examAttempts: Int,
    val examCorrect: Int
) {
    val fraction: Float get() = (averageLevel / MAX_PROFICIENCY_LEVEL).coerceIn(0f, 1f)
    val percent: Int get() = (fraction * 100f).toInt()
    val tier: MasteryTier get() = tierForLevel(averageLevel)
    val isPeak: Boolean get() = tier == MasteryTier.MASTERED_5

    val nextTier: MasteryTier?
        get() = if (isPeak) null else MasteryTier.entries[tier.ordinal + 1]

    /** 0..1 progress from the current tier toward the next one. */
    val progressToNextTier: Float
        get() = if (isPeak) 1f else (averageLevel - tier.ordinal).coerceIn(0f, 1f)

    /** Exam accuracy over every exam question answered, or null if no exam yet. */
    val examAccuracyPercent: Int?
        get() = if (examAttempts == 0) null else ((examCorrect.toFloat() / examAttempts) * 100f).toInt()
}

fun calculateProficiency(
    masteryMap: Map<String, CharacterStats>,
    language: LearningLanguage
): OverallProficiency {
    val tierCounts = MasteryTier.entries.associateWith { 0 }.toMutableMap()
    var levelSum = 0
    var total = 0
    var mastered = 0
    var examAttempts = 0
    var examCorrect = 0

    fun group(label: String, nativeLabel: String, accent: Color, ids: List<String>): GroupProficiency {
        var groupSum = 0
        var groupMastered = 0
        ids.forEach { id ->
            val stats = masteryMap[id]
            val tier = stats?.tier ?: MasteryTier.UNRANKED
            groupSum += tier.ordinal
            if (tier.isMasteredOrAbove) groupMastered++
            tierCounts[tier] = (tierCounts[tier] ?: 0) + 1
            examAttempts += stats?.examAttempts ?: 0
            examCorrect += stats?.examCorrect ?: 0
        }
        levelSum += groupSum
        total += ids.size
        mastered += groupMastered
        return GroupProficiency(
            label = label,
            nativeLabel = nativeLabel,
            accent = accent,
            averageLevel = if (ids.isEmpty()) 0f else groupSum.toFloat() / ids.size,
            totalChars = ids.size,
            masteredChars = groupMastered
        )
    }

    val groups = mutableListOf<GroupProficiency>()
    language.scripts.forEach { script ->
        groups.add(group(script.label, script.nativeLabel, script.accent, charactersFor(script).map { it.char }))
    }
    val phraseIds = allConversationPhrases(language).map { it.id }
    if (phraseIds.isNotEmpty()) {
        groups.add(group("Conversation", language.conversationNativeLabel, AccentMint, phraseIds))
    }

    return OverallProficiency(
        averageLevel = if (total == 0) 0f else levelSum.toFloat() / total,
        totalChars = total,
        masteredChars = mastered,
        tierCounts = tierCounts,
        scripts = groups,
        examAttempts = examAttempts,
        examCorrect = examCorrect
    )
}