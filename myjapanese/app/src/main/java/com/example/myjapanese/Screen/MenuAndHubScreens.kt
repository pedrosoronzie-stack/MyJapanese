package com.example.myjapanese.Screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myjapanese.Data.allConversationPhrases
import com.example.myjapanese.Data.charactersFor
import com.example.myjapanese.Data.lessonRowsFor
import com.example.myjapanese.Logic.calculateProficiency
import com.example.myjapanese.Logic.currentUnlockedRowIndex
import com.example.myjapanese.Logic.examCharactersFor
import com.example.myjapanese.Model.CharacterStats
import com.example.myjapanese.Model.KanaItem
import com.example.myjapanese.Model.MasteryTier
import com.example.myjapanese.Model.QuizRecord
import com.example.myjapanese.Model.ScriptType
import com.example.myjapanese.Theme.*

private data class CharacterRowGroup(
    val title: String,
    val slots: List<IndexedValue<KanaItem>?>
)

private fun buildRowGroups(script: ScriptType, items: List<KanaItem>): List<CharacterRowGroup> {
    if (!script.usesKanaGrid && script != ScriptType.KANJI) {
        // Hangul & Hanzi: one titled group per lesson row, wrapped at 5 tiles per line
        val columns = 5
        return lessonRowsFor(script).flatMap { row ->
            row.items.chunked(columns).mapIndexed { chunkIdx, chunk ->
                CharacterRowGroup(
                    title = if (chunkIdx == 0) row.title else "",
                    slots = List(columns) { col ->
                        chunk.getOrNull(col)?.let { item ->
                            val idx = items.indexOfFirst { it.char == item.char }
                            if (idx >= 0) IndexedValue(idx, item) else null
                        }
                    }
                )
            }
        }
    }

    if (script == ScriptType.KANJI) {
        return items.withIndex()
            .chunked(3)
            .mapIndexed { rowIndex, chunk ->
                val padded: List<IndexedValue<KanaItem>?> = List(3) { col -> chunk.getOrNull(col) }
                CharacterRowGroup(
                    title = if (rowIndex == 0) "Core Kanji (Nature & Elements)" else "Core Kanji (World & People)",
                    slots = padded
                )
            }
    }

    val rowSpecs = listOf(
        "Vowels (A · I · U · E · O)" to listOf(0, 1, 2, 3, 4),
        "K-Row (KA · KI · KU · KE · KO)" to listOf(5, 6, 7, 8, 9),
        "S-Row (SA · SHI · SU · SE · SO)" to listOf(10, 11, 12, 13, 14),
        "T-Row (TA · CHI · TSU · TE · TO)" to listOf(15, 16, 17, 18, 19),
        "N-Row (NA · NI · NU · NE · NO)" to listOf(20, 21, 22, 23, 24),
        "H-Row (HA · HI · FU · HE · HO)" to listOf(25, 26, 27, 28, 29),
        "M-Row (MA · MI · MU · ME · MO)" to listOf(30, 31, 32, 33, 34),
        "Y-Row (YA · YU · YO)" to listOf(35, null, 36, null, 37),
        "R-Row (RA · RI · RU · RE · RO)" to listOf(38, 39, 40, 41, 42),
        "W-Row (WA · WO)" to listOf(43, null, null, null, 44)
    )

    val groups = rowSpecs.map { (label, indices) ->
        CharacterRowGroup(
            title = label,
            slots = indices.map { idx ->
                if (idx != null && idx in items.indices) IndexedValue(idx, items[idx]) else null
            }
        )
    }.toMutableList()

    if (45 in items.indices) {
        groups.add(
            CharacterRowGroup(
                title = "Syllabic Nasal (N)",
                slots = listOf(IndexedValue(45, items[45]), null, null, null, null)
            )
        )
    }

    return groups
}

@Composable
private fun TierBadge(
    tier: MasteryTier,
    modifier: Modifier = Modifier
) {
    if (tier == MasteryTier.UNRANKED || tier.shortBadge.isBlank()) return

    Box(
        modifier = modifier
            .height(18.dp)
            .widthIn(min = 18.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(tier.color.copy(alpha = 0.22f))
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = tier.shortBadge,
            fontSize = 9.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = tier.color,
            textAlign = TextAlign.Center,
            softWrap = false,
            maxLines = 1
        )
    }
}

