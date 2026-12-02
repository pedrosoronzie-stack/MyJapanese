package com.example.myjapanese.Recognition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KanaGraderTest {
    private val labels = KanaLabelSet(listOf("あ", "い", "お", "ヘ", "へ", "一"))
    private fun mask(w: Int, h: Int, ink: (Int, Int) -> Boolean) =
        InkMask(w, h, BooleanArray(w * h) { ink(it % w, it / w) })
    private val blob = mask(40, 50) { _, _ -> true }

    private fun decide(p: FloatArray, expected: String, m: InkMask = blob) =
        KanaGrader.decide(p, expected, labels, m, 3, 0, 1).verdict

    @Test fun confidentMatchIsAccepted() =
        assertEquals(KanaVerdict.ACCEPT, decide(floatArrayOf(0.9f, 0.05f, 0.05f, 0f, 0f, 0f), "あ"))

    @Test fun confidentOtherCharacterIsWrong() =
        assertEquals(KanaVerdict.WRONG, decide(floatArrayOf(0.05f, 0.9f, 0.05f, 0f, 0f, 0f), "あ"))

    @Test fun unsureIsRetryNotWrong() =
        assertEquals(KanaVerdict.RETRY, decide(floatArrayOf(0.2f, 0.2f, 0.2f, 0.2f, 0.1f, 0.1f), "あ"))

    @Test fun equivalentFormIsAccepted() =
        assertEquals(KanaVerdict.ACCEPT, decide(floatArrayOf(0f, 0f, 0f, 0.1f, 0.85f, 0.05f), "ヘ"))

    @Test fun twoSeparatedClustersAreNotAcceptedAtNormalConfidence() {
        val two = mask(100, 40) { x, _ -> x < 30 || x > 70 }
        assertTrue(KanaGrader.looksLikeMultipleCharacters(two))
        assertEquals(KanaVerdict.RETRY, decide(floatArrayOf(0.7f, 0.1f, 0.1f, 0f, 0f, 0.1f), "あ", two))
    }

    @Test fun practiceScoreForReadableWritingIsAtLeast90() {
        val r = KanaGrader.decide(floatArrayOf(0.95f, 0.02f, 0.03f, 0f, 0f, 0f), "あ", labels, blob, 3, 3, 1)
        assertTrue(KanaGrader.practiceScore(r) >= 90)
    }
}
