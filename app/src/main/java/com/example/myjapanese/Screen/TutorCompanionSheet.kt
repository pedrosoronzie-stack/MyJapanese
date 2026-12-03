package com.example.myjapanese.Screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myjapanese.Logic.LanguageTutorClient
import com.example.myjapanese.Logic.TutorMessage
import com.example.myjapanese.Model.KanaItem
import com.example.myjapanese.Model.MasteryTier
import com.example.myjapanese.Model.ScriptType
import com.example.myjapanese.Theme.*
import kotlinx.coroutines.launch

private enum class LiveTutorState {
    IDLE,
    THINKING,
    SPEAKING
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutorCompanionSheet(
    activeScript: ScriptType?,
    focusItem: KanaItem?,
    focusTier: MasteryTier?,
    onDismiss: () -> Unit,
    onSpeak: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val language = LocalLearningLanguage.current
    val messages = remember {
        mutableStateListOf(
            TutorMessage(
                id = 1L,
                isUser = false,
                text = if (focusItem != null) {
                    "Live tutor ready! We're focusing on ${focusItem.char} (${focusItem.romaji}). Hit a live prompt or type your line."
                } else {
                    "Live tutor ready! Pick a live prompt or type what you wanna practice out loud."
                }
            )
        )
    }
    var inputText by remember { mutableStateOf("") }
    var liveState by remember { mutableStateOf(LiveTutorState.IDLE) }
    var isLiveActive by remember { mutableStateOf(true) }
    var autoSpeakReplies by remember { mutableStateOf(true) }
    var nextMsgId by remember { mutableLongStateOf(2L) }

    val isBusy = liveState == LiveTutorState.THINKING

    fun sendLiveTurn(rawPrompt: String, spokenStyle: Boolean = true) {
        val cleaned = rawPrompt.trim()
        if (cleaned.isEmpty() || isBusy) return

        val promptWithStyle = if (spokenStyle) {
            "$cleaned (Keep it conversational, natural, and easy to follow out loud—avoid long markdown blocks.)"
        } else {
            cleaned
        }

        val snapshotHistory = messages.toList()
        messages.add(TutorMessage(id = nextMsgId++, isUser = true, text = cleaned))
        inputText = ""
        liveState = LiveTutorState.THINKING

        scope.launch {
            val result = LanguageTutorClient.sendTutorMessage(
                language = language,
                history = snapshotHistory,
                userPrompt = promptWithStyle,
                activeScript = activeScript,
                focusItem = focusItem,
                focusTier = focusTier
            )
            result.onSuccess { reply ->
                messages.add(TutorMessage(id = nextMsgId++, isUser = false, text = reply))
                if (autoSpeakReplies) {
                    liveState = LiveTutorState.SPEAKING
                    onSpeak(reply)
                } else {
                    liveState = LiveTutorState.IDLE
                }
            }.onFailure { err ->
                liveState = LiveTutorState.IDLE
                messages.add(
                    TutorMessage(
                        id = nextMsgId++,
                        isUser = false,
                        text = err.message ?: "Couldn't connect to live tutor. Check internet or API key."
                    )
                )
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = CardCharcoal,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp, max = 580.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live AI Tutor",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = AccentViolet
                    )
                    val statusLabel = when {
                        !isLiveActive -> "Session Paused"
                        liveState == LiveTutorState.THINKING -> "Listening & thinking..."
                        liveState == LiveTutorState.SPEAKING -> "Tutor speaking..."
                        else -> "Live • ${focusItem?.let { "${it.char} (${it.romaji})" } ?: (activeScript?.label ?: language.label)}"
                    }
                    Text(
                        text = statusLabel,
                        fontSize = 12.sp,
                        color = when (liveState) {
                            LiveTutorState.THINKING -> AccentAmber
                            LiveTutorState.SPEAKING -> AccentMint
                            LiveTutorState.IDLE -> TextMuted
                        }
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = {
                            autoSpeakReplies = !autoSpeakReplies
                            if (!autoSpeakReplies && liveState == LiveTutorState.SPEAKING) {
                                liveState = LiveTutorState.IDLE
                            }
                        }
                    ) {
                        Text(
                            text = if (autoSpeakReplies) "🔊 Auto" else "🔇 Muted",
                            fontSize = 12.sp,
                            color = if (autoSpeakReplies) AccentMint else TextMuted
                        )
                    }

                    Button(
                        onClick = { isLiveActive = !isLiveActive },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLiveActive) AccentRose.copy(alpha = 0.25f) else AccentMint.copy(alpha = 0.25f)
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isLiveActive) "Pause" else "Resume",
                            fontSize = 12.sp,
                            color = if (isLiveActive) AccentRose else AccentMint,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val drillPrompt = focusItem?.let {
                    "Walk me through how to say and write ${it.char} (${it.romaji}) like we're talking in real time, then ask me one quick check question."
                } ?: "Start a fast back-and-forth ${language.label} character quiz with me—ask me one character at a time."

                AssistChip(
                    onClick = {
                        isLiveActive = true
                        sendLiveTurn(drillPrompt)
                    },
                    enabled = !isBusy,
                    label = { Text(if (focusItem != null) "Live Walkthrough" else "Live Quiz", fontSize = 12.sp) }
                )

                AssistChip(
                    onClick = {
                        isLiveActive = true
                        sendLiveTurn("Give me a quick pronunciation & sound-alike tip I should watch out for.")
                    },
                    enabled = !isBusy,
                    label = { Text("Sound Tip", fontSize = 12.sp) }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val bubbleBg = if (msg.isUser) AccentViolet.copy(alpha = 0.24f) else CardElevated
                    val align = if (msg.isUser) Alignment.CenterEnd else Alignment.CenterStart

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 315.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(bubbleBg)
                                .padding(12.dp),
                            contentAlignment = align
                        ) {
                            Text(
                                text = msg.text,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                        }
                        if (!msg.isUser) {
                            TextButton(
                                onClick = {
                                    liveState = LiveTutorState.SPEAKING
                                    onSpeak(msg.text)
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("🔊 Speak", fontSize = 11.sp, color = AccentAmber)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Say something to the live tutor...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                Button(
                    onClick = {
                        isLiveActive = true
                        sendLiveTurn(inputText)
                    },
                    enabled = inputText.isNotBlank() && !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet)
                ) {
                    Text("Talk", color = Color(0xFF141118), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}