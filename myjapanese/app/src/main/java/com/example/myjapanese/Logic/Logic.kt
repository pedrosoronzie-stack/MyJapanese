package com.example.myjapanese.Logic

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.text.TextPaint
import androidx.compose.ui.geometry.Offset
import com.example.myjapanese.Data.ScriptLessonRow
import com.example.myjapanese.Data.charactersFor
import com.example.myjapanese.Data.lessonRowsFor
import com.example.myjapanese.Model.CharacterStats
import com.example.myjapanese.Model.KanaItem
import com.example.myjapanese.Model.LearningLanguage
import com.example.myjapanese.Model.MasteryTier
import com.example.myjapanese.Model.ScriptType
import com.example.myjapanese.Model.WritingEvaluation
import com.example.myjapanese.Theme.AccentAmber
import com.example.myjapanese.Theme.AccentMint
import com.example.myjapanese.Theme.AccentRose
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

enum class QuestionDirection {
    ROMANJI_TO_KANA,
    KANA_TO_ROMANJI
}

data class QuizQuestionItem(
    val kana: KanaItem,
    val direction: QuestionDirection
)

data class ProgressiveQuizPlan(
    val activeRowIndex: Int,
    val activeRow: ScriptLessonRow,
    val totalRows: Int,
    val questions: List<QuizQuestionItem>,
    val optionPool: List<KanaItem>,
    val reviewCountIncluded: Int
)

private const val WRITING_GRID_SIZE = 24
private val targetGridCache = HashMap<String, BooleanArray>(64)

fun currentUnlockedRowIndex(
    script: ScriptType,
    masteryMap: Map<String, CharacterStats>
): Int {
    val rows = lessonRowsFor(script)
    for (i in rows.indices) {
        val rowCleared = rows[i].items.all { item ->
            val tier = masteryMap[item.char]?.tier ?: MasteryTier.UNRANKED
            tier.ordinal >= MasteryTier.FAMILIAR.ordinal
        }
        if (!rowCleared) return i
    }
    return rows.lastIndex
}

private fun weightForTier(tier: MasteryTier): Int = when (tier) {
    MasteryTier.UNRANKED -> 10
    MasteryTier.FAMILIAR -> 7
    MasteryTier.PROFICIENT -> 2
    else -> 1
}

private fun pickWeightedPool(
    candidates: List<KanaItem>,
    desiredCount: Int,
    masteryMap: Map<String, CharacterStats>,
    allowDuplicatesIfNeeded: Boolean
): List<KanaItem> {
    if (candidates.isEmpty() || desiredCount <= 0) return emptyList()

    val available = candidates.filter { item ->
        val tier = masteryMap[item.char]?.tier ?: MasteryTier.UNRANKED
        if (tier.isMasteredOrAbove) Random.nextFloat() < 0.35f else true
    }.ifEmpty { candidates }.toMutableList()

    val chosen = ArrayList<KanaItem>(desiredCount)
    val weights = IntArray(available.size)

    while (chosen.size < desiredCount && available.isNotEmpty()) {
        var totalWeight = 0
        for (i in available.indices) {
            val tier = masteryMap[available[i].char]?.tier ?: MasteryTier.UNRANKED
            val w = weightForTier(tier)
            weights[i] = w
            totalWeight += w
        }
        if (totalWeight <= 0) break

        var roll = Random.nextInt(totalWeight)
        var pickedIdx = 0
        for (i in 0 until available.size) {
            roll -= weights[i]
            if (roll < 0) {
                pickedIdx = i
                break
            }
        }
        val picked = available[pickedIdx]
        chosen.add(picked)

        val pickedTier = masteryMap[picked.char]?.tier ?: MasteryTier.UNRANKED
        if (!allowDuplicatesIfNeeded || pickedTier.isMasteredOrAbove) {
            available.removeAt(pickedIdx)
        }
    }
    return chosen
}

