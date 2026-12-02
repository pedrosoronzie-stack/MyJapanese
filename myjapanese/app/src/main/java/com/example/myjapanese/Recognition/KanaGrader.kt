package com.example.myjapanese.Recognition

import kotlin.math.acos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Output classes of the model (index -> character) plus lookups. */
class KanaLabelSet(val chars: List<String>) {
    private val index: Map<String, Int> = chars.withIndex().associate { it.value to it.index }
    val kanaIndices: List<Int> = chars.indices.filter { chars[it].isNotEmpty() && chars[it].codePointAt(0) in 0x3040..0x30FF }
    fun indexOf(c: String): Int? = index[c]
}

/**
 * Turns model probabilities + the shape of the ink into ACCEPT / RETRY / WRONG, and into the two scores
 * the screens need. All thresholds were tuned on thousands of simulated handwriting samples (see the report).
 */
/** Per-model decision thresholds. Every model has its own confidence distribution, so each gets its own set. */
data class KanaThresholds(
    val acceptP: Float = 0.50f,
    val multiAcceptP: Float = 0.85f,
    val unreadableP: Float = 0.30f,
    val nearMissP: Float = 0.20f
)

object KanaGrader {
    // Defaults for the bundled model. Minimum probability on the expected character (when it is also the top guess).
    const val ACCEPT_P = 0.50f
    // Stricter when the ink looks like it may be more than one character.
    const val MULTI_ACCEPT_P = 0.85f
    // Below this top probability the model has no idea what was written -> ask again rather than say "wrong".
    const val UNREADABLE_P1 = 0.30f
    // If the expected character still holds this much, "wrong" would be too harsh -> ask again.
    const val NEAR_MISS_P = 0.20f

    /** Pairs that are the same shape on paper (the model can't and shouldn't tell them apart). */
    private val EQUIVALENT = mapOf(
        "へ" to "ヘ", "ヘ" to "へ", "り" to "リ", "リ" to "り",
        "ロ" to "口", "エ" to "工", "ニ" to "二", "カ" to "力",
        "タ" to "夕", "ハ" to "八", "ミ" to "三", "え" to "之", "ト" to "卜"
    )

    fun softmax(logits: FloatArray): FloatArray {
        var m = Float.NEGATIVE_INFINITY
        for (v in logits) if (v > m) m = v
        val e = DoubleArray(logits.size) { exp((logits[it] - m).toDouble()) }
        val s = e.sum()
        return FloatArray(logits.size) { (e[it] / s).toFloat() }
    }

    /** The expected character plus every form that looks the same on paper (built-in pairs + this model's own list). */
    fun acceptableForms(expected: String, extra: Map<String, List<String>> = emptyMap()): Set<String> =
        buildSet {
            add(expected)
            EQUIVALENT[expected]?.let { add(it) }
            extra[expected]?.let { addAll(it) }
        }

    fun expectedProbability(
        p: FloatArray, expected: String, labels: KanaLabelSet,
        extra: Map<String, List<String>> = emptyMap()
    ): Float {
        var s = 0f
        for (form in acceptableForms(expected, extra)) labels.indexOf(form)?.let { s += p[it] }
        return s
    }

    /** True if the ink looks like more than one character (very wide, or two separated clusters). */
    fun looksLikeMultipleCharacters(mask: InkMask): Boolean {
        if (mask.width.toFloat() / mask.height > 2.3f) return true
        val cols = BooleanArray(mask.width) { x -> (0 until mask.height).any { mask.at(x, it) } }
        val rows = BooleanArray(mask.height) { y -> (0 until mask.width).any { mask.at(it, y) } }
        return hasSeparation(cols) || hasSeparation(rows)
    }

    private fun hasSeparation(occ: BooleanArray): Boolean {
        val n = occ.size
        var i = 0
        while (i < n) {
            if (!occ[i]) {
                var j = i
                while (j < n && !occ[j]) j++
                if (i > 0 && j < n) {
                    val gap = (j - i).toFloat() / n
                    val left = i.toFloat() / n
                    val right = (n - j).toFloat() / n
                    if (gap >= 0.08f && min(left, right) >= 0.25f) return true
                }
                i = j
            } else i++
        }
        return false
    }

