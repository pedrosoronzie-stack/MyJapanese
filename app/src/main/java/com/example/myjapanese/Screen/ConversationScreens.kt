package com.example.myjapanese.Screen

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.myjapanese.Data.ConversationLesson
import com.example.myjapanese.Data.Phrase
import com.example.myjapanese.Data.conversationUnitsFor
import com.example.myjapanese.Logic.LanguageTutorClient
import com.example.myjapanese.Logic.PronunciationResult
import com.example.myjapanese.Logic.SoundEffects
import com.example.myjapanese.Logic.VoiceRecorder
import com.example.myjapanese.Model.CharacterStats
import com.example.myjapanese.Model.MasteryTier
import com.example.myjapanese.Theme.*
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

private fun isKnown(masteryMap: Map<String, CharacterStats>, phrase: Phrase): Boolean =
    (masteryMap[phrase.id]?.tier?.ordinal ?: 0) >= MasteryTier.FAMILIAR.ordinal

// =====================================================================
// Course hub: list of units and lessons
// =====================================================================

@Composable
fun ConversationHubScreen(
    masteryMap: Map<String, CharacterStats>,
    onBack: () -> Unit,
    onOpenLesson: (String) -> Unit
) {
    val language = LocalLearningLanguage.current
    val units = remember(language) { conversationUnitsFor(language) }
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
                TextButton(onClick = onBack) { Text("← Menu", color = AccentAmber) }
                Text(
                    text = "Conversation Course",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.width(56.dp))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Learn real phrases you can use with people. ${language.politeNote}",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        }

        items(units) { unit ->
            val shape = RoundedCornerShape(20.dp)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = shape,
                colors = CardDefaults.cardColors(containerColor = CardCharcoal),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                border = BorderStroke(
                    1.dp,
                    (if (unit.isAvailable) AccentMint else TextMuted).copy(alpha = 0.35f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background((if (unit.isAvailable) AccentMint else TextMuted).copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${unit.number}",
                                fontWeight = FontWeight.ExtraBold,
                                color = if (unit.isAvailable) AccentMint else TextMuted
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = unit.title,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (unit.isAvailable) TextPrimary else TextMuted
                            )
                            Text(
                                text = unit.blurb,
                                fontSize = 12.sp,
                                color = TextMuted
                            )
                        }
                        Text(
                            text = unit.nativeTitle,
                            fontSize = 14.sp,
                            color = if (unit.isAvailable) AccentMint else TextMuted
                        )
                    }

                    if (!unit.isAvailable) {
                        Text(text = "Coming soon", fontSize = 12.sp, color = TextMuted)
                    } else {
                        unit.lessons.forEach { lesson ->
                            val known = lesson.phrases.count { isKnown(masteryMap, it) }
                            val total = lesson.phrases.size
                            val rowShape = RoundedCornerShape(14.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(rowShape)
                                    .background(CardElevated)
                                    .clickable { onOpenLesson(lesson.id) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = lesson.title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "$total phrases • $known/$total Familiar or better",
                                        fontSize = 11.sp,
                                        color = TextMuted
                                    )
                                }
                                ProficiencyRing(
                                    fraction = if (total == 0) 0f else known.toFloat() / total,
                                    color = AccentMint,
                                    modifier = Modifier.size(42.dp),
                                    strokeWidth = 5.dp
                                ) {
                                    Text(
                                        text = "$known/$total",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================
// One lesson: Learn / Quiz / Speak / Roleplay
// =====================================================================

private enum class LessonStage(val label: String) {
    LEARN("Learn"),
    QUIZ("Quiz"),
    SPEAK("Speak")
}

@Composable
fun ConversationLessonScreen(
    lesson: ConversationLesson,
    masteryMap: Map<String, CharacterStats>,
    onBack: () -> Unit,
    onSpeak: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onRecordPhraseAttempt: (id: String, isCorrect: Boolean, elapsedMs: Long) -> Unit,
    onSaveRecord: (label: String, accent: Color, score: Int, total: Int) -> Unit,
    onOpenRoleplay: () -> Unit
) {
    var stage by remember { mutableStateOf(LessonStage.LEARN) }
    var showRomaji by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        onDispose { onStopSpeaking() }
    }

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
            TextButton(onClick = onBack) { Text("← Course", color = AccentAmber) }
            Text(
                text = lesson.title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.width(56.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LessonStage.entries.forEach { s ->
                FilterChip(
                    selected = stage == s,
                    onClick = {
                        onStopSpeaking()
                        stage = s
                    },
                    label = { Text(s.label, fontSize = 13.sp) }
                )
            }
            FilterChip(
                selected = false,
                onClick = onOpenRoleplay,
                label = { Text("Roleplay", fontSize = 13.sp) }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        when (stage) {
            LessonStage.LEARN -> LearnStage(
                lesson = lesson,
                masteryMap = masteryMap,
                showRomaji = showRomaji,
                onShowRomajiChange = { showRomaji = it },
                onSpeak = onSpeak
            )
            LessonStage.QUIZ -> QuizStage(
                lesson = lesson,
                showRomaji = showRomaji,
                onSpeak = onSpeak,
                onRecordPhraseAttempt = onRecordPhraseAttempt,
                onSaveRecord = onSaveRecord,
                onGoSpeak = { stage = LessonStage.SPEAK }
            )
            LessonStage.SPEAK -> SpeakStage(
                lesson = lesson,
                showRomaji = showRomaji,
                onSpeak = onSpeak,
                onStopSpeaking = onStopSpeaking
            )
        }
    }
}

// ---------------------------------------------------------------------
// LEARN
// ---------------------------------------------------------------------

@Composable
private fun LearnStage(
    lesson: ConversationLesson,
    masteryMap: Map<String, CharacterStats>,
    showRomaji: Boolean,
    onShowRomajiChange: (Boolean) -> Unit,
    onSpeak: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Tap 🔊 to hear each phrase",
                    fontSize = 12.sp,
                    color = TextMuted
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = LocalLearningLanguage.current.romanizationLabel, fontSize = 12.sp, color = TextMuted)
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(checked = showRomaji, onCheckedChange = onShowRomajiChange)
                }
            }
        }

        items(lesson.phrases, key = { it.id }) { phrase ->
            val tier = masteryMap[phrase.id]?.tier ?: MasteryTier.UNRANKED
            val shape = RoundedCornerShape(18.dp)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = shape,
                colors = CardDefaults.cardColors(containerColor = CardCharcoal),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                border = BorderStroke(1.dp, tier.color.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = phrase.text,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        if (showRomaji) {
                            Text(text = phrase.romaji, fontSize = 14.sp, color = AccentAmber)
                        }
                        Text(text = phrase.english, fontSize = 15.sp, color = TextPrimary)
                        if (phrase.note.isNotBlank()) {
                            Text(
                                text = phrase.note,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = TextMuted
                            )
                        }
                        if (tier != MasteryTier.UNRANKED) {
                            Text(
                                text = tier.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = tier.color
                            )
                        }
                    }
                    TextButton(onClick = { onSpeak(phrase.text) }) {
                        Text("🔊", fontSize = 22.sp)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------
// QUIZ
// ---------------------------------------------------------------------

private data class PhraseQuestion(
    val phrase: Phrase,
    /** true = shown/heard in the language being learned, pick the English. false = shown in English, pick the phrase. */
    val askInTarget: Boolean,
    val options: List<Phrase>
)

private fun buildQuestions(lesson: ConversationLesson): List<PhraseQuestion> {
    fun optionsFor(target: Phrase): List<Phrase> =
        (lesson.phrases.filter { it.id != target.id }.shuffled().take(3) + target).shuffled()

    val first = lesson.phrases.shuffled()
    var second = lesson.phrases.shuffled()
    // don't ask the same phrase twice in a row where the rounds meet
    if (second.size > 1 && second.first().id == first.last().id) {
        second = second.drop(1) + second.first()
    }

    return first.map { PhraseQuestion(it, askInTarget = true, options = optionsFor(it)) } +
            second.map { PhraseQuestion(it, askInTarget = false, options = optionsFor(it)) }
}

@Composable
private fun QuizStage(
    lesson: ConversationLesson,
    showRomaji: Boolean,
    onSpeak: (String) -> Unit,
    onRecordPhraseAttempt: (id: String, isCorrect: Boolean, elapsedMs: Long) -> Unit,
    onSaveRecord: (label: String, accent: Color, score: Int, total: Int) -> Unit,
    onGoSpeak: () -> Unit
) {
    var questions by remember(lesson.id) { mutableStateOf(buildQuestions(lesson)) }
    var index by remember(lesson.id) { mutableIntStateOf(0) }
    var selectedId by remember(lesson.id) { mutableStateOf<String?>(null) }
    var score by remember(lesson.id) { mutableIntStateOf(0) }
    var finished by remember(lesson.id) { mutableStateOf(false) }
    var questionStartMs by remember(lesson.id) { mutableLongStateOf(System.currentTimeMillis()) }

    if (finished) {
        val percent = if (questions.isEmpty()) 0 else (score * 100) / questions.size
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
        ) {
            ProficiencyRing(
                fraction = percent / 100f,
                color = if (percent >= 70) AccentMint else AccentAmber,
                modifier = Modifier.size(180.dp),
                strokeWidth = 14.dp
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$score/${questions.size}",
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary
                    )
                    Text(text = "$percent%", fontSize = 14.sp, color = TextMuted)
                }
            }
            Text(
                text = when {
                    percent >= 90 -> "Excellent! You're ready to use these phrases."
                    percent >= 70 -> "Nice work! A bit more practice and they'll stick."
                    else -> "Good start. Review the phrases and try again."
                },
                fontSize = 15.sp,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = {
                    questions = buildQuestions(lesson)
                    index = 0
                    selectedId = null
                    score = 0
                    finished = false
                    questionStartMs = System.currentTimeMillis()
                },
                colors = ButtonDefaults.buttonColors(containerColor = AccentMint)
            ) {
                Text("Try again", color = Color(0xFF141118), fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = onGoSpeak) {
                Text("Practice saying them", color = AccentViolet)
            }
        }
        return
    }

    val question = questions[index]

    // Questions in the language being learned are read out loud automatically
    LaunchedEffect(index, questions) {
        questionStartMs = System.currentTimeMillis()
        if (question.askInTarget) onSpeak(question.phrase.text)
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Question ${index + 1} of ${questions.size}",
            fontSize = 12.sp,
            color = TextMuted
        )
        LinearProgressIndicator(
            progress = index.toFloat() / questions.size,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
            color = AccentMint,
            trackColor = Color.White.copy(alpha = 0.08f)
        )

        val promptShape = RoundedCornerShape(20.dp)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = promptShape,
            colors = CardDefaults.cardColors(containerColor = CardElevated),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (question.askInTarget) {
                    Text(text = "What does this mean?", fontSize = 12.sp, color = TextMuted)
                    Text(
                        text = question.phrase.text,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    if (showRomaji) {
                        Text(text = question.phrase.romaji, fontSize = 14.sp, color = AccentAmber)
                    }
                    TextButton(onClick = { onSpeak(question.phrase.text) }) {
                        Text("🔊 Hear again", color = AccentViolet)
                    }
                } else {
                    Text(text = "How do you say this in ${LocalLearningLanguage.current.label}?", fontSize = 12.sp, color = TextMuted)
                    Text(
                        text = question.phrase.english,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        question.options.forEach { option ->
            val isCorrectOption = option.id == question.phrase.id
            val answered = selectedId != null
            val bg: Color
            val border: Color
            when {
                answered && isCorrectOption -> {
                    bg = AccentMint.copy(alpha = 0.18f); border = AccentMint
                }
                answered && option.id == selectedId -> {
                    bg = AccentRose.copy(alpha = 0.18f); border = AccentRose
                }
                else -> {
                    bg = CardCharcoal; border = Color.White.copy(alpha = 0.10f)
                }
            }
            val optionShape = RoundedCornerShape(16.dp)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(optionShape)
                    .clickable(enabled = !answered) {
                        val elapsed = (System.currentTimeMillis() - questionStartMs).coerceAtLeast(150L)
                        selectedId = option.id
                        if (isCorrectOption) {
                            score++
                            SoundEffects.playCorrect()
                        } else {
                            SoundEffects.playWrong()
                        }
                        onRecordPhraseAttempt(question.phrase.id, isCorrectOption, elapsed)
                    },
                shape = optionShape,
                colors = CardDefaults.cardColors(containerColor = bg),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                border = BorderStroke(1.5.dp, border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    if (question.askInTarget) {
                        Text(text = option.english, fontSize = 16.sp, color = TextPrimary)
                    } else {
                        Text(
                            text = option.text,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        if (showRomaji) {
                            Text(text = option.romaji, fontSize = 12.sp, color = AccentAmber)
                        }
                    }
                }
            }
        }

        if (selectedId != null) {
            Button(
                onClick = {
                    if (index + 1 >= questions.size) {
                        finished = true
                        onSaveRecord("Conversation • ${lesson.title}", AccentMint, score, questions.size)
                    } else {
                        index++
                        selectedId = null
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = AccentMint)
            ) {
                Text(
                    text = if (index + 1 >= questions.size) "Finish" else "Next",
                    color = Color(0xFF141118),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// ---------------------------------------------------------------------
// SPEAK
// ---------------------------------------------------------------------

@Composable
private fun SpeakStage(
    lesson: ConversationLesson,
    showRomaji: Boolean,
    onSpeak: (String) -> Unit,
    onStopSpeaking: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val language = LocalLearningLanguage.current

    var phraseIdx by remember(lesson.id) { mutableIntStateOf(0) }
    var recording by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var level by remember { mutableFloatStateOf(0f) }
    var message by remember { mutableStateOf("Tap the mic, then say the phrase") }
    var result by remember { mutableStateOf<PronunciationResult?>(null) }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
        )
    }
    val stopFlag = remember { AtomicBoolean(false) }
    val phrase = lesson.phrases[phraseIdx]
    val busy = recording || checking

    fun startRecording() {
        onStopSpeaking()
        result = null
        stopFlag.set(false)
        recording = true
        message = "Listening... say it now"
        val target = phrase

        scope.launch {
            val rec = VoiceRecorder.record(
                onLevel = { level = it },
                onSpeechStarted = { message = "Got it. Pause when you're done" },
                shouldStop = { stopFlag.get() }
            )
            recording = false
            level = 0f

            val wav = rec.wav
            if (wav == null) {
                message = rec.error ?: "I didn't hear anything. Tap the mic and try again."
                return@launch
            }

            checking = true
            message = "Checking your pronunciation..."
            val check = LanguageTutorClient.sendPronunciationCheck(
                language = language,
                audioWav = wav,
                phrase = target.text,
                romaji = target.romaji,
                english = target.english
            )
            checking = false
            check.onSuccess { r ->
                result = r
                message = "Tap the mic to try again"
                if (r.score >= 70) SoundEffects.playCorrect()
                else if (r.score < 50) SoundEffects.playWrong()
            }.onFailure { err ->
                message = err.message ?: "Couldn't check that. Try again."
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) startRecording() else message = "Mic permission is needed to practice speaking"
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Phrase ${phraseIdx + 1} of ${lesson.phrases.size}",
            fontSize = 12.sp,
            color = TextMuted
        )

        val cardShape = RoundedCornerShape(20.dp)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
            colors = CardDefaults.cardColors(containerColor = CardElevated),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = phrase.text,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                if (showRomaji) {
                    Text(text = phrase.romaji, fontSize = 15.sp, color = AccentAmber)
                }
                Text(text = phrase.english, fontSize = 15.sp, color = TextPrimary)
                TextButton(onClick = { onSpeak(phrase.text) }, enabled = !busy) {
                    Text("🔊 Hear it", color = AccentViolet)
                }
            }
        }

        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(if (recording) AccentRose else AccentViolet)
                .clickable(enabled = !checking) {
                    when {
                        recording -> stopFlag.set(true)
                        hasMicPermission -> startRecording()
                        else -> micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (recording) "■" else "🎤",
                fontSize = 34.sp,
                color = Color.White
            )
        }

        if (recording) {
            LinearProgressIndicator(
                progress = level,
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = AccentMint,
                trackColor = Color.White.copy(alpha = 0.08f)
            )
        }

        Text(
            text = message,
            fontSize = 14.sp,
            color = if (busy) AccentAmber else TextMuted,
            textAlign = TextAlign.Center
        )

        result?.let { r ->
            val ringColor = when {
                r.score >= 70 -> AccentMint
                r.score >= 50 -> AccentAmber
                else -> AccentRose
            }
            val resultShape = RoundedCornerShape(18.dp)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = resultShape,
                colors = CardDefaults.cardColors(containerColor = CardCharcoal),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                border = BorderStroke(1.dp, ringColor.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ProficiencyRing(
                        fraction = r.score / 100f,
                        color = ringColor,
                        modifier = Modifier.size(64.dp),
                        strokeWidth = 7.dp
                    ) {
                        Text(
                            text = "${r.score}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextPrimary
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (r.heard.isNotBlank()) {
                            Text(text = "I heard: ${r.heard}", fontSize = 12.sp, color = TextMuted)
                        }
                        Text(text = r.feedback, fontSize = 14.sp, color = TextPrimary)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(
                onClick = {
                    phraseIdx = (phraseIdx - 1 + lesson.phrases.size) % lesson.phrases.size
                    result = null
                    message = "Tap the mic, then say the phrase"
                },
                enabled = !busy
            ) { Text("← Previous", color = AccentAmber) }
            TextButton(
                onClick = {
                    phraseIdx = (phraseIdx + 1) % lesson.phrases.size
                    result = null
                    message = "Tap the mic, then say the phrase"
                },
                enabled = !busy
            ) { Text("Next →", color = AccentAmber) }
        }
    }
}