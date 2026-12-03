package com.example.myjapanese.Screen

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.myjapanese.Data.AppSettings
import com.example.myjapanese.Data.ConversationLesson
import com.example.myjapanese.Data.charactersFor
import com.example.myjapanese.Data.roleplayNote
import com.example.myjapanese.Logic.LanguageTutorClient
import com.example.myjapanese.Logic.LearnerReport
import com.example.myjapanese.Logic.TutorMessage
import com.example.myjapanese.Logic.RecordResult
import com.example.myjapanese.Logic.TutorEmotion
import com.example.myjapanese.Logic.VoiceRecorder
import com.example.myjapanese.Model.CharacterStats
import com.example.myjapanese.Model.KanaItem
import com.example.myjapanese.Model.MasteryTier
import com.example.myjapanese.Model.QuizRecord
import com.example.myjapanese.Model.ScriptType
import com.example.myjapanese.Theme.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "LiveTutor"

private enum class CallPhase {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

private fun cleanForSpeech(raw: String): String {
    return raw
        .replace(Regex("[*#_`~>]+"), " ")
        .replace(Regex("\\[[^]]*]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}

@Composable
fun LiveTutorScreen(
    activeScript: ScriptType?,
    focusItem: KanaItem?,
    focusTier: MasteryTier?,
    masteryMap: Map<String, CharacterStats>,
    quizRecords: List<QuizRecord>,
    onBack: () -> Unit,
    onSpeak: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    lesson: ConversationLesson? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val language = LocalLearningLanguage.current

    val history = remember { mutableStateListOf<TutorMessage>() }
    var nextId by remember { mutableLongStateOf(1L) }

    var phase by remember { mutableStateOf(CallPhase.IDLE) }
    var showCaptions by remember { mutableStateOf(AppSettings.captionsByDefault) }
    var voiceLevel by remember { mutableFloatStateOf(0f) }
    var spokenLine by remember { mutableStateOf("Getting your lesson ready...") }
    var statusText by remember { mutableStateOf("Preparing your lesson...") }
    val learnerReport = remember {
        if (lesson != null) null else LearnerReport.build(language, masteryMap, quizRecords, onlyScript = activeScript)
    }
    // When the tutor is opened from a script menu it only teaches that script
    val focusOnly = activeScript != null
    // Roleplay: the tutor plays a person in a scene built from a conversation lesson
    val scenarioNote = remember { lesson?.let { roleplayNote(it, language) } }
    var emotion by remember { mutableStateOf(TutorEmotion.NEUTRAL) }

    // Flashcard: the tutor can put one character on screen for you to answer
    var flashcard by remember { mutableStateOf<KanaItem?>(null) }
    var flashcardFlipped by remember { mutableStateOf(false) }
    val knownCharacters = remember { charactersFor(language) }

    fun applyFlashcard(raw: String) {
        val wanted = raw.trim()
        val found = if (wanted.isEmpty()) null
        else knownCharacters.firstOrNull { it.char == wanted } ?: knownCharacters.firstOrNull { it.char == wanted.take(1) }
        if (found?.char != flashcard?.char) flashcardFlipped = false
        flashcard = found
    }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
        )
    }

    val stopFlag = remember { AtomicBoolean(false) }
    var recordJob by remember { mutableStateOf<Job?>(null) }

    fun exitSession() {
        stopFlag.set(true)
        recordJob?.cancel()
        onStopSpeaking()
        onBack()
    }

    BackHandler {
        exitSession()
    }

    DisposableEffect(Unit) {
        onDispose {
            stopFlag.set(true)
            recordJob?.cancel()
            onStopSpeaking()
        }
    }

    fun speakClean(text: String) {
        val cleaned = cleanForSpeech(text)
        if (cleaned.isNotEmpty() && AppSettings.tutorSpeaksReplies) {
            onSpeak(cleaned)
        }
    }

    // Text turn: used by the "Prompt" button and the optional Google popup mic
    fun sendSpokenPrompt(userSpoken: String, hidden: Boolean = false, shownAs: String? = null) {
        val cleanedInput = userSpoken.trim()
        if (cleanedInput.isEmpty() || phase == CallPhase.THINKING) {
            phase = CallPhase.IDLE
            voiceLevel = 0f
            statusText = "No speech heard — tap orb"
            return
        }

        voiceLevel = 0f
        spokenLine = if (hidden) "Getting your lesson ready..." else "You: ${shownAs ?: cleanedInput}"
        phase = CallPhase.THINKING
        statusText = if (hidden) "Preparing your lesson..." else "Thinking..."

        val snapshot = history.toList()
        history.add(TutorMessage(id = nextId++, isUser = true, text = cleanedInput))

        val liveInstruction = "$cleanedInput (The learner is a beginner speaking English. Explain clearly in English and include ${language.label} examples with ${language.romanizationName} in 1 to 3 short sentences. Plain text only, zero asterisks or markdown.)"

        scope.launch {
            val result = LanguageTutorClient.sendTutorText(
                language = language,
                history = snapshot,
                userText = liveInstruction,
                activeScript = activeScript,
                focusItem = focusItem,
                focusTier = focusTier,
                learnerReport = learnerReport,
                focusOnly = focusOnly,
                scenarioNote = scenarioNote
            )
            result.onSuccess { voice ->
                val cleanReply = cleanForSpeech(voice.reply)
                if (cleanReply.isEmpty()) {
                    spokenLine = "Hmm, I didn't get that. Tap the orb and try again."
                    phase = CallPhase.IDLE
                    statusText = "Tap orb to speak"
                } else {
                    emotion = voice.emotion
                    applyFlashcard(voice.flashcard)
                    history.add(TutorMessage(id = nextId++, isUser = false, text = cleanReply))
                    spokenLine = cleanReply
                    phase = CallPhase.SPEAKING
                    statusText = "Speaking (tap orb to talk again)"
                    speakClean(cleanReply)
                }
            }.onFailure { err ->
                val msg = cleanForSpeech(err.message ?: "Connection hiccup. Tap orb to try again.")
                emotion = TutorEmotion.NEUTRAL
                spokenLine = msg
                phase = CallPhase.IDLE
                statusText = "Tap orb to speak"
            }
        }
    }

    // Voice turn: the recorded audio goes straight to Gemini, which transcribes AND answers
    suspend fun sendVoiceTurn(wav: ByteArray) {
        phase = CallPhase.THINKING
        statusText = "Thinking..."
        spokenLine = "Listening to what you said..."

        val snapshot = history.toList()
        val result = LanguageTutorClient.sendTutorAudio(
            language = language,
            history = snapshot,
            audioWav = wav,
            activeScript = activeScript,
            focusItem = focusItem,
            focusTier = focusTier,
            learnerReport = learnerReport,
            focusOnly = focusOnly,
            scenarioNote = scenarioNote
        )

        result.onSuccess { voice ->
            val heard = voice.heard.trim()
            val reply = cleanForSpeech(voice.reply)
            if (heard.isEmpty() || reply.isEmpty()) {
                phase = CallPhase.IDLE
                spokenLine = "I couldn't hear anything clearly. Tap the orb and try again."
                statusText = "Couldn't catch that — tap orb"
            } else {
                emotion = voice.emotion
                applyFlashcard(voice.flashcard)
                history.add(TutorMessage(id = nextId++, isUser = true, text = heard))
                history.add(TutorMessage(id = nextId++, isUser = false, text = reply))
                spokenLine = if (showCaptions) "You: $heard\n\n$reply" else reply
                phase = CallPhase.SPEAKING
                statusText = "Speaking (tap orb to talk again)"
                speakClean(reply)
            }
        }.onFailure { err ->
            Log.e(TAG, "Voice turn failed", err)
            spokenLine = cleanForSpeech(err.message ?: "Connection hiccup. Tap orb to try again.")
            phase = CallPhase.IDLE
            statusText = "Tap orb to speak"
        }
    }

    // Optional backup: Google's voice dialog (shows a popup)
    val googlePopupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val text = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull { it.isNotBlank() }
                ?.trim()
                .orEmpty()
            if (text.isNotEmpty()) {
                sendSpokenPrompt(text)
                return@rememberLauncherForActivityResult
            }
        }
        phase = CallPhase.IDLE
        statusText = "Tap orb to speak"
    }

