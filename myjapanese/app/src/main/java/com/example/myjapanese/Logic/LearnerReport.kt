package com.example.myjapanese.Logic

import com.example.myjapanese.Data.charactersFor
import com.example.myjapanese.Data.conversationUnitsFor
import com.example.myjapanese.Data.lessonRowsFor
import com.example.myjapanese.Model.CharacterStats
import com.example.myjapanese.Model.LearningLanguage
import com.example.myjapanese.Model.MasteryTier
import com.example.myjapanese.Model.QuizRecord
import com.example.myjapanese.Model.ScriptType

/**
 * Turns the learner's saved records into a short summary for the AI tutor.
 * It follows the app's own lesson rows (e.g. Vowels, K-Row, S-Row... for Japanese) and the same unlock rule
 * the app uses (a row is cleared when every character in it is at least Familiar).
 */
object LearnerReport {

    private fun accuracy(stats: CharacterStats?): Int = stats?.accuracyPercent ?: 0

    private fun isRowCleared(items: List<com.example.myjapanese.Model.KanaItem>, masteryMap: Map<String, CharacterStats>): Boolean =
        items.all { item ->
            val tier = masteryMap[item.char]?.tier ?: MasteryTier.UNRANKED
            tier.ordinal >= MasteryTier.FAMILIAR.ordinal
        }

    fun build(
        language: LearningLanguage,
        masteryMap: Map<String, CharacterStats>,
        quizRecords: List<QuizRecord>,
        onlyScript: ScriptType? = null
    ): String = buildString {
        append("The learner is studying ${language.label}. ")
        var recommendedScript: ScriptType? = null
        var practicedAnything = false

        for (script in language.scripts.filter { onlyScript == null || it == onlyScript }) {
            val rows = lessonRowsFor(script)
            val allChars = charactersFor(script)
            if (rows.isEmpty() || allChars.isEmpty()) continue

            val practiced = allChars.count { (masteryMap[it.char]?.attempts ?: 0) > 0 }
            val mastered = allChars.count { masteryMap[it.char]?.tier?.isMasteredOrAbove == true }
            if (practiced > 0) practicedAnything = true

            val activeIdx = currentUnlockedRowIndex(script, masteryMap)
            val scriptCleared = rows.all { isRowCleared(it.items, masteryMap) }

            append("${script.label}: $practiced of ${allChars.size} characters practiced, $mastered mastered. ")

            if (scriptCleared) {
                append("All ${rows.size} lesson rows are cleared (every character is at least Familiar). ")
            } else {
                if (recommendedScript == null) recommendedScript = script
                val row = rows[activeIdx]
                append("Current lesson row: row ${activeIdx + 1} of ${rows.size}, ${row.title}. ")
                append("Its characters: ")
                append(
                    row.items.joinToString(", ") { item ->
                        val st = masteryMap[item.char]
                        val tier = st?.tier?.label ?: MasteryTier.UNRANKED.label
                        if (st == null || st.attempts == 0) {
                            "${item.char} (${item.romaji}) not started"
                        } else {
                            "${item.char} (${item.romaji}) $tier ${st.accuracyPercent}% over ${st.attempts} tries"
                        }
                    }
                )
                append(". ")
                if (activeIdx + 1 < rows.size) {
                    append("Next row after that: ${rows[activeIdx + 1].title}. ")
                }
            }

            // Earlier rows the learner already unlocked but is still shaky on
            val shaky = rows.take(activeIdx)
                .flatMap { it.items }
                .filter { item ->
                    val st = masteryMap[item.char]
                    st != null && st.attempts >= 2 && st.accuracyPercent < 70
                }
                .sortedBy { accuracy(masteryMap[it.char]) }
                .take(5)
            if (shaky.isNotEmpty()) {
                append("Shaky characters from earlier rows to review: ")
                append(
                    shaky.joinToString(", ") {
                        "${it.char} (${it.romaji}) ${accuracy(masteryMap[it.char])}%"
                    }
                )
                append(". ")
            }
        }

        if (!practicedAnything) {
            append("The learner has not practiced anything yet, so start with the first lesson row of ${(onlyScript ?: language.scripts.first()).label}. ")
        } else if (recommendedScript != null) {
            append("Recommended focus right now: ${recommendedScript.label}. ")
        } else {
            append("All scripts are cleared, so focus on review, speed, and the exam. ")
        }

        if (onlyScript == null) {
            val lessons = conversationUnitsFor(language).flatMap { it.lessons }
            if (lessons.isNotEmpty()) {
                append("Conversation course progress: ")
                append(
                    lessons.joinToString("; ") { lesson ->
                        val known = lesson.phrases.count {
                            (masteryMap[it.id]?.tier?.ordinal ?: 0) >= MasteryTier.FAMILIAR.ordinal
                        }
                        "${lesson.title} $known of ${lesson.phrases.size} phrases Familiar or better"
                    }
                )
                append(". ")
            }
        }

        val recent = quizRecords.take(3)
        if (recent.isNotEmpty()) {
            append("Recent quizzes, newest first: ")
            append(recent.joinToString("; ") { "${it.label} ${it.score}/${it.total} (${it.accuracyPercent}%)" })
            append(". ")
        } else {
            append("No quizzes taken yet. ")
        }
    }.trim()
}