package com.example.myjapanese.Screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myjapanese.Logic.SoundEffects
import com.example.myjapanese.Logic.buildProgressiveQuizPlan
import com.example.myjapanese.Logic.evaluateWriting
import com.example.myjapanese.Logic.toQuizEvaluation
import com.example.myjapanese.Recognition.KanaRecognitionManager
import com.example.myjapanese.Recognition.StrokePoint
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import com.example.myjapanese.Model.CharacterStats
import com.example.myjapanese.Model.MasteryTier
import com.example.myjapanese.Model.ScriptType
import com.example.myjapanese.Model.WritingEvaluation
import com.example.myjapanese.Theme.*

private const val DRAW_QUIZ_LENGTH = 8

// Writing speed isn't comparable to tapping an answer, so draw answers use a fixed response time
// and never help or hurt the "fast answer" part of the mastery tiers.
private const val DRAW_FIXED_RESPONSE_MS = 2_000L

/**
 * Draw quiz: you see a romanized sound (like "ka", "ga" or "shān") and write the matching character.
 * Uses the same lesson plan and mastery tracking as the text quiz.
 */
@Composable
fun DrawQuizScreen(
    script: ScriptType,
    masteryMap: Map<String, CharacterStats>,
    onBack: () -> Unit,
    onRecordCharAttempt: (char: String, isCorrect: Boolean, elapsedMs: Long) -> MasteryTier?,
    onSaveRecord: (label: String, accent: Color, score: Int, total: Int) -> Unit
) {
    val accent = script.accent

    var roundSeed by remember(script) { mutableIntStateOf(0) }
    val plan = remember(script, roundSeed) { buildProgressiveQuizPlan(script, masteryMap) }
    val questions = remember(plan) { plan.questions.map { it.kana }.take(DRAW_QUIZ_LENGTH) }
    val questionCount = questions.size

    var qIndex by remember(script, roundSeed) { mutableIntStateOf(0) }
    var score by remember(script, roundSeed) { mutableIntStateOf(0) }
    var isFinished by remember(script, roundSeed) { mutableStateOf(false) }
    var recordSaved by remember(script, roundSeed) { mutableStateOf(false) }

    // Per-question drawing state
    val strokes = remember(qIndex, roundSeed) { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember(qIndex, roundSeed) { mutableStateOf<List<Offset>>(emptyList()) }
    var evaluation by remember(qIndex, roundSeed) { mutableStateOf<WritingEvaluation?>(null) }
    var canvasW by remember { mutableFloatStateOf(1f) }
    var canvasH by remember { mutableFloatStateOf(1f) }
    // Unclear writing (scribble, several characters...) gets a couple of free retries instead of a wrong answer.
    var retries by remember(qIndex, roundSeed) { mutableIntStateOf(0) }
    var retryNote by remember(qIndex, roundSeed) { mutableStateOf<WritingEvaluation?>(null) }
    var checking by remember(qIndex, roundSeed) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val recognizer = KanaRecognitionManager.get(LocalContext.current)
    val penWidthPx = with(LocalDensity.current) { 10.dp.toPx() }
    LaunchedEffect(script) { recognizer.warmUp() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← Exit", color = AccentAmber) }
            Text(
                text = "${script.label} • Draw",
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(text = "Score: $score", fontWeight = FontWeight.SemiBold, color = accent)
        }

        LinearProgressIndicator(
            progress = {
                if (questionCount == 0) 0f
                else if (isFinished) 1f
                else (qIndex + if (evaluation != null) 1 else 0).toFloat() / questionCount
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(99.dp)),
            color = accent,
            trackColor = CardElevated
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (questionCount == 0) {
            Text("No questions available yet.", color = TextMuted)
            return@Column
        }

        // ------------------------- Finished -------------------------
        if (isFinished) {
            LaunchedEffect(roundSeed) {
                if (!recordSaved) {
                    onSaveRecord("${script.label} Draw (${plan.activeRow.shortName})", accent, score, questionCount)
                    recordSaved = true
                }
            }
            val pct = (score * 100) / questionCount
            val summaryShape = RoundedCornerShape(24.dp)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = summaryShape,
                    colors = CardDefaults.cardColors(containerColor = CardCharcoal),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Drawing Quiz Complete!",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "$score / $questionCount ($pct%)",
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                        Text(
                            text = when {
                                pct >= 90 -> "Beautiful handwriting!"
                                pct >= 60 -> "Nice work. Keep practicing the shapes that felt tricky."
                                else -> "Good start. Try the study screen's guide, then draw again."
                            },
                            fontSize = 14.sp,
                            color = TextMuted
                        )
                    }
                }
                Button(
                    onClick = { roundSeed++ },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = accent)
                ) {
                    Text("Try again", color = Color(0xFF141118), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                    Text("Back", color = AccentAmber)
                }
            }
            return@Column
        }

        // ------------------------- Question -------------------------
        val item = questions[qIndex]
        val checked = evaluation != null

        Text(
            text = "Question ${qIndex + 1} of $questionCount",
            fontSize = 12.sp,
            color = TextMuted
        )
        Text(
            text = "Write this in ${script.label}",
            fontSize = 14.sp,
            color = TextMuted
        )
        Text(
            text = item.romaji,
            fontSize = 44.sp,
            fontWeight = FontWeight.ExtraBold,
            color = accent
        )

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(CardCharcoal),
            contentAlignment = Alignment.Center
        ) {
            // After checking, the correct character appears faintly so you can compare
            Text(
                text = item.char,
                fontSize = 160.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary.copy(alpha = if (checked) 0.2f else 0f)
            )

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged {
                        canvasW = it.width.toFloat().coerceAtLeast(1f)
                        canvasH = it.height.toFloat().coerceAtLeast(1f)
                    }
                    .pointerInput(qIndex, roundSeed, checked) {
                        if (checked) return@pointerInput
                        detectDragGestures(
                            onDragStart = { offset ->
                                currentStroke = listOf(
                                    Offset(
                                        (offset.x / size.width).coerceIn(0f, 1f),
                                        (offset.y / size.height).coerceIn(0f, 1f)
                                    )
                                )
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                currentStroke = currentStroke + Offset(
                                    (change.position.x / size.width).coerceIn(0f, 1f),
                                    (change.position.y / size.height).coerceIn(0f, 1f)
                                )
                            },
                            onDragEnd = {
                                if (currentStroke.isNotEmpty()) strokes.add(currentStroke)
                                currentStroke = emptyList()
                            },
                            onDragCancel = { currentStroke = emptyList() }
                        )
                    }
            ) {
                val all = if (currentStroke.isNotEmpty()) strokes + listOf(currentStroke) else strokes.toList()
                all.forEach { pts ->
                    if (pts.size > 1) {
                        val path = Path().apply {
                            moveTo(pts.first().x * size.width, pts.first().y * size.height)
                            for (i in 1 until pts.size) {
                                lineTo(pts[i].x * size.width, pts[i].y * size.height)
                            }
                        }
                        drawPath(
                            path = path,
                            color = accent,
                            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val eval = evaluation
        if (eval == null) {
            retryNote?.let { note ->
                Text(
                    text = note.feedback + if (retries >= 2) " (last chance)" else " (try again)",
                    fontSize = 13.sp,
                    color = note.color,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        strokes.clear()
                        currentStroke = emptyList()
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("Clear", color = AccentAmber) }

                Button(
                    onClick = {
                        val all = if (currentStroke.isNotEmpty()) strokes + listOf(currentStroke) else strokes.toList()
                        val pixelStrokes = all.map { pts -> pts.map { Offset(it.x * canvasW, it.y * canvasH) } }
                        scope.launch {
                            checking = true
                            // Kana: the on-device recognizer decides pass/fail by readability, not stroke imitation.
                            // Other scripts (or a model that failed to load) keep the original grader.
                            val ml = if (recognizer.supports(item.char)) {
                                recognizer.recognize(
                                    item.char,
                                    pixelStrokes.map { st -> st.map { StrokePoint(it.x, it.y) } },
                                    canvasW, canvasH, penWidthPx
                                )
                            } else null
                            val mlEval = ml?.toQuizEvaluation()
                            if (mlEval != null && mlEval.needsRetry && retries < 2) {
                                retries++
                                retryNote = mlEval
                                strokes.clear()
                                currentStroke = emptyList()
                            } else {
                                val result = mlEval ?: evaluateWriting(item.char, pixelStrokes, canvasW, canvasH)
                                retryNote = null
                                evaluation = result
                                currentStroke = emptyList()

                                // Recognizer: readable as the right character = pass. Old grader: Good/Decent = pass.
                                val isCorrect = result.passed ?: (result.rating != "Needs Work")
                                if (isCorrect) {
                                    score++
                                    SoundEffects.playCorrect()
                                } else {
                                    SoundEffects.playWrong()
                                }
                                onRecordCharAttempt(item.char, isCorrect, DRAW_FIXED_RESPONSE_MS)
                            }
                            checking = false
                        }
                    },
                    enabled = !checking,
                    modifier = Modifier.weight(2f),
                    colors = ButtonDefaults.buttonColors(containerColor = accent)
                ) {
                    Text("Check", color = Color(0xFF141118), fontWeight = FontWeight.Bold)
                }
            }
        } else {
            val resultShape = RoundedCornerShape(16.dp)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = resultShape,
                colors = CardDefaults.cardColors(containerColor = CardElevated),
                border = BorderStroke(1.dp, eval.color.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        // Quiz = pass/fail. Only the old grader (non-kana scripts) still reports a percentage.
                        text = if (eval.recognized != null) eval.rating else "${eval.rating} (${eval.scorePercent}%)",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = eval.color
                    )
                    Text(
                        text = "The answer is ${item.char}",
                        fontSize = 14.sp,
                        color = TextPrimary
                    )
                    Text(text = eval.feedback, fontSize = 12.sp, color = TextMuted)
                    eval.debugInfo?.let { Text(text = it, fontSize = 10.sp, color = TextMuted.copy(alpha = 0.7f)) }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    if (qIndex + 1 >= questionCount) isFinished = true else qIndex++
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = accent)
            ) {
                Text(
                    text = if (qIndex + 1 >= questionCount) "Finish" else "Next",
                    color = Color(0xFF141118),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}