    fun launchGooglePopup() {
        stopFlag.set(true)
        recordJob?.cancel()
        onStopSpeaking()
        phase = CallPhase.LISTENING
        statusText = "Google voice dialog..."
        val popupIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask your ${language.label} tutor...")
        }
        try {
            googlePopupLauncher.launch(popupIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Google popup failed", e)
            phase = CallPhase.IDLE
            statusText = "No Google voice app found on this device"
        }
    }

    fun startRecording() {
        onStopSpeaking()
        stopFlag.set(false)
        voiceLevel = 0f
        phase = CallPhase.LISTENING
        statusText = "Listening — speak now..."

        recordJob?.cancel()
        recordJob = scope.launch {
            val rec = try {
                VoiceRecorder.record(
                    onLevel = { voiceLevel = it },
                    onSpeechStarted = { statusText = "Hearing you — pause when done..." },
                    shouldStop = { stopFlag.get() }
                )
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e(TAG, "Recording failed", e)
                RecordResult(null, 0f, false, "Recording crashed: ${e.message}")
            }
            voiceLevel = 0f
            Log.d(TAG, "Record result: wav=${rec.wav?.size} peak=${rec.peakLevel} speech=${rec.speechDetected} error=${rec.error}")

            val wav = rec.wav
            if (wav == null) {
                phase = CallPhase.IDLE
                val peakPct = (rec.peakLevel * 100).toInt()
                statusText = rec.error
                    ?: "Mic heard nothing (peak level $peakPct) — check mic, then tap orb"
                return@launch
            }
            Log.d(TAG, "Recorded ${wav.size} bytes, sending to tutor")
            statusText = "Sending..."
            sendVoiceTurn(wav)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            startRecording()
        } else {
            statusText = "Mic permission needed to talk"
        }
    }

