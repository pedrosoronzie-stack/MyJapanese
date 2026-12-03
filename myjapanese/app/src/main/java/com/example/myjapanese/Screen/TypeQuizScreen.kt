package com.example.myjapanese.Screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myjapanese.Data.charactersFor
import com.example.myjapanese.Logic.SoundEffects
import com.example.myjapanese.Logic.acceptedRomaji
import com.example.myjapanese.Logic.normalizeTypedAnswer
import com.example.myjapanese.Model.MasteryTier
import com.example.myjapanese.Model.ScriptType
import com.example.myjapanese.Theme.*
import kotlinx.coroutines.delay

private enum class TypePhase { ASKING, RIGHT, WRONG }

private const val RIGHT_PAUSE_MS = 900L
private const val WRONG_PAUSE_MS = 2200L

/**
 * Type quiz: you see a hiragana / katakana character and type its romaji. There is no Next button:
 * a correct answer is accepted the moment it matches, a short pause shows right / wrong, then the next one appears.
 * Covers every character of the script, in random order.
 */
@Composable
fun TypeQuizScreen(
    script: ScriptType,
    onBack: () -> Unit,
    onRecordCharAttempt: (char: String, isCorrect: Boolean, elapsedMs: Long) -> MasteryTier?,
    onSaveRecord: (label: String, accent: Color, score: Int, total: Int) -> Unit
) {
    val accent = script.accent
    var roundSeed by remember(script) { mutableIntStateOf(0) }
    val questions = remember(script, roundSeed) { charactersFor(script).shuffled() }
    val total = questions.size

    var qIndex by remember(script, roundSeed) { mutableIntStateOf(0) }
    var score by remember(script, roundSeed) { mutableIntStateOf(0) }
    var phase by remember(script, roundSeed) { mutableStateOf(TypePhase.ASKING) }
    var input by remember(script, roundSeed) { mutableStateOf("") }
    var shownAt by remember(script, roundSeed) { mutableLongStateOf(System.currentTimeMillis()) }
    var finished by remember(script, roundSeed) { mutableStateOf(false) }
    var recordSaved by remember(script, roundSeed) { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    fun submit(text: String, forceWrong: Boolean = false) {
        if (phase != TypePhase.ASKING || qIndex >= total) return
        val item = questions[qIndex]
        val ok = !forceWrong && normalizeTypedAnswer(text) in acceptedRomaji(item.romaji)
        val elapsed = System.currentTimeMillis() - shownAt
        phase = if (ok) TypePhase.RIGHT else TypePhase.WRONG
        if (ok) {
            score++
            SoundEffects.playCorrect()
        } else {
            SoundEffects.playWrong()
        }
        onRecordCharAttempt(item.char, ok, elapsed)
    }

    // No Next button: after the pause the quiz moves on by itself.
    LaunchedEffect(phase, qIndex, roundSeed) {
        if (phase == TypePhase.ASKING) {
            try { focusRequester.requestFocus() } catch (_: Exception) { }
        } else {
            delay(if (phase == TypePhase.RIGHT) RIGHT_PAUSE_MS else WRONG_PAUSE_MS)
            if (qIndex + 1 >= total) {
                finished = true
            } else {
                qIndex++
                input = ""
                phase = TypePhase.ASKING
                shownAt = System.currentTimeMillis()
            }
        }
    }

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
            Text("${script.label} • Type", fontWeight = FontWeight.Bold, color = TextPrimary)
            Text("Score: $score", fontWeight = FontWeight.SemiBold, color = accent)
        }

        LinearProgressIndicator(
            progress = { if (total == 0) 0f else if (finished) 1f else (qIndex + if (phase != TypePhase.ASKING) 1 else 0).toFloat() / total },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(99.dp)),
            color = accent,
            trackColor = CardElevated
        )
        Spacer(modifier = Modifier.height(14.dp))

        if (total == 0) {
            Text("No questions available yet.", color = TextMuted)
            return@Column
        }

        if (finished) {
            LaunchedEffect(roundSeed) {
                if (!recordSaved) {
                    onSaveRecord("${script.label} Type", accent, score, total)
                    recordSaved = true
                }
            }
            val pct = (score * 100) / total
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = CardCharcoal),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Type Quiz Complete!", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Text("$score / $total ($pct%)", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = accent)
                    }
                }
                Button(
                    onClick = { roundSeed++ },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = accent)
                ) { Text("Try again", color = Color(0xFF141118), fontWeight = FontWeight.Bold) }
                OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                    Text("Back", color = AccentAmber)
                }
            }
            return@Column
        }

        val item = questions[qIndex]
        val stateColor = when (phase) {
            TypePhase.ASKING -> accent
            TypePhase.RIGHT -> AccentMint
            TypePhase.WRONG -> AccentRose
        }

        Text("Question ${qIndex + 1} of $total", fontSize = 12.sp, color = TextMuted)
        Text("Type the romaji", fontSize = 14.sp, color = TextMuted)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = item.char,
            fontSize = 120.sp,
            fontWeight = FontWeight.Bold,
            color = stateColor,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = input,
            onValueChange = { new ->
                if (phase != TypePhase.ASKING) return@OutlinedTextField
                input = new.take(8)
                // A correct answer is accepted as soon as it matches; wrong ones wait for the keyboard's Done key.
                if (normalizeTypedAnswer(new) in acceptedRomaji(item.romaji)) submit(new)
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
            readOnly = phase != TypePhase.ASKING,
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 24.sp, textAlign = TextAlign.Center, color = TextPrimary),
            placeholder = {
                Text("romaji", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = TextMuted)
            },
            keyboardOptions = KeyboardOptions(
                capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { if (input.isNotBlank()) submit(input) }),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = stateColor,
                unfocusedBorderColor = stateColor,
                cursorColor = stateColor
            )
        )

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = when (phase) {
                TypePhase.ASKING -> "Matches instantly. Press Done on the keyboard to submit."
                TypePhase.RIGHT -> "Correct!"
                TypePhase.WRONG -> "Not quite. The answer is ${item.romaji}"
            },
            fontSize = if (phase == TypePhase.ASKING) 12.sp else 18.sp,
            fontWeight = if (phase == TypePhase.ASKING) FontWeight.Normal else FontWeight.Bold,
            color = if (phase == TypePhase.ASKING) TextMuted else stateColor,
            textAlign = TextAlign.Center
        )

        if (phase == TypePhase.ASKING) {
            TextButton(onClick = { submit("", forceWrong = true) }) {
                Text("I don't know", color = TextMuted)
            }
        }
    }
}
