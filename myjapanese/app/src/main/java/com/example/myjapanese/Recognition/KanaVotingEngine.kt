package com.example.myjapanese.Recognition

/** One model's verdict plus the result it came from. */
data class ModelOpinion(val modelId: String, val result: KanaRecognitionResult)

/**
 * Combines the models' independent verdicts.
 *
 *  - 1 model: its verdict is used as is.
 *  - 2 models: both must accept.
 *  - 3+ models: a strict majority must accept (2 of 3 passes, 1 of 3 does not); the models' average probability
 *    on the expected character must also be at least [MIN_AVG_EXPECTED_P], because each model already
 *    cleared its own confidence threshold.
 *  - "Wrong" needs a majority of models that agree on the SAME other character; any other split is RETRY
 *    ("not sure"), never a confident rejection.
 */
object KanaVotingEngine {
    const val MIN_AVG_EXPECTED_P = 0.50f

    fun needed(n: Int): Int = if (n <= 2) n else n / 2 + 1

    /**
     * True when the models still to run can no longer change the outcome, so they can be skipped
     * (saves CPU and battery: e.g. the first two models agree on a 3-model setup).
     */
    fun isDecided(opinions: List<ModelOpinion>, totalModels: Int): Boolean {
        val need = needed(totalModels)
        val remaining = totalModels - opinions.size
        if (remaining <= 0) return true
        val accepts = opinions.count { it.result.verdict == KanaVerdict.ACCEPT }
        val wrongSame = opinions.filter { it.result.verdict == KanaVerdict.WRONG }
            .groupBy { it.result.topChar }.values.maxOfOrNull { it.size } ?: 0
        if (accepts >= need || wrongSame >= need) return true
        return accepts + remaining < need && wrongSame + remaining < need
    }

    fun combine(opinions: List<ModelOpinion>, totalModels: Int = opinions.size): KanaRecognitionResult {
        require(opinions.isNotEmpty()) { "no model opinions" }
        val base = opinions.first().result
        val votes = opinions.map {
            KanaModelVote(it.modelId, it.result.verdict, it.result.topChar, it.result.topProbability, it.result.expectedProbability)
        }
        if (opinions.size == 1) return base.copy(votes = votes)

        val n = totalModels
        val need = needed(n)
        val accepts = opinions.filter { it.result.verdict == KanaVerdict.ACCEPT }
        val wrongs = opinions.filter { it.result.verdict == KanaVerdict.WRONG }
        val avgPe = opinions.map { it.result.expectedProbability }.average().toFloat()

        val wrongSameChar = wrongs.groupBy { it.result.topChar }.values.maxByOrNull { it.size }
        val (verdict, lead, why) = when {
            accepts.size >= need && avgPe >= MIN_AVG_EXPECTED_P ->
                Triple(KanaVerdict.ACCEPT, accepts.first(), "${accepts.size}/$n models agree")
            (wrongSameChar?.size ?: 0) >= need ->
                Triple(KanaVerdict.WRONG, wrongSameChar!!.first(), "${wrongSameChar.size}/$n models read ${wrongSameChar.first().result.topChar}")
            else ->
                Triple(KanaVerdict.RETRY, opinions.first(), "models disagree (${accepts.size} accept, ${wrongs.size} reject of $n)")
        }
        val r = lead.result
        return r.copy(
            verdict = verdict,
            expectedProbability = avgPe,
            multipleCharacters = opinions.any { it.result.multipleCharacters },
            latencyMs = opinions.sumOf { it.result.latencyMs },
            debugReason = why,
            votes = votes
        )
    }
}
