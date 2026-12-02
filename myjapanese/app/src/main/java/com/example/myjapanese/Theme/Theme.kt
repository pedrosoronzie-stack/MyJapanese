package com.example.myjapanese.Theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgObsidian = Color(0xFF121116)
val CardCharcoal = Color(0xFF1C1A22)
val CardElevated = Color(0xFF25222E)
val AccentAmber = Color(0xFFFFA857)
val AccentViolet = Color(0xFFA855F7)
val AccentRose = Color(0xFFFF7A85)
val AccentMint = Color(0xFF4ADE80)
val TextPrimary = Color(0xFFF4F2F8)
val TextMuted = Color(0xFF9E98AE)

val ReferenceDarkScheme = darkColorScheme(
    primary = AccentAmber,
    onPrimary = Color(0xFF1A1108),
    secondary = AccentViolet,
    onSecondary = Color.White,
    background = BgObsidian,
    onBackground = TextPrimary,
    surface = CardCharcoal,
    onSurface = TextPrimary,
    surfaceVariant = CardElevated,
    onSurfaceVariant = TextMuted,
    outline = Color(0xFF343040)
)

@Composable
fun MyJapaneseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ReferenceDarkScheme,
        content = content
    )
}