    fun triggerOrbTap() {
        when (phase) {
            CallPhase.THINKING -> return
            CallPhase.LISTENING -> {
                // Tap again to finish early and send what you've said so far
                stopFlag.set(true)
                statusText = "Processing..."
            }
            CallPhase.SPEAKING, CallPhase.IDLE -> {
                onStopSpeaking()
                if (hasMicPermission) {
                    startRecording()
                } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }
    }

    // The tutor speaks first: greets, proposes the next lesson from your records, asks if you're ready
    LaunchedEffect(Unit) {
        sendSpokenPrompt(
            if (lesson != null)
                "Start the roleplay now. Set the scene in one short sentence, then say your first line in ${language.label} and wait for my reply."
            else if (activeScript != null)
                "Start our ${activeScript.label} session now. Greet me, tell me in one or two short sentences what you think I should learn next in ${activeScript.label} based on my progress, and ask if I'm ready."
            else
                "Start our session now. Greet me, tell me in one or two short sentences what you think I should learn next based on my progress, and ask if I'm ready.",
            hidden = true
        )
    }

    val pulseTransition = rememberInfiniteTransition(label = "orb_pulse")
    val idlePulse by pulseTransition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_scale"
    )
    val animatedVoiceBoost by animateFloatAsState(
        targetValue = if (phase == CallPhase.LISTENING) 1f + (voiceLevel * 0.14f) else idlePulse,
        animationSpec = tween(durationMillis = 120),
        label = "voice_boost"
    )

