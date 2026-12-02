package com.example.myjapanese.Logic

import com.example.myjapanese.BuildConfig
import com.example.myjapanese.Model.WritingEvaluation
import com.example.myjapanese.Recognition.KanaGrader
import com.example.myjapanese.Recognition.KanaRecognitionResult
import com.example.myjapanese.Recognition.KanaVerdict
import com.example.myjapanese.Theme.AccentAmber
import com.example.myjapanese.Theme.AccentMint
import com.example.myjapanese.Theme.AccentRose

private fun KanaRecognitionResult.debugText(): String? {
    if (!BuildConfig.DEBUG) return null
    val c = candidates.take(3).joinToString { "${it.char} ${(it.probability * 100).toInt()}%" }
    val v = if (votes.size > 1) " | votes " + votes.joinToString(" ") { "${it.modelId}:${it.topChar}/${it.verdict.name.first()}" } else ""
    return "ML: $debugReason$v | $c | expected=${(expectedProbability * 100).toInt()}% | " +
        "strokes=$strokeCount turns=$sharpTurns multi=$multipleCharacters | ${latencyMs}ms"
}

/** Practice mode: a quality score. Clean readable writing is 90+, wobbly-but-readable is "decent". */
fun KanaRecognitionResult.toPracticeEvaluation(): WritingEvaluation {
    val score = KanaGrader.practiceScore(this)
    return when (verdict) {
        KanaVerdict.ACCEPT -> if (score >= 85) {
            WritingEvaluation("Good", score, "Clear and easy to read. Nice $expected!", AccentMint,
                passed = true, recognized = topChar, debugInfo = debugText())
        } else {
            WritingEvaluation("Decent", score,
                "Readable as $expected. Steadier, smoother lines will raise the score.", AccentAmber,
                passed = true, recognized = topChar, debugInfo = debugText())
        }
        KanaVerdict.RETRY -> WritingEvaluation("Try Again", score,
            if (multipleCharacters) "That looks like more than one character. Write just $expected."
            else "Hard to read this one. Write $expected a little clearer and try again.",
            AccentAmber, needsRetry = true, recognized = topChar, debugInfo = debugText())
        KanaVerdict.WRONG -> WritingEvaluation("Needs Work", score,
            "This reads as $topChar, not $expected. Compare it with the guide and try again.", AccentRose,
            passed = false, recognized = topChar, debugInfo = debugText())
    }
}

/** Quiz mode: pass / fail only. The score is kept at 100/0 and never shown. */
fun KanaRecognitionResult.toQuizEvaluation(): WritingEvaluation = when (verdict) {
    KanaVerdict.ACCEPT -> WritingEvaluation("Correct", 100, "That's clearly $expected.", AccentMint,
        passed = true, recognized = topChar, debugInfo = debugText())
    KanaVerdict.RETRY -> WritingEvaluation("Not clear", 0,
        if (multipleCharacters) "That looks like more than one character. Write just one." else "Hard to read. Try writing it again a bit clearer.",
        AccentAmber, needsRetry = true, recognized = topChar, debugInfo = debugText())
    KanaVerdict.WRONG -> WritingEvaluation("Incorrect", 0, "That reads as $topChar.", AccentRose,
        passed = false, recognized = topChar, debugInfo = debugText())
}
