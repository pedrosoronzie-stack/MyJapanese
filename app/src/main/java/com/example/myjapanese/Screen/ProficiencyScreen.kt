package com.example.myjapanese.Screen

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myjapanese.Logic.calculateProficiency
import com.example.myjapanese.Model.CharacterStats
import com.example.myjapanese.Model.MasteryTier
import com.example.myjapanese.Model.QuizRecord
import com.example.myjapanese.Theme.*

/** Circular progress bar. [fraction] is 0..1 and the arc animates when it changes. */
@Composable
fun ProficiencyRing(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 14.dp,
    trackColor: Color = Color.White.copy(alpha = 0.08f),
    content: @Composable BoxScope.() -> Unit = {}
) {
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "proficiency_ring"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val topLeft = Offset(stroke / 2f, stroke / 2f)
            val arcSize = Size(size.width - stroke, size.height - stroke)

            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke)
            )
            if (animated > 0.001f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * animated,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        content()
    }
}

/** Color used for the overall ring: New has no tier color yet, so use the app accent. */
fun proficiencyColor(tier: MasteryTier): Color =
    if (tier == MasteryTier.UNRANKED) AccentViolet else tier.color

@Composable
fun ProficiencyScreen(
    masteryMap: Map<String, CharacterStats>,
    quizRecords: List<QuizRecord>,
    onBack: () -> Unit,
    onOpenRecords: () -> Unit
) {
    val language = LocalLearningLanguage.current
    val overall = calculateProficiency(masteryMap, language)
    val ringColor = proficiencyColor(overall.tier)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("← Back", color = AccentAmber)
            }
            Text(
                text = "My Proficiency",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.width(56.dp))
        }

        // ---- Big circular bar ----
        ProficiencyRing(
            fraction = overall.fraction,
            color = ringColor,
            modifier = Modifier.size(230.dp),
            strokeWidth = 18.dp
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${overall.percent}%",
                    fontSize = 46.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary
                )
                Text(
                    text = overall.tier.label,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = ringColor
                )
                Text(
                    text = "overall level",
                    fontSize = 12.sp,
                    color = TextMuted
                )
            }
        }

        // ---- Progress to next tier ----
        val next = overall.nextTier
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = if (next == null) "Peak level reached: Mastered V" else "Progress to ${next.label}",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            LinearProgressIndicator(
                progress = overall.progressToNextTier,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50)),
                color = ringColor,
                trackColor = Color.White.copy(alpha = 0.08f)
            )
            Text(
                text = if (next == null) "Every character is at Mastered V."
                else "${(overall.progressToNextTier * 100).toInt()}% of the way there (average across all ${overall.totalChars} characters and phrases)",
                fontSize = 12.sp,
                color = TextMuted
            )
        }

        // ---- Quick stats ----
        val avgQuiz = if (quizRecords.isEmpty()) null else quizRecords.map { it.accuracyPercent }.average().toInt()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatBox("Mastered", "${overall.masteredChars}/${overall.totalChars}", AccentMint, Modifier.weight(1f))
            StatBox("Quizzes", "${quizRecords.size}", AccentViolet, Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatBox("Avg score", avgQuiz?.let { "$it%" } ?: "—", AccentAmber, Modifier.weight(1f))
            StatBox("Exam accuracy", overall.examAccuracyPercent?.let { "$it%" } ?: "—", AccentRose, Modifier.weight(1f))
        }

        // ---- Quiz records (moved here from the main menu) ----
        val recordsShape = RoundedCornerShape(20.dp)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(recordsShape)
                .clickable { onOpenRecords() },
            shape = recordsShape,
            colors = CardDefaults.cardColors(containerColor = CardElevated),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            border = BorderStroke(1.dp, AccentViolet.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Quiz Records",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = if (quizRecords.isEmpty()) "No quizzes taken yet" else "${quizRecords.size} quizzes taken",
                        fontSize = 12.sp,
                        color = AccentViolet
                    )
                }
                Text(text = "View ›", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AccentViolet)
            }
        }

        // ---- Tier ladder ----
        SectionCard(title = "Your characters & phrases by tier") {
            MasteryTier.entries.reversed().forEach { tier ->
                val count = overall.tierCounts[tier] ?: 0
                val share = if (overall.totalChars == 0) 0f else count.toFloat() / overall.totalChars
                TierRow(tier = tier, count = count, share = share, isCurrent = tier == overall.tier)
            }
        }

        // ---- Per script ----
        SectionCard(title = "By area") {
            overall.scripts.forEach { sp ->
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${sp.label}  ${sp.nativeLabel}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = "${sp.tier.label} • ${(sp.fraction * 100).toInt()}%",
                            fontSize = 12.sp,
                            color = proficiencyColor(sp.tier)
                        )
                    }
                    LinearProgressIndicator(
                        progress = sp.fraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                        color = sp.accent,
                        trackColor = Color.White.copy(alpha = 0.08f)
                    )
                    Text(
                        text = "${sp.masteredChars}/${sp.totalChars} mastered",
                        fontSize = 11.sp,
                        color = TextMuted
                    )
                }
            }
        }

        Text(
            text = "How this is calculated: every character and conversation phrase has a tier from your quizzes (Familiar, Proficient, Mastered I) and, for characters, exams (Mastered II to V). " +
                    "Your overall level is the average tier of everything, so the ring fills as more items rise in tier.",
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = TextMuted,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun StatBox(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Card(
        modifier = modifier,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = CardCharcoal),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = accent)
            Text(text = label, fontSize = 12.sp, color = TextMuted)
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = CardCharcoal),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            content()
        }
    }
}

@Composable
private fun TierRow(tier: MasteryTier, count: Int, share: Float, isCurrent: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .width(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(tier.color.copy(alpha = 0.16f))
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = tier.shortBadge.ifEmpty { "—" },
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = tier.color,
                maxLines = 1,
                softWrap = false
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = if (isCurrent) "${tier.label}  ← your level" else tier.label,
                fontSize = 13.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                color = if (isCurrent) proficiencyColor(tier) else TextPrimary,
                maxLines = 1
            )
            LinearProgressIndicator(
                progress = share,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(50)),
                color = tier.color,
                trackColor = Color.White.copy(alpha = 0.06f)
            )
        }
        Text(
            text = "$count",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
            modifier = Modifier.width(30.dp),
            textAlign = TextAlign.End
        )
    }
}