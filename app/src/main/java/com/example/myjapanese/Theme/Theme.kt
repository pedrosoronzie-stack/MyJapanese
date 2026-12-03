package com.example.myjapanese.Theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.ProvideTextStyle
import com.example.myjapanese.R
import com.example.myjapanese.Data.AppSettings
import com.example.myjapanese.Data.AppTheme

/** One full set of colors. Every screen reads the colors below, so switching theme recolors the app. */
private class AppPalette(
    val bg: Color,
    val card: Color,
    val cardElevated: Color,
    val amber: Color,
    val violet: Color,
    val rose: Color,
    val mint: Color,
    val indigo: Color,
    val onPrimary: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val outline: Color,
    val gradientHero: List<Color>,
    val gradientTutor: List<Color>
)

// Theme 1: deep navy + indigo
private val MidnightPalette = AppPalette(
    bg = Color(0xFF0B0B26),
    card = Color(0xFF14143A),
    cardElevated = Color(0xFF1B1B4B),
    amber = Color(0xFFFF9A5C),
    violet = Color(0xFF8B7BFF),
    rose = Color(0xFFFF6F9C),
    mint = Color(0xFF3DDC97),
    indigo = Color(0xFF6C5CE7),
    onPrimary = Color.White,
    textPrimary = Color(0xFFF4F4FF),
    textMuted = Color(0xFF9A9AC8),
    outline = Color(0xFF2E2E66),
    gradientHero = listOf(Color(0xFFFF6FA3), Color(0xFFFF9A5C)),
    gradientTutor = listOf(Color(0xFF6C5CE7), Color(0xFF3B82F6))
)

// Theme 2: slate background with bright pastel tiles
private val PopPalette = AppPalette(
    bg = Color(0xFF1E1F2E),
    card = Color(0xFF2A2B3F),
    cardElevated = Color(0xFF34364D),
    amber = Color(0xFFFFD36B),
    violet = Color(0xFFC4A1FF),
    rose = Color(0xFFFF8F8F),
    mint = Color(0xFFA5F07C),
    indigo = Color(0xFFC4A1FF),
    onPrimary = Color(0xFF1C1D2B),
    textPrimary = Color(0xFFF4F4FA),
    textMuted = Color(0xFFB8BAD6),
    outline = Color(0xFF42445F),
    gradientHero = listOf(Color(0xFFFFC95C), Color(0xFFFFE08A)),
    gradientTutor = listOf(Color(0xFFC4A1FF), Color(0xFF8DDCFF))
)

private val palette: AppPalette
    get() = if (AppSettings.theme == AppTheme.POP) PopPalette else MidnightPalette

val BgObsidian: Color get() = palette.bg
val CardCharcoal: Color get() = palette.card
val CardElevated: Color get() = palette.cardElevated
val AccentAmber: Color get() = palette.amber
val AccentViolet: Color get() = palette.violet
val AccentRose: Color get() = palette.rose
val AccentMint: Color get() = palette.mint
val AccentIndigo: Color get() = palette.indigo
val TextPrimary: Color get() = palette.textPrimary
val TextMuted: Color get() = palette.textMuted

val GradientHero: List<Color> get() = palette.gradientHero
val GradientTutor: List<Color> get() = palette.gradientTutor

/** True while the Pop Tiles theme is active (menu tiles turn into solid pastel cards). */
val isPopTheme: Boolean get() = AppSettings.theme == AppTheme.POP

/** Pastel tile colors for the Pop Tiles theme: yellow, orange, green, purple, cyan. */
val PopTileColors = listOf(
    Color(0xFFFFD36B),
    Color(0xFFFF9F6B),
    Color(0xFFA5F07C),
    Color(0xFFC4A1FF),
    Color(0xFF8DDCFF)
)

/** Dark text and icons that sit on the pastel tiles. */
val PopOnTile = Color(0xFF1C1D2B)

/** Poppins: rounder, wider and easier to read than the default font. Used by Pop Tiles. */
private val PopFontFamily = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold)
)

private fun typographyWith(family: FontFamily): Typography {
    val d = Typography()
    return Typography(
        displayLarge = d.displayLarge.copy(fontFamily = family),
        displayMedium = d.displayMedium.copy(fontFamily = family),
        displaySmall = d.displaySmall.copy(fontFamily = family),
        headlineLarge = d.headlineLarge.copy(fontFamily = family),
        headlineMedium = d.headlineMedium.copy(fontFamily = family),
        headlineSmall = d.headlineSmall.copy(fontFamily = family),
        titleLarge = d.titleLarge.copy(fontFamily = family),
        titleMedium = d.titleMedium.copy(fontFamily = family),
        titleSmall = d.titleSmall.copy(fontFamily = family),
        bodyLarge = d.bodyLarge.copy(fontFamily = family),
        bodyMedium = d.bodyMedium.copy(fontFamily = family),
        bodySmall = d.bodySmall.copy(fontFamily = family),
        labelLarge = d.labelLarge.copy(fontFamily = family),
        labelMedium = d.labelMedium.copy(fontFamily = family),
        labelSmall = d.labelSmall.copy(fontFamily = family)
    )
}

@Composable
fun MyJapaneseTheme(content: @Composable () -> Unit) {
    val p = palette
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = p.indigo,
            onPrimary = p.onPrimary,
            secondary = p.violet,
            onSecondary = p.onPrimary,
            background = p.bg,
            onBackground = p.textPrimary,
            surface = p.card,
            onSurface = p.textPrimary,
            surfaceVariant = p.cardElevated,
            onSurfaceVariant = p.textMuted,
            outline = p.outline
        ),
        typography = if (isPopTheme) typographyWith(PopFontFamily) else Typography(),
        content = {
            // Same call structure in both themes, so switching theme keeps the screen you're on
            ProvideTextStyle(
                if (isPopTheme) TextStyle(fontFamily = PopFontFamily) else TextStyle.Default,
                content = content
            )
        }
    )
}
