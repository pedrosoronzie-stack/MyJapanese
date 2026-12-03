package com.example.myjapanese.Screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myjapanese.Model.LearningLanguage
import com.example.myjapanese.Theme.*

/** The language the learner picked. Every screen below the picker reads it from here. */
val LocalLearningLanguage = staticCompositionLocalOf { LearningLanguage.JAPANESE }

/**
 * First screen of the app: "What do you want to learn?"
 * [lastLanguage] is the one picked last time (highlighted), and [onCancel] is set when the
 * picker was opened from the menu, so the learner can go back without changing anything.
 */
@Composable
fun LanguagePickerScreen(
    lastLanguage: LearningLanguage?,
    onPick: (LearningLanguage) -> Unit,
    onCancel: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LANGUAGE WORKBENCH",
                style = MaterialTheme.typography.labelMedium,
                color = AccentAmber,
                letterSpacing = 2.sp
            )
            if (onCancel != null) {
                TextButton(onClick = onCancel) {
                    Text("Cancel", color = AccentViolet)
                }
            }
        }

        Text(
            text = "What do you want to learn?",
            fontSize = 28.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Text(
            text = "Each language keeps its own progress, so you can switch any time from the menu.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted
        )

        Spacer(modifier = Modifier.height(4.dp))

        LearningLanguage.entries.forEach { language ->
            LanguageCard(
                language = language,
                isLast = language == lastLanguage,
                onClick = { onPick(language) }
            )
        }
    }
}

@Composable
private fun LanguageCard(
    language: LearningLanguage,
    isLast: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = if (isLast) CardElevated else CardCharcoal),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(
            width = if (isLast) 1.5.dp else 1.dp,
            color = language.accent.copy(alpha = if (isLast) 0.75f else 0.35f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(language.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = language.glyph,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = language.accent,
                    textAlign = TextAlign.Center
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = language.label,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = language.nativeName,
                        fontSize = 15.sp,
                        color = language.accent
                    )
                }
                Text(
                    text = language.pickerBlurb,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
                Text(
                    text = if (isLast) "Continue • ${language.greeting}" else language.greeting,
                    fontSize = 13.sp,
                    fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isLast) language.accent else TextMuted
                )
            }

            Text(text = "→", fontSize = 20.sp, color = language.accent)
        }
    }
}