    fun decide(
        p: FloatArray,
        expected: String,
        labels: KanaLabelSet,
        mask: InkMask,
        strokeCount: Int,
        sharpTurns: Int,
        latencyMs: Long,
        th: KanaThresholds = KanaThresholds(),
        extraEquivalents: Map<String, List<String>> = emptyMap()
    ): KanaRecognitionResult {
        // Rank kana only, so a stray kanji guess never beats a plausible kana.
        val ranked = labels.kanaIndices.sortedByDescending { p[it] }
        val candidates = ranked.take(5).map { KanaCandidate(labels.chars[it], p[it]) }
        val top = candidates.first()
        val forms = acceptableForms(expected, extraEquivalents)
        val pe = expectedProbability(p, expected, labels, extraEquivalents)
        val topOk = top.char in forms
        val multi = looksLikeMultipleCharacters(mask)
        val need = if (multi) th.multiAcceptP else th.acceptP

        val nearMiss = !(topOk && pe >= need) && !multi && (topOk || pe >= th.nearMissP)
        val (verdict, why) = when {
            topOk && pe >= need -> KanaVerdict.ACCEPT to "top=${top.char} pe=${"%.2f".format(pe)} >= $need"
            multi -> KanaVerdict.RETRY to "looks like several characters"
            topOk || pe >= th.nearMissP -> KanaVerdict.RETRY to "close but unsure (pe=${"%.2f".format(pe)})"
            top.probability < th.unreadableP -> KanaVerdict.RETRY to "unreadable (top p=${"%.2f".format(top.probability)})"
            else -> KanaVerdict.WRONG to "reads as ${top.char} (${"%.2f".format(top.probability)})"
        }
        return KanaRecognitionResult(
            verdict, expected, pe, top.probability, candidates, multi, sharpTurns, strokeCount, latencyMs, why,
            nearMiss = nearMiss && verdict == KanaVerdict.RETRY
        )
    }

    /** Counts sharp direction changes along the pen path (jitter / wobble), on a resampled path so touch noise doesn't count. */
    fun countSharpTurns(strokes: List<List<StrokePoint>>): Int {
        val all = strokes.flatten()
        if (all.size < 3) return 0
        val diag = hypot(
            all.maxOf { it.x } - all.minOf { it.x },
            all.maxOf { it.y } - all.minOf { it.y }
        )
        if (diag < 1f) return 0
        val spacing = diag * 0.06f
        var turns = 0
        for (s in strokes) {
            val r = resample(s, spacing)
            for (i in 1 until r.size - 1) {
                val ax = r[i].x - r[i - 1].x; val ay = r[i].y - r[i - 1].y
                val bx = r[i + 1].x - r[i].x; val by = r[i + 1].y - r[i].y
                val la = hypot(ax, ay); val lb = hypot(bx, by)
                if (la < 1e-3f || lb < 1e-3f) continue
                val cos = ((ax * bx + ay * by) / (la * lb)).coerceIn(-1f, 1f)
                if (acos(cos) > Math.toRadians(75.0)) turns++
            }
        }
        return turns
    }

    private fun resample(s: List<StrokePoint>, spacing: Float): List<StrokePoint> {
        if (s.size < 2) return s
        val out = arrayListOf(s[0])
        var last = s[0]
        for (i in 1 until s.size) {
            if (hypot(s[i].x - last.x, s[i].y - last.y) >= spacing) { out.add(s[i]); last = s[i] }
        }
        return out
    }

    /**
     * Practice-mode quality score (0..100). Readable and clean writing lands at 90+; wobbly or unusual
     * writing that is still the right character gets a decent score; unsure / wrong stays low.
     */
    fun practiceScore(r: KanaRecognitionResult): Int = when (r.verdict) {
        KanaVerdict.ACCEPT -> {
            val conf = ((r.expectedProbability - ACCEPT_P) / (0.90f - ACCEPT_P)).coerceIn(0f, 1f)
            val base = 78f + 22f * conf
            val allowed = 2 * r.strokeCount + 1
            val wobble = min(12f, 2.5f * max(0, r.sharpTurns - allowed))
            (base - wobble).roundToInt().coerceIn(60, 100)
        }
        KanaVerdict.RETRY -> (r.expectedProbability * 80f).roundToInt().coerceIn(10, 55)
        KanaVerdict.WRONG -> (r.expectedProbability * 100f).roundToInt().coerceIn(5, 35)
    }
}
