package com.example.myjapanese.Screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myjapanese.Logic.SoundEffects
import com.example.myjapanese.Logic.evaluateWriting
import com.example.myjapanese.Logic.toPracticeEvaluation
import com.example.myjapanese.Recognition.KanaRecognitionManager
import com.example.myjapanese.Recognition.StrokePoint
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import com.example.myjapanese.Model.CharacterStats
import com.example.myjapanese.Model.KanaItem
import com.example.myjapanese.Model.MasteryTier
import com.example.myjapanese.Model.ScriptType
import com.example.myjapanese.Model.StudyMode
import com.example.myjapanese.Model.WritingEvaluation
import com.example.myjapanese.Theme.*

@Composable
fun CharacterStudyScreen(
    script: ScriptType,
    items: List<KanaItem>,
    initialIndex: Int,
    masteryMap: Map<String, CharacterStats>,
    onBack: () -> Unit,
    onSpeak: (String) -> Unit
) {
    var currentIndex by remember { mutableIntStateOf(initialIndex) }
    var slideDirection by remember { mutableIntStateOf(1) }
    var mode by remember { mutableStateOf(StudyMode.FLASHCARD) }
    var isFlipped by remember { mutableStateOf(false) }

    val currentItem = items[currentIndex]
    val stats = masteryMap[currentItem.char] ?: CharacterStats(currentItem.char)
    val tier = stats.tier

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = onBack) {
                Text("← ${script.label}", color = AccentAmber)
            }
            Text(
                text = "${currentIndex + 1} / ${items.size}",
                style = MaterialTheme.typography.labelLarge,
                color = TextMuted
            )
            TextButton(onClick = { onSpeak(currentItem.speech) }) {
                Text("🔊 Audio", color = AccentViolet)
            }
        }

        // Tier Status Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(CardCharcoal)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(tier.color.copy(alpha = 0.18f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (tier == MasteryTier.UNRANKED) "Unranked" else "${tier.shortBadge} ${tier.label}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = tier.color
                )
            }
            Text(
                text = stats.nextTierRequirement(),
                fontSize = 11.sp,
                color = TextMuted,
                textAlign = TextAlign.End,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(CardCharcoal)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            StudyMode.entries.forEach { tab ->
                val active = mode == tab
                val tabBg by animateColorAsState(
                    targetValue = if (active) script.accent else Color.Transparent,
                    animationSpec = tween(220),
                    label = "tab_bg"
                )
                val tabText by animateColorAsState(
                    targetValue = if (active) Color(0xFF141118) else TextMuted,
                    animationSpec = tween(220),
                    label = "tab_text"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tabBg)
                        .clickable {
                            mode = tab
                            isFlipped = false
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        fontWeight = FontWeight.SemiBold,
                        color = tabText
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                fadeIn(tween(220)) togetherWith fadeOut(tween(180))
            },
            modifier = Modifier.weight(1f),
            label = "study_mode_switch"
        ) { activeMode ->
            when (activeMode) {
                StudyMode.FLASHCARD -> {
                    AnimatedContent(
                        targetState = currentIndex,
                        transitionSpec = {
                            val dir = slideDirection
                            (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { w ->
                                (w * 0.25f * dir).toInt()
                            } + fadeIn(tween(200))) togetherWith (slideOutHorizontally(tween(200)) { w ->
                                (-w * 0.25f * dir).toInt()
                            } + fadeOut(tween(160)))
                        },
                        label = "flashcard_char_slide"
                    ) { idx ->
                        FlashcardModeView(
                            item = items[idx],
                            accent = script.accent,
                            isFlipped = isFlipped,
                            onToggleFlip = { isFlipped = !isFlipped },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                StudyMode.WRITING -> {
                    WritingCanvasModeView(
                        item = currentItem,
                        accent = script.accent,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = {
                    slideDirection = -1
                    isFlipped = false
                    currentIndex = if (currentIndex == 0) items.lastIndex else currentIndex - 1
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Previous")
            }
            Button(
                onClick = {
                    slideDirection = 1
                    isFlipped = false
                    currentIndex = (currentIndex + 1) % items.size
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = script.accent)
            ) {
                Text("Next", color = Color(0xFF141118), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun FlashcardModeView(
    item: KanaItem,
    accent: Color,
    isFlipped: Boolean,
    onToggleFlip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "card_flip"
    )
    val showingBack = rotation > 90f

    Card(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
            }
            .clickable { onToggleFlip() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (showingBack) CardElevated else CardCharcoal
        ),
        border = BorderStroke(
            width = 1.dp,
            color = accent.copy(alpha = if (showingBack) 0.55f else 0.3f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (showingBack) rotationY = 180f
                }
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = item.char,
                fontSize = if (showingBack) 68.sp else 88.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (showingBack) {
                Text(
                    text = item.romaji,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = item.hint,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextMuted
                )
            } else {
                Text(
                    text = "Tap card to flip",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
fun WritingCanvasModeView(
    item: KanaItem,
    accent: Color,
    modifier: Modifier = Modifier
) {
    // Store normalized points (0f..1f) so strokes stay aligned even when the score card expands
    val normalizedStrokes = remember(item.char) { mutableStateListOf<List<Offset>>() }
    var currentNormalizedStroke by remember(item.char) { mutableStateOf<List<Offset>>(emptyList()) }
    var showGuide by remember(item.char) { mutableStateOf(true) }
    var evaluation by remember(item.char) { mutableStateOf<WritingEvaluation?>(null) }
    var canvasW by remember { mutableFloatStateOf(1f) }
    var canvasH by remember { mutableFloatStateOf(1f) }
    var checking by remember(item.char) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val recognizer = KanaRecognitionManager.get(LocalContext.current)
    val penWidthPx = with(LocalDensity.current) { 10.dp.toPx() }
    // Load the on-device model as soon as a kana writing screen opens so "Check" feels instant.
    LaunchedEffect(item.char) { recognizer.warmUp() }

    val guideAlpha by animateFloatAsState(
        targetValue = if (showGuide) 0.14f else 0f,
        animationSpec = tween(220),
        label = "guide_alpha"
    )

    fun toNormalized(offset: Offset, width: Float, height: Float): Offset {
        val safeW = width.coerceAtLeast(1f)
        val safeH = height.coerceAtLeast(1f)
        return Offset(
            x = (offset.x / safeW).coerceIn(0f, 1f),
            y = (offset.y / safeH).coerceIn(0f, 1f)
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Write: ${item.romaji}",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { showGuide = !showGuide }) {
                    Text(if (showGuide) "Hide Guide" else "Show Guide", color = TextMuted)
                }
                TextButton(onClick = {
                    normalizedStrokes.clear()
                    currentNormalizedStroke = emptyList()
                    evaluation = null
                }) {
                    Text("Clear", color = AccentAmber)
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(CardCharcoal),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = item.char,
                fontSize = 160.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary.copy(alpha = guideAlpha)
            )

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(item.char) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                evaluation = null
                                canvasW = size.width.toFloat().coerceAtLeast(1f)
                                canvasH = size.height.toFloat().coerceAtLeast(1f)
                                currentNormalizedStroke = listOf(toNormalized(offset, canvasW, canvasH))
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                canvasW = size.width.toFloat().coerceAtLeast(1f)
                                canvasH = size.height.toFloat().coerceAtLeast(1f)
                                currentNormalizedStroke = currentNormalizedStroke +
                                        toNormalized(change.position, canvasW, canvasH)
                            },
                            onDragEnd = {
                                if (currentNormalizedStroke.isNotEmpty()) {
                                    normalizedStrokes.add(currentNormalizedStroke)
                                }
                                currentNormalizedStroke = emptyList()
                            },
                            onDragCancel = {
                                currentNormalizedStroke = emptyList()
                            }
                        )
                    }
            ) {
                canvasW = size.width.coerceAtLeast(1f)
                canvasH = size.height.coerceAtLeast(1f)

                val allNormStrokes = if (currentNormalizedStroke.isNotEmpty()) {
                    normalizedStrokes + listOf(currentNormalizedStroke)
                } else {
                    normalizedStrokes
                }

                allNormStrokes.forEach { normPts ->
                    if (normPts.size > 1) {
                        val path = Path().apply {
                            moveTo(normPts.first().x * size.width, normPts.first().y * size.height)
                            for (i in 1 until normPts.size) {
                                lineTo(normPts[i].x * size.width, normPts[i].y * size.height)
                            }
                        }
                        drawPath(
                            path = path,
                            color = accent,
                            style = Stroke(
                                width = 10.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                val allNorm = if (currentNormalizedStroke.isNotEmpty()) {
                    normalizedStrokes + listOf(currentNormalizedStroke)
                } else {
                    normalizedStrokes.toList()
                }
                val pixelStrokes = allNorm.map { normPts ->
                    normPts.map { pt -> Offset(pt.x * canvasW, pt.y * canvasH) }
                }
                fun show(result: WritingEvaluation) {
                    evaluation = result
                    when {
                        result.needsRetry -> {}
                        result.passed != null -> if (result.passed) SoundEffects.playCorrect() else SoundEffects.playWrong()
                        result.rating == "Good" -> SoundEffects.playCorrect()
                        result.rating == "Needs Work" -> SoundEffects.playWrong()
                    }
                }
                // Hiragana / katakana are judged by the on-device handwriting recognizer; every other
                // script (and any failure to load the model) keeps the original shape-based grader.
                scope.launch {
                    checking = true
                    val ml = if (recognizer.supports(item.char)) {
                        recognizer.recognize(
                            item.char,
                            pixelStrokes.map { st -> st.map { StrokePoint(it.x, it.y) } },
                            canvasW, canvasH, penWidthPx
                        )
                    } else null
                    show(ml?.toPracticeEvaluation() ?: evaluateWriting(item.char, pixelStrokes, canvasW, canvasH))
                    checking = false
                }
            },
            enabled = !checking,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = CardElevated)
        ) {
            Text("Check Writing", color = TextPrimary, fontWeight = FontWeight.SemiBold)
        }

        AnimatedVisibility(
            visible = evaluation != null,
            enter = expandVertically(tween(220)) + fadeIn(tween(220)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
        ) {
            evaluation?.let { eval ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CardElevated),
                    border = BorderStroke(1.dp, eval.color.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "${eval.rating} (${eval.scorePercent}%)",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = eval.color
                        )
                        Text(
                            text = eval.feedback,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                        // Developer-only recognizer details; compiled out of the visible UI in release builds.
                        eval.debugInfo?.let {
                            Text(text = it, fontSize = 10.sp, color = TextMuted.copy(alpha = 0.7f))
                        }
                    }
                }
            }
        }
    }
}