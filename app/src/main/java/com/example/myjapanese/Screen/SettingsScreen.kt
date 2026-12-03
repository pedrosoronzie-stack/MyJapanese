package com.example.myjapanese.Screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myjapanese.BuildConfig
import com.example.myjapanese.Data.AppSettings
import com.example.myjapanese.Data.AppTheme
import com.example.myjapanese.Model.LearningLanguage
import com.example.myjapanese.Logic.FishVoicePlayer
import com.example.myjapanese.Logic.LanguageTutorClient
import com.example.myjapanese.Logic.StudyReminderScheduler
import com.example.myjapanese.Theme.AccentAmber
import com.example.myjapanese.Theme.AccentMint
import com.example.myjapanese.Theme.AccentRose
import com.example.myjapanese.Theme.AccentViolet
import com.example.myjapanese.Theme.CardCharcoal
import com.example.myjapanese.Theme.CardElevated
import com.example.myjapanese.Theme.TextMuted
import com.example.myjapanese.Theme.PopTileColors
import com.example.myjapanese.Theme.TextPrimary
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val GEMINI_KEY_URL = "https://aistudio.google.com/apikey"
private const val FISH_KEY_URL = "https://fish.audio/app/developers/get-started/"

/**
 * Settings page. Layout, top to bottom: sound & voice, tutor, reminders, progress & data,
 * theme (empty for now), about, and finally the Gemini API key box.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onChangeLanguage: (LearningLanguage) -> Unit,
    onResetProgress: () -> Unit
) {
    val language = LocalLearningLanguage.current
    val context = LocalContext.current
    var confirmResetProgress by remember { mutableStateOf(false) }
    var confirmResetSettings by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← Back", color = AccentAmber) }
            Text("Settings", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Spacer(modifier = Modifier.width(56.dp))
        }

        // ---- Language ----
        SettingsSection("Language") {
            Text(
                "Each language keeps its own progress. Switching takes you to that language's menu.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                LearningLanguage.entries.forEach { option ->
                    FilterChip(
                        selected = option == language,
                        onClick = { if (option != language) onChangeLanguage(option) },
                        label = {
                            Text(
                                text = "${option.glyph} ${option.label}",
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentAmber.copy(alpha = 0.2f),
                            selectedLabelColor = AccentAmber
                        )
                    )
                }
            }
        }

        // ---- Sound & voice ----
        SettingsSection("Sound & Voice") {
            SettingToggleRow(
                title = "Sound effects",
                subtitle = "The ding and buzz after quiz answers",
                checked = AppSettings.soundEffects,
                onChange = AppSettings::updateSoundEffects
            )
            SettingsDivider()
            SettingToggleRow(
                title = "Tutor speaks replies",
                subtitle = "Turn off to read the tutor's answers instead of hearing them",
                checked = AppSettings.tutorSpeaksReplies,
                onChange = AppSettings::updateTutorSpeaksReplies
            )
            SettingsDivider()
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Speech speed", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "${(AppSettings.speechRate * 100).roundToInt()}%",
                        color = AccentAmber,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = AppSettings.speechRate,
                    onValueChange = { AppSettings.updateSpeechRate((it * 20).roundToInt() / 20f) },
                    valueRange = 0.5f..1.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = AccentAmber,
                        activeTrackColor = AccentAmber
                    )
                )
                Text(
                    "Slower is easier to follow when you're starting out.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }

        // ---- Tutor ----
        SettingsSection("AI Tutor") {
            SettingToggleRow(
                title = "Show captions",
                subtitle = "Show what you said and the tutor's reply as text during voice chats",
                checked = AppSettings.captionsByDefault,
                onChange = AppSettings::updateCaptionsByDefault
            )
            SettingsDivider()
            Column(
                modifier = Modifier.padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Gemini model", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Text(
                    "Auto tries each model in turn if one is busy. Picking one puts it first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
                val options = listOf(AppSettings.MODEL_AUTO) + LanguageTutorClient.MODEL_OPTIONS
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    options.forEach { option ->
                        FilterChip(
                            selected = AppSettings.tutorModel == option,
                            onClick = { AppSettings.updateTutorModel(option) },
                            label = { Text(if (option == AppSettings.MODEL_AUTO) "Auto (recommended)" else option) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentAmber.copy(alpha = 0.2f),
                                selectedLabelColor = AccentAmber
                            )
                        )
                    }
                }
            }
        }

        // ---- Reminders ----
        SettingsSection("Reminders") {
            SettingToggleRow(
                title = "Study reminders",
                subtitle = "A nudge if you haven't practiced in over 24 hours",
                checked = AppSettings.studyReminders,
                onChange = { on ->
                    AppSettings.updateStudyReminders(on)
                    StudyReminderScheduler.applyReminderSetting(context)
                }
            )
        }

        // ---- Progress & data ----
        SettingsSection("Progress & Data") {
            Text(
                "Your quiz records and character mastery are saved separately for each language.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            OutlinedButton(
                onClick = { confirmResetProgress = true },
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, AccentRose.copy(alpha = 0.6f))
            ) {
                Text("Reset ${language.label} progress", color = AccentRose)
            }
            OutlinedButton(
                onClick = { confirmResetSettings = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Restore default settings", color = TextPrimary)
            }
        }

        // ---- Theme ----
        SettingsSection("Theme") {
            AppTheme.entries.forEach { option ->
                ThemeOptionCard(
                    option = option,
                    selected = AppSettings.theme == option,
                    onClick = { AppSettings.updateTheme(option) }
                )
            }
        }

        // ---- About ----
        SettingsSection("About") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Version", color = TextPrimary)
                Text(BuildConfig.VERSION_NAME, color = TextMuted)
            }
        }

        // ---- Fish Audio voice ----
        FishVoiceSection()

        // ---- Gemini API key (always last) ----
        GeminiKeySection()
    }

    if (confirmResetProgress) {
        AlertDialog(
            onDismissRequest = { confirmResetProgress = false },
            title = { Text("Reset ${language.label} progress?") },
            text = { Text("This erases your quiz records and character mastery for ${language.label}. It can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmResetProgress = false
                    onResetProgress()
                }) { Text("Reset", color = AccentRose) }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetProgress = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmResetSettings) {
        AlertDialog(
            onDismissRequest = { confirmResetSettings = false },
            title = { Text("Restore default settings?") },
            text = { Text("Your API key and your progress are not touched.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmResetSettings = false
                    AppSettings.resetPreferences()
                    StudyReminderScheduler.applyReminderSetting(context)
                }) { Text("Restore", color = AccentAmber) }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetSettings = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun FishVoiceSection() {
    val context = LocalContext.current
    val language = LocalLearningLanguage.current
    val uriHandler = LocalUriHandler.current
    val player = remember(context) { FishVoicePlayer(context) }
    DisposableEffect(player) { onDispose { player.release() } }

    var keyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<Pair<String, Color>?>(null) }

    SettingsSection("Fish Audio Voice") {
        val savedKey = AppSettings.fishApiKey
        val statusText: String
        val statusColor: Color
        when {
            AppSettings.fishReady -> { statusText = "Voice on"; statusColor = AccentMint }
            AppSettings.fishEnabled -> { statusText = "On, but needs a key and voice ID"; statusColor = AccentRose }
            else -> { statusText = "Off, using the phone voice"; statusColor = TextMuted }
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(statusColor.copy(alpha = 0.16f))
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(statusText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = statusColor)
        }

        SettingToggleRow(
            title = "Use Fish Audio voice",
            subtitle = "Speaks tutor replies, phrases and characters in your Fish voice. If it fails, the phone voice takes over.",
            checked = AppSettings.fishEnabled,
            onChange = AppSettings::updateFishEnabled
        )
        SettingsDivider()

        OutlinedTextField(
            value = AppSettings.fishVoiceId,
            onValueChange = {
                AppSettings.updateFishVoiceId(it)
                status = null
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Voice ID") },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AccentAmber,
                focusedLabelColor = AccentAmber,
                cursorColor = AccentAmber
            )
        )
        Text(
            "On fish.audio, open a voice and copy the code at the end of its link. You can paste the whole link too.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )
        if (AppSettings.fishVoiceId != AppSettings.DEFAULT_FISH_VOICE_ID) {
            TextButton(onClick = { AppSettings.updateFishVoiceId(AppSettings.DEFAULT_FISH_VOICE_ID) }) {
                Text("Use the default voice again", color = AccentViolet)
            }
        }

        SettingsDivider()

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background((if (savedKey.isNotBlank()) AccentMint else AccentRose).copy(alpha = 0.16f))
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(
                text = if (savedKey.isNotBlank()) "Key saved  •  ${maskKey(savedKey)}" else "No key set",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (savedKey.isNotBlank()) AccentMint else AccentRose
            )
        }
        Text(
            "Your Fish Audio key is stored only on this phone and sent only to Fish Audio. Their usage is billed to your own Fish account.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )

        OutlinedTextField(
            value = keyInput,
            onValueChange = {
                keyInput = it
                status = null
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(if (savedKey.isBlank()) "Paste your Fish Audio API key" else "Paste a new key to replace it") },
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                TextButton(onClick = { showKey = !showKey }) {
                    Text(if (showKey) "Hide" else "Show", color = AccentViolet, fontSize = 12.sp)
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AccentAmber,
                focusedLabelColor = AccentAmber,
                cursorColor = AccentAmber
            )
        )

        status?.let { (message, color) ->
            Text(message, style = MaterialTheme.typography.bodySmall, color = color)
        }

        Button(
            onClick = {
                AppSettings.saveFishApiKey(keyInput)
                keyInput = ""
                status = "Key saved." to AccentMint
            },
            enabled = keyInput.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = AccentAmber,
                contentColor = Color(0xFF1A1108)
            )
        ) { Text("Save key", fontWeight = FontWeight.Bold) }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    status = "Asking Fish Audio…" to TextMuted
                    player.speak(
                        text = "${language.greeting}!",
                        onPlaying = { status = "Playing. Your key and voice work." to AccentMint },
                        onFailed = { status = it to AccentRose }
                    )
                },
                enabled = savedKey.isNotBlank() && AppSettings.fishVoiceId.isNotBlank(),
                modifier = Modifier.weight(1f)
            ) { Text("Test voice", color = TextPrimary) }

            OutlinedButton(
                onClick = {
                    AppSettings.clearFishApiKey()
                    keyInput = ""
                    status = "Key removed." to TextMuted
                },
                enabled = savedKey.isNotBlank(),
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, AccentRose.copy(alpha = 0.6f))
            ) { Text("Remove key", color = AccentRose) }
        }

        TextButton(onClick = { uriHandler.openUri(FISH_KEY_URL) }) {
            Text("Get a Fish Audio key at fish.audio ↗", color = AccentViolet)
        }
    }
}

@Composable
private fun GeminiKeySection() {
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    var keyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<Pair<String, Color>?>(null) }

    SettingsSection("Gemini API Key") {
        val saved = AppSettings.geminiApiKey
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background((if (saved.isNotBlank()) AccentMint else AccentRose).copy(alpha = 0.16f))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (saved.isNotBlank()) "Key saved  •  ${maskKey(saved)}" else "No key set",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (saved.isNotBlank()) AccentMint else AccentRose
                )
            }
        }

        Text(
            "The AI tutor, voice chat and pronunciation checks need your own Gemini key. " +
                "It's stored only on this phone and sent only to Google.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )

        OutlinedTextField(
            value = keyInput,
            onValueChange = {
                keyInput = it
                status = null
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(if (saved.isBlank()) "Paste your API key" else "Paste a new key to replace it") },
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                TextButton(onClick = { showKey = !showKey }) {
                    Text(if (showKey) "Hide" else "Show", color = AccentViolet, fontSize = 12.sp)
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AccentAmber,
                focusedLabelColor = AccentAmber,
                cursorColor = AccentAmber
            )
        )

        status?.let { (message, color) ->
            Text(message, style = MaterialTheme.typography.bodySmall, color = color)
        }

        Button(
            onClick = {
                AppSettings.saveApiKey(keyInput)
                keyInput = ""
                status = "Key saved." to AccentMint
            },
            enabled = keyInput.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = AccentAmber,
                contentColor = Color(0xFF1A1108)
            )
        ) { Text("Save key", fontWeight = FontWeight.Bold) }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    val toTest = keyInput.ifBlank { saved }
                    testing = true
                    status = "Testing…" to TextMuted
                    scope.launch {
                        LanguageTutorClient.testApiKey(toTest).fold(
                            onSuccess = { status = "Key works." to AccentMint },
                            onFailure = { status = (it.message ?: "Test failed.") to AccentRose }
                        )
                        testing = false
                    }
                },
                enabled = !testing && (keyInput.isNotBlank() || saved.isNotBlank()),
                modifier = Modifier.weight(1f)
            ) { Text("Test key", color = TextPrimary) }

            OutlinedButton(
                onClick = {
                    AppSettings.clearApiKey()
                    keyInput = ""
                    status = "Key removed." to TextMuted
                },
                enabled = saved.isNotBlank(),
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, AccentRose.copy(alpha = 0.6f))
            ) { Text("Remove key", color = AccentRose) }
        }

        TextButton(onClick = { uriHandler.openUri(GEMINI_KEY_URL) }) {
            Text("Get a free key at aistudio.google.com ↗", color = AccentViolet)
        }
    }
}

private fun maskKey(key: String): String =
    if (key.length <= 8) "••••" else "${key.take(4)}••••${key.takeLast(4)}"

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = AccentAmber,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(start = 4.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardElevated),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) { content() }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = AccentAmber,
                checkedThumbColor = Color(0xFF1A1108)
            )
        )
    }
}

@Composable
private fun ThemeOptionCard(option: AppTheme, selected: Boolean, onClick: () -> Unit) {
    val swatches = when (option) {
        AppTheme.MIDNIGHT -> listOf(
            Color(0xFFFF6FA3), Color(0xFFFF9A5C), Color(0xFF8B7BFF), Color(0xFF3DDC97), Color(0xFF6C5CE7)
        )
        AppTheme.POP -> PopTileColors
    }
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardCharcoal)
            .border(if (selected) 2.dp else 1.dp, if (selected) AccentAmber else MaterialTheme.colorScheme.outline, shape)
            .clickable { onClick() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(option.label, color = TextPrimary, fontWeight = FontWeight.SemiBold)
            Text(option.blurb, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                swatches.forEach { c ->
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(c)
                    )
                }
            }
        }
        Text(
            text = if (selected) "✓ Active" else "Use",
            color = if (selected) AccentMint else AccentAmber,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
}
