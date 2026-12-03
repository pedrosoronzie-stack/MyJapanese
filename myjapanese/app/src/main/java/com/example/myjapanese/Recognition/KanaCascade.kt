package com.example.myjapanese.Recognition

/**
 * Cascaded recognition: the first model judges the drawing.
 *  - Clearly the right character  -> ACCEPT (the second model never runs).
 *  - Clearly another character    -> WRONG  (never runs).
 *  - Scribble / several characters / unreadable -> RETRY (never runs; a second model must not rescue a scribble).
 *  - Confused (close, but not sure) -> the next model verifies:
 *        verifier ACCEPT  -> ACCEPT
 *        otherwise        -> RETRY (try again; the verifier's own mistakes never turn into a "wrong" answer)
 */
object KanaCascade {
    fun needsVerification(r: KanaRecognitionResult): Boolean =
        r.verdict == KanaVerdict.RETRY && r.nearMiss

    fun verify(primary: KanaRecognitionResult, verifier: KanaRecognitionResult, verifierId: String): KanaRecognitionResult {
        val votes = primary.votes + KanaModelVote(
            verifierId, verifier.verdict, verifier.topChar, verifier.topProbability, verifier.expectedProbability
        )
        val latency = primary.latencyMs + verifier.latencyMs
        return if (verifier.verdict == KanaVerdict.ACCEPT) {
            verifier.copy(
                verdict = KanaVerdict.ACCEPT,
                latencyMs = latency,
                votes = votes,
                nearMiss = false,
                sharpTurns = primary.sharpTurns,
                debugReason = "confused -> $verifierId confirmed (${verifier.debugReason})"
            )
        } else {
            primary.copy(
                latencyMs = latency,
                votes = votes,
                nearMiss = verifier.verdict == KanaVerdict.RETRY && verifier.nearMiss,
                debugReason = "confused -> $verifierId did not confirm (${verifier.debugReason})"
            )
        }
    }
}
