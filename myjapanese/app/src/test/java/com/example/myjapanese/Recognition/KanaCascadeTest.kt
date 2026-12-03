package com.example.myjapanese.Recognition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KanaCascadeTest {
    private fun r(v: KanaVerdict, top: String, pe: Float, near: Boolean = false, multi: Boolean = false) =
        KanaRecognitionResult(v, "あ", pe, 0.9f, listOf(KanaCandidate(top, 0.9f)), multi, 0, 1, 1, "x", nearMiss = near)

    private val confused = r(KanaVerdict.RETRY, "あ", 0.4f, near = true)

    @Test fun clearAnswersNeverGoToTheVerifier() {
        assertFalse(KanaCascade.needsVerification(r(KanaVerdict.ACCEPT, "あ", .9f)))
        assertFalse(KanaCascade.needsVerification(r(KanaVerdict.WRONG, "お", .1f)))
    }

    @Test fun scribblesAndSeveralCharactersAreNotRescued() {
        assertFalse(KanaCascade.needsVerification(r(KanaVerdict.RETRY, "む", .1f)))
        assertFalse(KanaCascade.needsVerification(r(KanaVerdict.RETRY, "あ", .6f, multi = true)))
    }

    @Test fun confusedGoesToVerifier() = assertTrue(KanaCascade.needsVerification(confused))

    @Test fun verifierConfirmsOrItStaysTryAgain() {
        assertEquals(KanaVerdict.ACCEPT, KanaCascade.verify(confused, r(KanaVerdict.ACCEPT, "あ", .8f), "v3").verdict)
        assertEquals(KanaVerdict.RETRY, KanaCascade.verify(confused, r(KanaVerdict.WRONG, "お", .1f), "v3").verdict)
        assertEquals(KanaVerdict.RETRY, KanaCascade.verify(confused, r(KanaVerdict.RETRY, "あ", .3f), "v3").verdict)
    }
}
