package com.example.myjapanese.Recognition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KanaVotingEngineTest {
    private fun op(id: String, v: KanaVerdict, top: String, pe: Float) = ModelOpinion(
        id,
        KanaRecognitionResult(
            v, "あ", pe, 0.9f, listOf(KanaCandidate(top, 0.9f)),
            false, 0, 1, 1, "x"
        )
    )

    private fun combine(vararg o: ModelOpinion, total: Int = o.size) = KanaVotingEngine.combine(o.toList(), total).verdict

    @Test fun threeOfThreeAccepts() =
        assertEquals(KanaVerdict.ACCEPT, combine(op("a", KanaVerdict.ACCEPT, "あ", .9f), op("b", KanaVerdict.ACCEPT, "あ", .8f), op("c", KanaVerdict.ACCEPT, "あ", .7f)))

    @Test fun twoOfThreeAccepts() =
        assertEquals(KanaVerdict.ACCEPT, combine(op("a", KanaVerdict.ACCEPT, "あ", .9f), op("b", KanaVerdict.ACCEPT, "あ", .8f), op("c", KanaVerdict.WRONG, "お", .1f)))

    @Test fun oneOfThreeIsNotAccepted() =
        assertEquals(KanaVerdict.RETRY, combine(op("a", KanaVerdict.ACCEPT, "あ", .9f), op("b", KanaVerdict.WRONG, "お", .1f), op("c", KanaVerdict.WRONG, "む", .1f)))

    @Test fun twoModelsAgreeingOnAnotherCharacterIsWrong() =
        assertEquals(KanaVerdict.WRONG, combine(op("a", KanaVerdict.WRONG, "お", .1f), op("b", KanaVerdict.WRONG, "お", .1f), op("c", KanaVerdict.ACCEPT, "あ", .6f)))

    @Test fun lowAverageConfidenceBlocksMajority() =
        assertEquals(KanaVerdict.RETRY, combine(op("a", KanaVerdict.ACCEPT, "あ", .55f), op("b", KanaVerdict.ACCEPT, "あ", .5f), op("c", KanaVerdict.WRONG, "お", .0f)))

    @Test fun twoModelsMustBothAccept() {
        assertEquals(KanaVerdict.ACCEPT, combine(op("a", KanaVerdict.ACCEPT, "あ", .9f), op("b", KanaVerdict.ACCEPT, "あ", .9f)))
        assertEquals(KanaVerdict.RETRY, combine(op("a", KanaVerdict.ACCEPT, "あ", .9f), op("b", KanaVerdict.WRONG, "お", .1f)))
    }

    @Test fun skipsThirdModelWhenFirstTwoAgree() {
        val two = listOf(op("a", KanaVerdict.ACCEPT, "あ", .9f), op("b", KanaVerdict.ACCEPT, "あ", .9f))
        assertTrue(KanaVotingEngine.isDecided(two, 3))
        assertEquals(KanaVerdict.ACCEPT, KanaVotingEngine.combine(two, 3).verdict)
    }

    @Test fun runsThirdModelWhenFirstTwoDisagree() {
        val two = listOf(op("a", KanaVerdict.ACCEPT, "あ", .9f), op("b", KanaVerdict.WRONG, "お", .1f))
        assertFalse(KanaVotingEngine.isDecided(two, 3))
    }

    @Test fun singleModelPassesThrough() =
        assertEquals(KanaVerdict.WRONG, combine(op("a", KanaVerdict.WRONG, "お", .1f)))
}