    val orbGradient = when (phase) {
        CallPhase.IDLE -> Brush.linearGradient(listOf(AccentViolet.copy(alpha = 0.78f), AccentMint.copy(alpha = 0.78f)))
        CallPhase.LISTENING -> Brush.linearGradient(listOf(AccentMint, AccentAmber))
        CallPhase.THINKING -> Brush.linearGradient(listOf(AccentAmber, AccentViolet))
        CallPhase.SPEAKING -> when (emotion) {
            TutorEmotion.HAPPY, TutorEmotion.LAUGHING, TutorEmotion.EXCITED ->
                Brush.linearGradient(listOf(AccentMint, AccentAmber))
            TutorEmotion.PROUD -> Brush.linearGradient(listOf(AccentAmber, AccentViolet))
            TutorEmotion.DISAPPOINTED, TutorEmotion.SAD ->
                Brush.linearGradient(listOf(Color(0xFF38BDF8).copy(alpha = 0.8f), AccentViolet.copy(alpha = 0.7f)))
            TutorEmotion.SURPRISED -> Brush.linearGradient(listOf(AccentAmber, AccentRose))
            TutorEmotion.CONFUSED -> Brush.linearGradient(listOf(AccentViolet, AccentRose))
            TutorEmotion.NEUTRAL -> Brush.linearGradient(listOf(AccentViolet, AccentMint))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF100F14))
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = if (lesson != null) "ROLEPLAY" else "LIVE TUTOR",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    color = AccentViolet
                )
                Text(
                    text = focusItem?.let { "${it.char} (${it.romaji})" }
                        ?: (lesson?.title ?: activeScript?.label ?: "${language.label} Voice Session"),
                    fontSize = 14.sp,
                    color = TextMuted
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = showCaptions,
                    onClick = { showCaptions = !showCaptions },
                    label = { Text("CC", fontWeight = FontWeight.Bold) }
                )
                OutlinedButton(
                    onClick = {
                        if (hasMicPermission) launchGooglePopup()
                        else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    enabled = phase != CallPhase.THINKING,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text("Google", color = AccentMint, fontSize = 12.sp, maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = {
                        onStopSpeaking()
                        val starter = focusItem?.let {
                            "Teach me how to say and remember ${it.char} (${it.romaji}) in simple English."
                        } ?: (if (lesson != null) "Let's begin the roleplay. Say your first line." else "Teach me one useful ${language.label} phrase or character and ask me to repeat it.")
                        sendSpokenPrompt(starter)
                    },
                    enabled = phase != CallPhase.THINKING,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text("Prompt", color = AccentAmber, fontSize = 12.sp, maxLines = 1, softWrap = false)
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier
                .weight(1f, fill = true)
                .wrapContentHeight(Alignment.CenterVertically)
        ) {
            Box(
                modifier = Modifier
                    .size(if (flashcard != null) 120.dp else 180.dp)
                    .scale(if (phase == CallPhase.IDLE) 1f else animatedVoiceBoost)
                    .clip(CircleShape)
                    .background(orbGradient)
                    .clickable { triggerOrbTap() },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (flashcard != null) 106.dp else 164.dp)
                        .clip(CircleShape)
                        .background(CardCharcoal.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (phase) {
                            CallPhase.IDLE -> emotion.face
                            CallPhase.LISTENING -> "( •o• )"
                            CallPhase.THINKING -> "( •_• )"
                            CallPhase.SPEAKING -> emotion.face
                        },
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Text(
                text = statusText,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = when (phase) {
                    CallPhase.IDLE -> TextPrimary
                    CallPhase.LISTENING -> AccentMint
                    CallPhase.THINKING -> AccentAmber
                    CallPhase.SPEAKING -> AccentViolet
                },
                textAlign = TextAlign.Center
            )

            if (phase == CallPhase.LISTENING) {
                LinearProgressIndicator(
                    progress = voiceLevel,
                    modifier = Modifier.fillMaxWidth(0.6f),
                    color = AccentMint,
                    trackColor = CardCharcoal
                )
            }

            flashcard?.let { card ->
                TutorFlashcard(
                    item = card,
                    flipped = flashcardFlipped,
                    onFlip = { flashcardFlipped = !flashcardFlipped }
                )
            }

            if (showCaptions) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(CardCharcoal)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = spokenLine,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(36.dp),
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(bottom = 12.dp)
        ) {
            if (lesson == null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(AccentAmber.copy(alpha = if (phase == CallPhase.THINKING) 0.4f else 1f))
                            .clickable(enabled = phase != CallPhase.THINKING) {
                                stopFlag.set(true)
                                recordJob?.cancel()
                                onStopSpeaking()
                                val kind = activeScript?.label ?: language.examScripts.joinToString(" or ") { it.label }
                                sendSpokenPrompt(
                                    "Quiz me with a flashcard. Pick one $kind character I should practice next, put it in the flashcard field, do not say its sound, and ask me what it is.",
                                    shownAs = "Flashcard please"
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "🃏", fontSize = 26.sp)
                    }
                    Text(text = "Flashcard", fontSize = 12.sp, color = TextMuted)
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(AccentRose)
                        .clickable { exitSession() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "✕",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                Text(
                    text = "End Session",
                    fontSize = 12.sp,
                    color = TextMuted
                )
            }
        }
    }
}

/** A tap-to-flip card: the front shows the character, the back reveals its sound. */
@Composable
private fun TutorFlashcard(
    item: KanaItem,
    flipped: Boolean,
    onFlip: () -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = tween(durationMillis = 350),
        label = "flashcard_flip"
    )
    val density = LocalDensity.current.density
    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = Modifier
            .width(150.dp)
            .height(124.dp)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
            }
            .clip(shape)
            .background(CardElevated)
            .clickable { onFlip() },
        contentAlignment = Alignment.Center
    ) {
        if (rotation <= 90f) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = item.char,
                    fontSize = 58.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(text = "tap to flip", fontSize = 11.sp, color = TextMuted)
            }
        } else {
            // the back is mirrored by the card rotation, so flip it back
            Column(
                modifier = Modifier.graphicsLayer { rotationY = 180f },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = item.romaji,
                    fontSize = 38.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AccentMint
                )
                Text(text = item.hint, fontSize = 11.sp, color = TextMuted)
            }
        }
    }
}