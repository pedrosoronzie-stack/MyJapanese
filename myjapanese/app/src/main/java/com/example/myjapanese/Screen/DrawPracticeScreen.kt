package com.example.myjapanese.Screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myjapanese.Data.DrawPracticeStore
import com.example.myjapanese.Data.charactersFor
import com.example.myjapanese.Logic.DrawPracticePlanner
import com.example.myjapanese.Logic.DrawProgress
import com.example.myjapanese.Logic.SoundEffects
import com.example.myjapanese.Logic.evaluateWriting
import com.example.myjapanese.Logic.toQuizEvaluation
import com.example.myjapanese.Model.KanaItem
import com.example.myjapanese.Model.ScriptType
import com.example.myjapanese.Model.WritingEvaluation
import com.example.myjapanese.Recognition.KanaRecognitionManager
import com.example.myjapanese.Recognition.StrokePoint
import com.example.myjapanese.Theme.*
import kotlinx.coroutines.launch

/**
 * Draw practice: same drawing as the draw quiz, but relaxed. No score, no timer, no quiz record, no end:
 * it just keeps asking you to write characters. Characters you keep missing (3+ times) come back much more often,
 * and ones you reliably get right show up less, so the practice goes where you need it.
 */
@Composable
fun DrawPracticeScreen(
    script: ScriptType,
    onBack: () -> Unit
) {
    val accent = script.accent
    val context = LocalContext.current
    val store = remember(context) { DrawPracticeStore(context) }
    val items = remember(script) { charactersFor(script) }
    val progress = remember(script) { mutableStateMapOf<String, DrawProgress>().apply { putAll(store.load()) } }
    val recent = remember(script) { mutableStateListOf<String>() }

    fun pickNext(): KanaItem {
        val ch = DrawPracticePlanner.pickNext(items.map { it.char }, progress, recent)
        recent.add(ch)
        return items.first { it.char == ch }
    }

    var item by remember(script) { mutableStateOf(pickNext()) }
    var questionNo by remember(script) { mutableIntStateOf(1) }

    val strokes = remember(item.char, questionNo) { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember(item.char, questionNo) { mutableStateOf<List<Offset>>(emptyList()) }
    var evaluation by remember(item.char, questionNo) { mutableStateOf<WritingEvaluation?>(null) }
    var retryNote by remember(item.char, questionNo) { mutableStateOf<String?>(null) }
    var checking by remember(item.char, questionNo) { mutableStateOf(false) }
    var canvasW by remember { mutableFloatStateOf(1f) }
    var canvasH by remember { mutableFloatStateOf(1f) }

    val scope = rememberCoroutineScope()
    val recognizer = KanaRecognitionManager.get(context)
    val penWidthPx = with(LocalDensity.current) { 10.dp.toPx() }
    LaunchedEffect(script) { recognizer.warmUp() }

    fun record(correct: Boolean) {
        val old = progress[item.char] ?: DrawProgress()
        progress[item.char] = DrawPracticePlanner.afterAnswer(old, correct)
        store.save(progress)
    }

    val weak = items.filter { DrawPracticePlanner.isStruggling(progress[it.char] ?: DrawProgress()) }
    val checked = evaluation != null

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
            Text("${script.label} • Draw practice", fontWeight = FontWeight.Bold, color = TextPrimary)
            Spacer(modifier = Modifier.width(64.dp))
        }

        Text(
            text = if (weak.isEmpty()) "Practice mode: no score, no timer"
            else "Focusing on: " + weak.joinToString(" ") { it.char },
            fontSize = 12.sp,
            color = if (weak.isEmpty()) TextMuted else AccentAmber
        )
        Spacer(modifier = Modifier.height(8.dp))

        Text("Write this in ${script.label}", fontSize = 14.sp, color = TextMuted)
        Text(item.romaji, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold, color = accent)
        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(CardCharcoal),
            contentAlignment = Alignment.Center
        ) {
            // After checking, the correct character appears faintly so you can compare.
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
                    .pointerInput(item.char, questionNo, checked) {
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
                            for (i in 1 until pts.size) lineTo(pts[i].x * size.width, pts[i].y * size.height)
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
            retryNote?.let {
                Text(it, fontSize = 13.sp, color = AccentAmber, modifier = Modifier.padding(bottom = 6.dp))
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
                        val pixel = all.map { pts -> pts.map { Offset(it.x * canvasW, it.y * canvasH) } }
                        scope.launch {
                            checking = true
                            val ml = if (recognizer.supports(item.char)) {
                                recognizer.recognize(
                                    item.char,
                                    pixel.map { st -> st.map { StrokePoint(it.x, it.y) } },
                                    canvasW, canvasH, penWidthPx
                                )
                            } else null
                            val mlEval = ml?.toQuizEvaluation()
                            if (mlEval != null && mlEval.needsRetry) {
                                // Unreadable / scribble / several characters: not a miss, just write it again.
                                retryNote = mlEval.feedback
                                strokes.clear()
                                currentStroke = emptyList()
                            } else {
                                val result = mlEval ?: evaluateWriting(item.char, pixel, canvasW, canvasH)
                                val ok = result.passed ?: (result.rating != "Needs Work")
                                retryNote = null
                                evaluation = result
                                currentStroke = emptyList()
                                record(ok)
                                if (ok) SoundEffects.playCorrect() else SoundEffects.playWrong()
                            }
                            checking = false
                        }
                    },
                    enabled = !checking && (strokes.isNotEmpty() || currentStroke.isNotEmpty()),
                    modifier = Modifier.weight(2f),
                    colors = ButtonDefaults.buttonColors(containerColor = accent)
                ) { Text("Check", color = Color(0xFF141118), fontWeight = FontWeight.Bold) }
            }
            TextButton(onClick = {
                // Giving up counts as a miss so the character comes back sooner.
                record(false)
                evaluation = WritingEvaluation(
                    rating = "Skipped", scorePercent = 0,
                    feedback = "No problem. Look at ${item.char} and try it again next time.",
                    color = AccentAmber, passed = false, recognized = ""
                )
            }) { Text("Show answer", color = TextMuted) }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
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
                        // Pass / fail only. Only the old shape grader (used if the model can't load) has a percentage.
                        text = if (eval.recognized != null) eval.rating else "${eval.rating} (${eval.scorePercent}%)",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = eval.color
                    )
                    Text("The answer is ${item.char}", fontSize = 14.sp, color = TextPrimary)
                    Text(eval.feedback, fontSize = 12.sp, color = TextMuted)
                    eval.debugInfo?.let { Text(it, fontSize = 10.sp, color = TextMuted.copy(alpha = 0.7f)) }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    item = pickNext()
                    questionNo++
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = accent)
            ) { Text("Next", color = Color(0xFF141118), fontWeight = FontWeight.Bold) }
        }
    }
}