private fun sequenceWithoutAdjacentRepeats(items: List<KanaItem>): List<QuizQuestionItem> {
    if (items.isEmpty()) return emptyList()

    val remaining = items.shuffled().toMutableList()
    val orderedKana = ArrayList<KanaItem>(items.size)

    while (remaining.isNotEmpty()) {
        val lastChar = orderedKana.lastOrNull()?.char
        val candidateIndex = remaining.indexOfFirst { it.char != lastChar }
        val nextItem = if (candidateIndex >= 0) {
            remaining.removeAt(candidateIndex)
        } else {
            remaining.removeAt(0)
        }
        orderedKana.add(nextItem)
    }

    val seenCount = HashMap<String, Int>(orderedKana.size)
    return orderedKana.mapIndexed { idx, kana ->
        val count = seenCount[kana.char] ?: 0
        seenCount[kana.char] = count + 1

        val dir = when {
            count > 0 -> {
                if (idx % 2 == 0) QuestionDirection.KANA_TO_ROMANJI else QuestionDirection.ROMANJI_TO_KANA
            }
            idx % 3 == 1 -> QuestionDirection.KANA_TO_ROMANJI
            else -> QuestionDirection.ROMANJI_TO_KANA
        }
        QuizQuestionItem(kana = kana, direction = dir)
    }
}

fun buildProgressiveQuizPlan(
    script: ScriptType,
    masteryMap: Map<String, CharacterStats>
): ProgressiveQuizPlan {
    val rows = lessonRowsFor(script)
    val activeIdx = currentUnlockedRowIndex(script, masteryMap)
    val activeRow = rows[activeIdx]
    val previousItems = rows.take(activeIdx).flatMap { it.items }

    val unlockedPool = (previousItems + activeRow.items).distinctBy { it.char }

    if (previousItems.isEmpty()) {
        val focusPool = pickWeightedPool(
            candidates = activeRow.items,
            desiredCount = 8,
            masteryMap = masteryMap,
            allowDuplicatesIfNeeded = true
        )

        return ProgressiveQuizPlan(
            activeRowIndex = activeIdx,
            activeRow = activeRow,
            totalRows = rows.size,
            questions = sequenceWithoutAdjacentRepeats(focusPool),
            optionPool = unlockedPool,
            reviewCountIncluded = 0
        )
    }

    val desiredReview = minOf(previousItems.size, Random.nextInt(5, 11))
    val reviewPicks = pickWeightedPool(
        candidates = previousItems,
        desiredCount = desiredReview,
        masteryMap = masteryMap,
        allowDuplicatesIfNeeded = false
    )

    val focusPicks = pickWeightedPool(
        candidates = activeRow.items,
        desiredCount = 5,
        masteryMap = masteryMap,
        allowDuplicatesIfNeeded = true
    )

    val combined = sequenceWithoutAdjacentRepeats(focusPicks + reviewPicks)
    return ProgressiveQuizPlan(
        activeRowIndex = activeIdx,
        activeRow = activeRow,
        totalRows = rows.size,
        questions = combined,
        optionPool = unlockedPool,
        reviewCountIncluded = reviewPicks.size
    )
}

/** Every character mixed into one language's mastery exam (Hiragana + Katakana for Japanese, and so on). */
fun examCharactersFor(language: LearningLanguage): List<KanaItem> =
    language.examScripts.flatMap { charactersFor(it) }

fun buildComprehensiveExamQuestions(
    language: LearningLanguage,
    masteryMap: Map<String, CharacterStats>,
    questionCount: Int = 25
): List<QuizQuestionItem> {
    val allChars = examCharactersFor(language)
    val climbing = allChars.filter { (masteryMap[it.char]?.tier ?: MasteryTier.UNRANKED) != MasteryTier.MASTERED_5 }.shuffled()
    val peak = allChars.filter { (masteryMap[it.char]?.tier ?: MasteryTier.UNRANKED) == MasteryTier.MASTERED_5 }.shuffled()
    val picked = (climbing + peak).take(minOf(questionCount, allChars.size))
    return sequenceWithoutAdjacentRepeats(picked)
}

data class ScriptMasteryCount(
    val script: ScriptType,
    val mastered: Int,
    val total: Int
)

data class ExamAnalysisReport(
    val overallMastered: Int,
    val peakMasteredFive: Int,
    val totalCharacters: Int,
    /** Mastered count for each script in the exam (e.g. Hiragana 12/46, Katakana 3/46). */
    val perScript: List<ScriptMasteryCount>,
    val readinessLabel: String,
    val weakestRowLabel: String,
    val strongestRowLabel: String
)

