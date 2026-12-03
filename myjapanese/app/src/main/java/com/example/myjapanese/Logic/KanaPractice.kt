package com.example.myjapanese.Logic

import kotlin.random.Random

/**
 * Accepted typed answers for a kana's romaji, e.g. "shi" also accepts "si"; "wo / o" accepts both.
 * Everything is compared in lower case with spaces removed.
 */
fun acceptedRomaji(romaji: String): Set<String> {
    val base = romaji.split("/").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
    val out = linkedSetOf<String>()
    for (b in base) {
        out += b
        when (b) {
            "shi" -> out += "si"
            "chi" -> out += "ti"
            "tsu" -> out += "tu"
            "fu" -> out += "hu"
            "n" -> { out += "nn"; out += "n'" }
            "wo" -> out += "o"
        }
    }
    return out
}

fun normalizeTypedAnswer(s: String): String = s.trim().lowercase().replace(" ", "")

/** What the draw-practice planner remembers about one character. */
data class DrawProgress(val fails: Int = 0, val streak: Int = 0, val seen: Int = 0)

/**
 * Decides which character to ask next in Draw Practice so the learner spends time on what they forget:
 * characters missed 3+ times show up far more often; characters answered correctly in a row fade away
 * (but never disappear completely).
 */
object DrawPracticePlanner {
    const val STRUGGLE_FAILS = 3
    private const val MAX_FAILS = 8

    fun weight(p: DrawProgress): Double = when {
        p.fails >= STRUGGLE_FAILS -> 5.0
        p.fails > 0 -> 1.0 + 0.75 * p.fails
        p.seen == 0 -> 1.2
        p.streak >= 6 -> 0.1
        p.streak >= 3 -> 0.25
        p.streak == 2 -> 0.5
        else -> 0.8
    }

    fun isStruggling(p: DrawProgress): Boolean = p.fails >= STRUGGLE_FAILS

    /**
     * A miss adds to the fail count. A correct answer builds a streak; once two in a row are right, each further
     * correct answer works one earlier miss off, so a struggling character fades gradually, not instantly.
     */
    fun afterAnswer(p: DrawProgress, correct: Boolean): DrawProgress =
        if (correct) {
            val streak = p.streak + 1
            DrawProgress(if (streak >= 2) maxOf(0, p.fails - 1) else p.fails, streak, p.seen + 1)
        } else {
            DrawProgress(minOf(MAX_FAILS, p.fails + 1), 0, p.seen + 1)
        }

    /** Weighted random pick that avoids repeating the last couple of characters. */
    fun pickNext(
        chars: List<String>,
        progress: Map<String, DrawProgress>,
        recent: List<String>,
        rnd: Random = Random.Default
    ): String {
        require(chars.isNotEmpty())
        val avoid = recent.takeLast(minOf(2, chars.size - 1)).toSet()
        val pool = chars.filter { it !in avoid }.ifEmpty { chars }
        val weights = pool.map { weight(progress[it] ?: DrawProgress()) }
        var r = rnd.nextDouble() * weights.sum()
        for (i in pool.indices) {
            r -= weights[i]
            if (r <= 0) return pool[i]
        }
        return pool.last()
    }
}
