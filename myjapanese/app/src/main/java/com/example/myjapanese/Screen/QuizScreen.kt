package com.example.myjapanese.Screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myjapanese.Data.charactersFor
import com.example.myjapanese.Data.scriptOf
import com.example.myjapanese.Logic.QuestionDirection
import com.example.myjapanese.Logic.SoundEffects
import com.example.myjapanese.Logic.analyzeExamReadiness
import com.example.myjapanese.Logic.buildComprehensiveExamQuestions
import com.example.myjapanese.Logic.buildProgressiveQuizPlan
import com.example.myjapanese.Logic.examCharactersFor
import com.example.myjapanese.Model.CharacterStats
import com.example.myjapanese.Model.KanaItem
import com.example.myjapanese.Model.MasteryTier
import com.example.myjapanese.Model.QuizMode
import com.example.myjapanese.Model.ScriptType
import com.example.myjapanese.Theme.*

private data class QuizOptionChoice(
    val id: String,
    val displayText: String,
    val isCorrect: Boolean
)

@Composable
fun ScriptQuizScreen(
    mode: QuizMode,
    script: ScriptType,
    masteryMap: Map<String, CharacterStats>,
    onBack: () -> Unit,
    onSpeak: (String) -> Unit,
    onRecordCharAttempt: (char: String, isCorrect: Boolean, elapsedMs: Long) -> MasteryTier?,
    onSaveRecord: (label: String, accent: Color, score: Int, total: Int) -> Unit
) {
    val isExam = mode == QuizMode.COMPREHENSIVE_EXAM
    val language = LocalLearningLanguage.current
    val accent = if (isExam) AccentMint else script.accent

    var roundSeed by remember(mode, script) { mutableIntStateOf(0) }

    val progressivePlan = remember(mode, script, roundSeed) {
        if (!isExam) buildProgressiveQuizPlan(script, masteryMap) else null
    }
    val questions = remember(mode, script, roundSeed) {
        if (isExam) buildComprehensiveExamQuestions(language, masteryMap, questionCount = 25)
        else progressivePlan!!.questions
    }
    val optionPool = remember(mode, script, roundSeed) {
        if (isExam) examCharactersFor(language)
        else progressivePlan!!.optionPool
    }
    val questionCount = questions.size

    var qIndex by remember(mode, script, roundSeed) { mutableIntStateOf(0) }
    var score by remember(mode, script, roundSeed) { mutableIntStateOf(0) }
    var selectedOptionId by remember(qIndex, mode, script, roundSeed) { mutableStateOf<String?>(null) }
    var questionStartMs by remember(qIndex, mode, script, roundSeed) { mutableLongStateOf(System.currentTimeMillis()) }
    var isFinished by remember(mode, script, roundSeed) { mutableStateOf(false) }
    var recordSaved by remember(mode, script, roundSeed) { mutableStateOf(false) }
    val tierPromotions = remember(mode, script, roundSeed) { mutableStateListOf<Pair<String, MasteryTier>>() }
    val sessionAnswers = remember(mode, script, roundSeed) { mutableStateMapOf<String, Boolean>() }

    val progressFraction by animateFloatAsState(
        targetValue = if (isFinished) 1f else (qIndex + if (selectedOptionId != null) 1 else 0).toFloat() / questionCount,
        animationSpec = tween(300, easing = FastOutSlowInEasing),
        label = "quiz_progress"
    )

    val titleText = if (isExam) language.examTitle else "${script.label} • ${progressivePlan!!.activeRow.shortName}"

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
            TextButton(onClick = onBack) {
                Text("← Exit", color = AccentAmber)
            }
            Text(
                text = titleText,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = "Score: $score",
                fontWeight = FontWeight.SemiBold,
                color = accent
            )
        }

        LinearProgressIndicator(
            progress = { progressFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(99.dp)),
            color = accent,
            trackColor = CardElevated
        )

        Spacer(modifier = Modifier.height(14.dp))

        AnimatedContent(
            targetState = if (isFinished) -1 else qIndex,
            transitionSpec = {
                (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { w -> (w * 0.25f).toInt() } +
                        fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(200)) { w -> (-w * 0.25f).toInt() } +
                                fadeOut(tween(160)))
            },
            modifier = Modifier.fillMaxSize(),
            label = "quiz_step"
        ) { stepIndex ->
            if (stepIndex == -1) {
                LaunchedEffect(roundSeed) {
                    if (!recordSaved) {
                        val logLabel = if (isExam) "${language.label} ${language.examShortLabel}" else "${script.label} (${progressivePlan!!.activeRow.shortName})"
                        onSaveRecord(logLabel, accent, score, questionCount)
                        recordSaved = true
                    }
                }

                val pct = ((score.toFloat() / questionCount) * 100f).toInt()
                val examReport = remember(isFinished, roundSeed) {
                    if (isExam) analyzeExamReadiness(language, masteryMap, sessionAnswers) else null
                }
                val summaryShape = RoundedCornerShape(24.dp)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(summaryShape),
                        shape = summaryShape,
                        colors = CardDefaults.cardColors(containerColor = CardCharcoal),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isExam) "Exam Diagnostic Complete" else "Lesson Quiz Complete!",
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

                            if (examReport != null) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                Text(
                                    text = examReport.readinessLabel,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = AccentAmber
                                )
                                Text(
                                    text = examReport.perScript.joinToString("  •  ") {
                                        "${it.script.label} Mastered: ${it.mastered}/${it.total}"
                                    },
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Strongest: ${examReport.strongestRowLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AccentMint
                                )
                                Text(
                                    text = "Needs Focus: ${examReport.weakestRowLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AccentRose
                                )
                            }

                            if (tierPromotions.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Tier Promotions:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AccentMint
                                )
                                tierPromotions.distinctBy { it.first }.forEach { (ch, newTier) ->
                                    Text(
                                        text = "$ch → ${newTier.shortBadge} ${newTier.label}",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = newTier.color
                                    )
                                }
                            } else if (examReport == null) {
                                Text(
                                    text = "Keep drilling to promote characters toward Mastered!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onBack,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (isExam) "Menu" else script.label)
                                }
                                Button(
                                    onClick = { roundSeed++ },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = accent)
                                ) {
                                    Text(
                                        text = "Next Quiz →",
                                        color = Color(0xFF141118),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val qItem = questions[stepIndex]
                val currentTarget = qItem.kana
                val direction = qItem.direction
                // In the exam, wrong answers come from the same script as the question (e.g. Katakana with Katakana)
                val targetScript = if (isExam) scriptOf(currentTarget.char, language) ?: script else script

                val options: List<QuizOptionChoice> = remember(stepIndex, mode, script, roundSeed) {
                    val sameScriptPool = if (isExam) {
                        charactersFor(targetScript)
                    } else {
                        optionPool
                    }

                    val distractors = sameScriptPool
                        .filter { candidate: KanaItem ->
                            if (direction == QuestionDirection.ROMANJI_TO_KANA) {
                                candidate.char != currentTarget.char
                            } else {
                                candidate.romaji != currentTarget.romaji
                            }
                        }
                        .distinctBy { candidate: KanaItem ->
                            if (direction == QuestionDirection.ROMANJI_TO_KANA) candidate.char else candidate.romaji
                        }
                        .shuffled()
                        .take(3)

                    (distractors + currentTarget).shuffled().map { item: KanaItem ->
                        if (direction == QuestionDirection.ROMANJI_TO_KANA) {
                            QuizOptionChoice(
                                id = item.char,
                                displayText = item.char,
                                isCorrect = item.char == currentTarget.char
                            )
                        } else {
                            QuizOptionChoice(
                                id = item.romaji,
                                displayText = item.romaji,
                                isCorrect = item.romaji == currentTarget.romaji
                            )
                        }
                    }
                }

                val promptInstruction = if (direction == QuestionDirection.ROMANJI_TO_KANA) {
                    "Pick the character for:"
                } else {
                    "Pick the ${language.romanizationName} for:"
                }

                val promptDisplay = if (direction == QuestionDirection.ROMANJI_TO_KANA) {
                    currentTarget.romaji
                } else {
                    currentTarget.char
                }

                val promptCardShape = RoundedCornerShape(24.dp)

                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Question ${stepIndex + 1} of $questionCount",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextMuted
                        )
                        if (isExam) {
                            Text(
                                text = targetScript.label.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = targetScript.accent
                            )
                        } else if (progressivePlan!!.reviewCountIncluded > 0) {
                            Text(
                                text = "+${progressivePlan.reviewCountIncluded} spiral review",
                                style = MaterialTheme.typography.labelMedium,
                                color = AccentViolet
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(promptCardShape),
                        shape = promptCardShape,
                        colors = CardDefaults.cardColors(containerColor = CardCharcoal),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = promptInstruction,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = promptDisplay,
                                fontSize = if (direction == QuestionDirection.KANA_TO_ROMANJI) 44.sp else 34.sp,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                textAlign = TextAlign.Center
                            )
                            TextButton(onClick = { onSpeak(currentTarget.speech) }) {
                                Text("🔊 Listen Hint", color = AccentViolet)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        options.forEach { option ->
                            val isPicked = selectedOptionId == option.id
                            val isCorrect = option.isCorrect
                            val targetBorder = when {
                                selectedOptionId == null -> MaterialTheme.colorScheme.outline
                                isCorrect -> AccentMint
                                isPicked -> AccentRose
                                else -> MaterialTheme.colorScheme.outline
                            }
                            val targetCardBg = when {
                                selectedOptionId != null && isCorrect -> AccentMint.copy(alpha = 0.12f)
                                isPicked && !isCorrect -> AccentRose.copy(alpha = 0.12f)
                                else -> CardCharcoal
                            }
                            val borderColor by animateColorAsState(
                                targetValue = targetBorder,
                                animationSpec = tween(220),
                                label = "option_border"
                            )
                            val cardBg by animateColorAsState(
                                targetValue = targetCardBg,
                                animationSpec = tween(220),
                                label = "option_bg"
                            )
                            val optionShape = RoundedCornerShape(16.dp)

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(optionShape)
                                    .clickable(enabled = selectedOptionId == null) {
                                        val elapsed = (System.currentTimeMillis() - questionStartMs).coerceAtLeast(150L)
                                        selectedOptionId = option.id
                                        if (isCorrect) {
                                            score++
                                            SoundEffects.playCorrect()
                                        } else {
                                            SoundEffects.playWrong()
                                        }
                                        sessionAnswers[currentTarget.char] = isCorrect

                                        val promotedTier = onRecordCharAttempt(currentTarget.char, isCorrect, elapsed)
                                        if (promotedTier != null) {
                                            tierPromotions.add(currentTarget.char to promotedTier)
                                        }
                                    },
                                shape = optionShape,
                                colors = CardDefaults.cardColors(containerColor = cardBg),
                                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                                border = BorderStroke(1.5.dp, borderColor)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = option.displayText,
                                        fontSize = if (direction == QuestionDirection.ROMANJI_TO_KANA) 28.sp else 20.sp,
                                        lineHeight = if (direction == QuestionDirection.ROMANJI_TO_KANA) 32.sp else 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                    if (selectedOptionId != null && isCorrect) {
                                        Text("Correct", color = AccentMint, fontWeight = FontWeight.Bold)
                                    } else if (isPicked && !isCorrect) {
                                        Text("Wrong", color = AccentRose, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    AnimatedVisibility(
                        visible = selectedOptionId != null,
                        enter = slideInVertically(tween(220)) { it / 2 } + fadeIn(tween(220))
                    ) {
                        Button(
                            onClick = {
                                if (qIndex + 1 < questionCount) {
                                    qIndex++
                                } else {
                                    isFinished = true
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = accent)
                        ) {
                            Text(
                                text = if (qIndex + 1 < questionCount) "Next Question" else "See Results",
                                color = Color(0xFF141118),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}