fun analyzeExamReadiness(
    language: LearningLanguage,
    masteryMap: Map<String, CharacterStats>,
    sessionAnswers: Map<String, Boolean>
): ExamAnalysisReport {
    val scripts = language.examScripts
    var totalChars = 0
    var totalMastered = 0
    var peakFive = 0

    val perScript = scripts.map { script ->
        val chars = charactersFor(script)
        val mastered = chars.count { masteryMap[it.char]?.tier?.isMasteredOrAbove == true }
        peakFive += chars.count { masteryMap[it.char]?.tier == MasteryTier.MASTERED_5 }
        totalChars += chars.size
        totalMastered += mastered
        ScriptMasteryCount(script, mastered, chars.size)
    }

    val allRows = scripts.flatMap { script ->
        lessonRowsFor(script).map { "${script.label} ${it.shortName}" to it.items }
    }

    var weakestLabel = allRows.firstOrNull()?.first ?: "None yet"
    var weakestScore = Double.POSITIVE_INFINITY
    var strongestLabel = "None yet"
    var strongestScore = Double.NEGATIVE_INFINITY

    for ((label, items) in allRows) {
        if (items.isEmpty()) continue
        var sum = 0.0
        for (item in items) {
            val stats = masteryMap[item.char]
            val sessionBonus = when (sessionAnswers[item.char]) {
                true -> 25
                false -> -30
                null -> 0
            }
            val baseAcc = stats?.examAccuracyPercent ?: stats?.accuracyPercent ?: 0
            val tierBonus = (stats?.tier?.ordinal ?: 0) * 12
            sum += baseAcc + tierBonus + sessionBonus
        }
        val avgScore = sum / items.size
        if (avgScore < weakestScore) {
            weakestScore = avgScore
            weakestLabel = label
        }
        if (avgScore > strongestScore) {
            strongestScore = avgScore
            strongestLabel = label
        }
    }

    val pctPeak = (peakFive.toFloat() / totalChars.coerceAtLeast(1)) * 100f
    val pctMastered = (totalMastered.toFloat() / totalChars.coerceAtLeast(1)) * 100f
    val readiness = when {
        pctPeak >= 85f -> "SSS · Grandmaster V"
        pctMastered >= 85f -> "S-Rank · Mastered Prestige"
        pctMastered >= 60f -> "A-Rank · Fluent Reader"
        pctMastered >= 30f -> "B-Rank · Rising Learner"
        pctMastered >= 10f -> "C-Rank · Apprentice"
        else -> "Novice Explorer"
    }

    return ExamAnalysisReport(
        overallMastered = totalMastered,
        peakMasteredFive = peakFive,
        totalCharacters = totalChars,
        perScript = perScript,
        readinessLabel = readiness,
        weakestRowLabel = weakestLabel,
        strongestRowLabel = strongestLabel
    )
}

private fun getOrBuildTargetGrid(targetChar: String): BooleanArray {
    targetGridCache[targetChar]?.let { return it }

    val gridSize = WRITING_GRID_SIZE
    val targetGrid = BooleanArray(gridSize * gridSize)

    val bmpSize = 192
    val bmp = Bitmap.createBitmap(bmpSize, bmpSize, Bitmap.Config.ARGB_8888)
    val androidCanvas = AndroidCanvas(bmp)
    androidCanvas.drawColor(android.graphics.Color.BLACK)

    val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        textSize = bmpSize * 0.68f
    }
    val bounds = Rect()
    textPaint.getTextBounds(targetChar, 0, targetChar.length, bounds)
    val textY = (bmpSize / 2f) - bounds.exactCenterY()
    androidCanvas.drawText(targetChar, bmpSize / 2f, textY, textPaint)

    val cellW = bmpSize.toFloat() / gridSize
    val cellH = bmpSize.toFloat() / gridSize
    for (gy in 0 until gridSize) {
        val cy = ((gy + 0.5f) * cellH).toInt().coerceIn(0, bmpSize - 1)
        for (gx in 0 until gridSize) {
            val cx = ((gx + 0.5f) * cellW).toInt().coerceIn(0, bmpSize - 1)
            val pixel = bmp.getPixel(cx, cy)
            val brightness = (android.graphics.Color.red(pixel) +
                    android.graphics.Color.green(pixel) +
                    android.graphics.Color.blue(pixel)) / 3
            if (brightness > 65) {
                targetGrid[gy * gridSize + gx] = true
            }
        }
    }
    bmp.recycle()

    targetGridCache[targetChar] = targetGrid
    return targetGrid
}