@Composable
fun MainMenuScreen(
    totalQuizzesTaken: Int,
    masteryMap: Map<String, CharacterStats>,
    onSelectScript: (ScriptType) -> Unit,
    onStartComprehensiveExam: () -> Unit,
    onOpenRecords: () -> Unit,
    onOpenLiveTutor: () -> Unit,
    onOpenProficiency: () -> Unit,
    onOpenConversation: () -> Unit,
    onChangeLanguage: () -> Unit
) {
    val language = LocalLearningLanguage.current
    val overall = calculateProficiency(masteryMap, language)
    val allKana = remember(language) { examCharactersFor(language) }
    val totalMastered = allKana.count { masteryMap[it.char]?.tier?.isMasteredOrAbove == true }
    val totalPeakFive = allKana.count { masteryMap[it.char]?.tier == MasteryTier.MASTERED_5 }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = language.appTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentAmber,
                    letterSpacing = 2.sp
                )
                TextButton(onClick = onOpenRecords) {
                    Text("Records ($totalQuizzesTaken)", color = AccentViolet)
                }
            }

            // Which language you're learning, tap to switch
            Row(
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(language.accent.copy(alpha = 0.14f))
                    .clickable { onChangeLanguage() }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = language.glyph,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = language.accent
                )
                Text(
                    text = "Learning ${language.label} · Change",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = language.accent
                )
            }

            Text(
                text = "Choose what to learn",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = "Unlock Mastered I in quizzes, then push to Mastered V (★5) in Exams.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        }

        item {
            val proficiencyShape = RoundedCornerShape(22.dp)
            val accent = proficiencyColor(overall.tier)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(proficiencyShape)
                    .clickable { onOpenProficiency() },
                shape = proficiencyShape,
                colors = CardDefaults.cardColors(containerColor = CardElevated),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                border = BorderStroke(1.5.dp, accent.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "My Proficiency",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "${overall.tier.label} • ${overall.masteredChars}/${overall.totalChars} mastered",
                            style = MaterialTheme.typography.bodySmall,
                            color = accent
                        )
                    }
                    ProficiencyRing(
                        fraction = overall.fraction,
                        color = accent,
                        modifier = Modifier.size(64.dp),
                        strokeWidth = 7.dp
                    ) {
                        Text(
                            text = "${overall.percent}%",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        item {
            val phrases = remember(language) { allConversationPhrases(language) }
            val phrasesKnown = phrases.count {
                (masteryMap[it.id]?.tier?.ordinal ?: 0) >= MasteryTier.FAMILIAR.ordinal
            }
            val talkShape = RoundedCornerShape(22.dp)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(talkShape)
                    .clickable { onOpenConversation() },
                shape = talkShape,
                colors = CardDefaults.cardColors(containerColor = CardElevated),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                border = BorderStroke(1.5.dp, AccentAmber.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Conversation Course",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Real phrases for real people • $phrasesKnown/${phrases.size} phrases known",
                            style = MaterialTheme.typography.bodySmall,
                            color = AccentAmber
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(AccentAmber.copy(alpha = 0.16f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "TALK",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AccentAmber,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        items(language.scripts) { script ->
            val chars = charactersFor(script)
            val masteredCount = chars.count { masteryMap[it.char]?.tier?.isMasteredOrAbove == true }
            val activeRowIdx = currentUnlockedRowIndex(script, masteryMap)
            val rows = lessonRowsFor(script)
            val activeRowName = rows[activeRowIdx].shortName
            val menuCardShape = RoundedCornerShape(20.dp)

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(menuCardShape)
                    .clickable { onSelectScript(script) },
                shape = menuCardShape,
                colors = CardDefaults.cardColors(containerColor = CardCharcoal),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                border = BorderStroke(1.dp, script.accent.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = script.label,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Lesson ${activeRowIdx + 1}/${rows.size}:$activeRowName • $masteredCount/${chars.size} ★",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (masteredCount == chars.size) AccentMint else TextMuted
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(script.accent.copy(alpha = 0.14f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = script.nativeLabel,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = script.accent,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        item {
            val examCardShape = RoundedCornerShape(22.dp)
            Spacer(modifier = Modifier.height(2.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(examCardShape)
                    .clickable { onStartComprehensiveExam() },
                shape = examCardShape,
                colors = CardDefaults.cardColors(containerColor = CardElevated),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                border = BorderStroke(1.5.dp, AccentMint.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = language.examTitle,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Unlocks ★2–★5 • $totalMastered/${allKana.size} Mastered ($totalPeakFive ★5)",
                            style = MaterialTheme.typography.bodySmall,
                            color = AccentMint
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(AccentMint.copy(alpha = 0.16f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "EXAM",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AccentMint,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        item {
            val tutorCardShape = RoundedCornerShape(22.dp)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(tutorCardShape)
                    .clickable { onOpenLiveTutor() },
                shape = tutorCardShape,
                colors = CardDefaults.cardColors(containerColor = CardElevated),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                border = BorderStroke(1.5.dp, AccentViolet.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Live AI Tutor",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Practice speaking & ask ${language.label} questions by voice",
                            style = MaterialTheme.typography.bodySmall,
                            color = AccentViolet
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(AccentViolet.copy(alpha = 0.16f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "VOICE",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AccentViolet,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ScriptHubScreen(
    script: ScriptType,
    masteryMap: Map<String, CharacterStats>,
    onBack: () -> Unit,
    onPickCharacter: (Int) -> Unit,
    onStartQuiz: (drawMode: Boolean) -> Unit,
    onOpenRecords: () -> Unit,
    onOpenTutor: () -> Unit,
    onStartTypeQuiz: () -> Unit = {},
    onStartDrawPractice: () -> Unit = {}
) {
    var showQuizPicker by remember { mutableStateOf(false) }
    val items = remember(script) { charactersFor(script) }
    val rowGroups = remember(script, items) { buildRowGroups(script, items) }
    val rows = remember(script) { lessonRowsFor(script) }
    val activeRowIdx = currentUnlockedRowIndex(script, masteryMap)
    val activeRow = rows[activeRowIdx]
    val masteredCount = items.count { masteryMap[it.char]?.tier?.isMasteredOrAbove == true }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = onBack) {
                Text("← Menu", color = AccentAmber)
            }
            Text(
                text = "${script.label} ($masteredCount/${items.size} ★)",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            TextButton(onClick = onOpenRecords) {
                Text("Logs", color = AccentViolet)
            }
        }

        val bannerShape = RoundedCornerShape(18.dp)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
                .clip(bannerShape),
            shape = bannerShape,
            colors = CardDefaults.cardColors(containerColor = CardElevated),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            border = BorderStroke(1.dp, script.accent.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Step ${activeRowIdx + 1}/${rows.size}:${activeRow.shortName}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = if (activeRowIdx == 0 && rows.size > 1) "Clear ${rows[0].shortName} to unlock ${rows[1].shortName}" else "Includes 5–10 spiral review chars",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
                Button(
                    onClick = { showQuizPicker = true },
                    colors = ButtonDefaults.buttonColors(containerColor = script.accent)
                ) {
                    Text("Start Quiz", color = Color(0xFF141118), fontWeight = FontWeight.Bold)
                }
            }
        }

        OutlinedButton(
            onClick = onOpenTutor,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.2.dp, AccentViolet.copy(alpha = 0.7f))
        ) {
            Text(
                text = "Learn ${script.label} with a tutor",
                color = AccentViolet,
                fontWeight = FontWeight.Bold
            )
        }

        if (script.usesKanaGrid) {
            OutlinedButton(
                onClick = onStartDrawPractice,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.2.dp, AccentAmber.copy(alpha = 0.7f))
            ) {
                Text(
                    text = "Draw practice (no score)",
                    color = AccentAmber,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (showQuizPicker) {
            AlertDialog(
                onDismissRequest = { showQuizPicker = false },
                containerColor = CardCharcoal,
                title = { Text("Choose a quiz", color = TextPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Text: pick the right answer.\nDraw: you see the sound (like \"${(items.getOrNull(5) ?: items.first()).romaji}\") and write the character yourself." +
                                if (script.usesKanaGrid) "\nType: you see the character and type its romaji." else "",
                            color = TextMuted
                        )
                        Button(
                            onClick = { showQuizPicker = false; onStartQuiz(false) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = script.accent)
                        ) { Text("Text quiz", color = Color(0xFF141118), fontWeight = FontWeight.Bold) }
                        OutlinedButton(
                            onClick = { showQuizPicker = false; onStartQuiz(true) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Draw quiz", color = AccentAmber, fontWeight = FontWeight.Bold) }
                        if (script.usesKanaGrid) {
                            OutlinedButton(
                                onClick = { showQuizPicker = false; onStartTypeQuiz() },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Type quiz (romaji)", color = AccentViolet, fontWeight = FontWeight.Bold) }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showQuizPicker = false }) { Text("Cancel", color = TextMuted) }
                }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                MasteryTier.FAMILIAR to "Familiar",
                MasteryTier.PROFICIENT to "Proficient",
                MasteryTier.MASTERED_1 to "Mastered I–IV",
                MasteryTier.MASTERED_5 to "Peak ★5"
            ).forEach { (tier, caption) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TierBadge(tier = tier)
                    Text(
                        text = caption,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        color = TextMuted,
                        softWrap = false,
                        maxLines = 1
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(rowGroups) { group ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (group.title.isNotEmpty()) {
                        Text(
                            text = group.title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = script.accent,
                            modifier = Modifier.padding(start = 2.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        group.slots.forEach { slot ->
                            if (slot != null) {
                                val stats = masteryMap[slot.value.char]
                                val tier = stats?.tier ?: MasteryTier.UNRANKED
                                val borderColor = when (tier) {
                                    MasteryTier.UNRANKED -> MaterialTheme.colorScheme.outline
                                    else -> tier.color.copy(alpha = 0.7f)
                                }
                                val tileBg = when {
                                    tier == MasteryTier.MASTERED_5 -> Color(0xFFFACC15).copy(alpha = 0.12f)
                                    tier.isMasteredOrAbove -> tier.color.copy(alpha = 0.08f)
                                    else -> CardCharcoal
                                }
                                val tileShape = RoundedCornerShape(14.dp)

                                Card(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.80f)
                                        .clip(tileShape)
                                        .clickable { onPickCharacter(slot.index) },
                                    shape = tileShape,
                                    colors = CardDefaults.cardColors(containerColor = tileBg),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                                    border = BorderStroke(
                                        width = if (tier.isMasteredOrAbove) 1.5.dp else 1.dp,
                                        color = borderColor
                                    )
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        TierBadge(
                                            tier = tier,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                        )

                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = slot.value.char,
                                                fontSize = 23.sp,
                                                lineHeight = 26.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimary,
                                                textAlign = TextAlign.Center
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = slot.value.romaji,
                                                fontSize = 11.sp,
                                                lineHeight = 13.sp,
                                                color = if (tier.isMasteredOrAbove) tier.color else script.accent,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            } else {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.80f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuizRecordsScreen(
    records: List<QuizRecord>,
    onBack: () -> Unit,
    onClearRecords: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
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
                text = "Quiz & Exam Logs",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            if (records.isNotEmpty()) {
                TextButton(onClick = onClearRecords) {
                    Text("Clear", color = AccentRose)
                }
            } else {
                Spacer(modifier = Modifier.width(56.dp))
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (records.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No quiz or exam attempts recorded yet!",
                    color = TextMuted
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(records, key = { it.id }) { rec ->
                    val recShape = RoundedCornerShape(16.dp)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(recShape),
                        shape = recShape,
                        colors = CardDefaults.cardColors(containerColor = CardCharcoal),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        border = BorderStroke(1.dp, rec.accent.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${rec.label} #${rec.id}",
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Score: ${rec.score} /${rec.total}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                            Text(
                                text = "${rec.accuracyPercent}%",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = rec.accent
                            )
                        }
                    }
                }
            }
        }
    }
}