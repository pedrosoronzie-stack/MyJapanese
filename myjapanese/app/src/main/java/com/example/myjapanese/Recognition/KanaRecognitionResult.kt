package com.example.myjapanese.Recognition

/** What the recognizer concluded about a handwritten kana, relative to the character that was asked for. */
enum class KanaVerdict {
    /** Clearly the expected character (or an accepted look-alike form of it). */
    ACCEPT,

    /** Too uncertain to judge (messy, scribbled, several characters, too small). Ask the learner to try again. */
    RETRY,

    /** Clearly readable as some other character. */
    WRONG
}

/** What one model concluded when several models vote. */
data class KanaModelVote(
    val modelId: String,
    val verdict: KanaVerdict,
    val topChar: String,
    val topProbability: Float,
    val expectedProbability: Float
)

data class KanaCandidate(val char: String, val probability: Float)

data class KanaRecognitionResult(
    val verdict: KanaVerdict,
    val expected: String,
    /** Probability mass on the expected character plus its accepted equivalents (e.g. へ/ヘ). */
    val expectedProbability: Float,
    val topProbability: Float,
    /** Best guesses, most likely first (kana only). */
    val candidates: List<KanaCandidate>,
    val multipleCharacters: Boolean,
    /** Number of sharp direction changes, a rough "wiggliness" signal used only for the practice score. */
    val sharpTurns: Int,
    val strokeCount: Int,
    val latencyMs: Long,
    val debugReason: String,
    /** One entry per model that ran (a single entry when only one model is installed). */
    val votes: List<KanaModelVote> = emptyList(),
    /** RETRY because the model was close but unsure (not a scribble / several characters). Worth a second opinion. */
    val nearMiss: Boolean = false
) {
    val topChar: String get() = candidates.firstOrNull()?.char ?: ""
}