private fun expectedStrokeCount(targetChar: String): Int? = when (targetChar) {
    // Japanese kana & kanji (kanji shared with Chinese are listed once, below)
    "ん" -> 1
    "い", "う", "く", "し", "ち", "つ", "て", "と", "な", "に", "の", "ひ", "へ", "ほ",
    "ま", "み", "む", "め", "も", "や", "よ", "ら", "り", "れ", "ろ", "わ", "を",
    "イ", "ウ", "ク", "コ", "チ", "テ", "ト", "ナ", "ニ", "ヌ", "ネ", "ノ", "ヒ", "フ",
    "ヘ", "ホ", "ミ", "ム", "メ", "ヤ", "ユ", "ラ", "リ", "ル", "レ", "ロ", "ワ", "ン" -> 2
    "あ", "か", "さ", "た", "ぬ", "ね", "は", "ゆ",
    "ア", "エ", "カ", "キ", "サ", "シ", "ス", "セ", "ソ", "タ", "ツ", "マ", "ヨ", "ヲ",
    "川" -> 3
    "え", "お", "け", "こ", "す", "そ",
    "オ", "モ" -> 4
    "本" -> 5
    "金" -> 8
    "語" -> 14

    // Hanzi / kanji (Chinese, and the kanji Japanese shares with it)
    "一" -> 1
    "二", "七", "八", "九", "十", "人" -> 2
    "三", "千", "万", "山", "口", "大", "小", "土" -> 3
    "五", "六", "日", "月", "水", "火", "木", "中", "天", "不" -> 4
    "四", "他" -> 5
    "百", "好", "吃" -> 6
    "我", "你" -> 7
    "学" -> 8
    "是", "说", "看" -> 9
    "爱" -> 10
    "喝" -> 12
    "零" -> 13

    // Hangul letters & blocks (a block's strokes are the sum of its letters)
    "ㄱ", "ㄴ", "ㅇ", "ㅡ", "ㅣ" -> 1
    "ㄷ", "ㅅ", "ㅋ", "ㅏ", "ㅓ", "ㅗ", "ㅜ", "ㄲ", "ㅢ", "기" -> 2
    "ㄹ", "ㅁ", "ㅌ", "ㅎ", "ㅑ", "ㅕ", "ㅛ", "ㅠ", "ㅐ", "ㅔ", "ㅚ", "ㅟ", "가", "나", "아", "고", "노" -> 3
    "ㅂ", "ㅍ", "ㄸ", "ㅆ", "ㅒ", "ㅖ", "ㅘ", "ㅝ", "다", "사", "두", "국" -> 4
    "라", "마", "하", "무" -> 5
    "바", "한" -> 6
    "말", "물" -> 8
    "밥" -> 10
    else -> null
}

fun evaluateWriting(
    targetChar: String,
    strokes: List<List<Offset>>,
    canvasWidth: Float,
    canvasHeight: Float
): WritingEvaluation {
    val nonEmptyStrokes = strokes.filter { it.size >= 2 }
    val totalPoints = nonEmptyStrokes.sumOf { it.size }
    if (nonEmptyStrokes.isEmpty() || totalPoints < 5 || canvasWidth <= 10f || canvasHeight <= 10f) {
        return WritingEvaluation(
            rating = "Needs Work",
            scorePercent = 10,
            feedback = "Draw the full character on the canvas first.",
            color = AccentRose
        )
    }

    val gridSize = WRITING_GRID_SIZE
    val targetGrid = getOrBuildTargetGrid(targetChar)
    val userGrid = BooleanArray(gridSize * gridSize)

    var minX = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY

    fun markCell(gx: Int, gy: Int) {
        if (gx in 0 until gridSize && gy in 0 until gridSize) {
            userGrid[gy * gridSize + gx] = true
        }
    }

    for (pts in nonEmptyStrokes) {
        for (i in pts.indices) {
            val p = pts[i]
            minX = min(minX, p.x)
            maxX = max(maxX, p.x)
            minY = min(minY, p.y)
            maxY = max(maxY, p.y)

            val gx = ((p.x / canvasWidth) * gridSize).toInt().coerceIn(0, gridSize - 1)
            val gy = ((p.y / canvasHeight) * gridSize).toInt().coerceIn(0, gridSize - 1)
            markCell(gx, gy)

            if (i > 0) {
                val prev = pts[i - 1]
                val steps = max(1, (hypotDist(prev, p) / 10f).toInt())
                for (s in 1 until steps) {
                    val t = s.toFloat() / steps
                    val ix = prev.x + (p.x - prev.x) * t
                    val iy = prev.y + (p.y - prev.y) * t
                    val igx = ((ix / canvasWidth) * gridSize).toInt().coerceIn(0, gridSize - 1)
                    val igy = ((iy / canvasHeight) * gridSize).toInt().coerceIn(0, gridSize - 1)
                    markCell(igx, igy)
                }
            }
        }
    }

    var targetCount = 0
    var hitTargetCount = 0
    var userCount = 0
    var unionCount = 0

    for (i in 0 until gridSize * gridSize) {
        val t = targetGrid[i]
        val u = userGrid[i]
        if (t) targetCount++
        if (u) userCount++
        if (t && u) hitTargetCount++
        if (t || u) unionCount++
    }

    if (targetCount == 0 || userCount == 0 || unionCount == 0) {
        return WritingEvaluation(
            rating = "Needs Work",
            scorePercent = 15,
            feedback = "Try tracing closer to the character shape.",
            color = AccentRose
        )
    }

    val recall = hitTargetCount.toFloat() / targetCount.toFloat()
    val precision = hitTargetCount.toFloat() / userCount.toFloat()
    val iou = hitTargetCount.toFloat() / unionCount.toFloat()

    val boxW = (maxX - minX) / canvasWidth
    val boxH = (maxY - minY) / canvasHeight
    val sizeMultiplier = when {
        boxW < 0.16f || boxH < 0.16f -> 0.72f
        boxW > 0.92f && boxH > 0.92f -> 0.85f
        else -> 1.0f
    }

    val expectedStrokes = expectedStrokeCount(targetChar)
    val strokeDelta = expectedStrokes?.let { abs(nonEmptyStrokes.size - it) } ?: 0
    val strokeMultiplier = when {
        strokeDelta == 0 -> 1.0f
        strokeDelta == 1 -> 0.90f
        else -> 0.65f
    }

    val blended = (recall * 0.45f) + (precision * 0.35f) + (iou * 0.20f)
    val rawScore = (blended * sizeMultiplier * strokeMultiplier * 100f)
        .toInt()
        .coerceIn(5, 99)

    return when {
        rawScore >= 70 && recall >= 0.62f && precision >= 0.48f -> WritingEvaluation(
            rating = "Good",
            scorePercent = rawScore,
            feedback = "Clean shape and solid coverage on $targetChar!",
            color = AccentMint
        )
        rawScore >= 52 && recall >= 0.45f && precision >= 0.34f -> WritingEvaluation(
            rating = "Decent",
            scorePercent = rawScore,
            feedback = "Readable attempt—check proportions or fill remaining strokes.",
            color = AccentAmber
        )
        else -> WritingEvaluation(
            rating = "Needs Work",
            scorePercent = rawScore,
            feedback = if (strokeDelta >= 2 && expectedStrokes != null) {
                "Target $targetChar is typically $expectedStrokes strokes—try matching the main strokes cleanly."
            } else {
                "Keep strokes centered and follow the guide outline."
            },
            color = AccentRose
        )
    }
}

private fun hypotDist(a: Offset, b: Offset): Float {
    val dx = b.x - a.x
    val dy = b.y - a.y
    return sqrt(dx * dx + dy * dy)
}