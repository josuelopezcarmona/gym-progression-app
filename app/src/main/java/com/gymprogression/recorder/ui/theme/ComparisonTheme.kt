package com.gymprogression.recorder.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gymprogression.recorder.R

private val Ink = Color(0xFF1E293B)
private val Slate = Color(0xFF94A3B8)
private val Blue = Color(0xFF2563EB)
private val Green = Color(0xFF10B981)
private val Red = Color(0xFFEF4444)
private val Amber = Color(0xFFF59E0B)
private val White = Color(0xFFFFFFFF)
private val Black = Color(0xFF000000)
private val Chalk = Color(0xFFF5F5F5)

/**
 * Meanings that Material's ColorScheme has no slot for. The plain colours are for bars, lines,
 * borders and fills; the ...Text ones pass WCAG AA as small text on the screen's cards.
 */
@Immutable
data class ComparisonColors(
    val previous: Color,
    val current: Color,
    val onCurrent: Color,
    val better: Color,
    val worse: Color,
    val record: Color,
    /** For changes that are neither good nor bad, such as body weight. */
    val neutral: Color,
    val betterText: Color,
    val worseText: Color,
    val recordText: Color,
)

private val LightComparison = ComparisonColors(
    previous = Slate,
    current = Blue,
    onCurrent = White,
    better = Green,
    worse = Red,
    record = Amber,
    neutral = Color(0xFF475569),
    betterText = Color(0xFF047857),
    worseText = Color(0xFFB91C1C),
    recordText = Color(0xFFB45309),
)

private val DarkComparison = ComparisonColors(
    previous = Slate,
    current = Blue,
    onCurrent = White,
    better = Green,
    worse = Red,
    record = Amber,
    neutral = Color(0xFFD4D4D4),
    betterText = Green,
    worseText = Red,
    recordText = Amber,
)

private val LightScheme: ColorScheme = lightColorScheme(
    primary = Blue,
    onPrimary = White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Ink,
    secondary = Color(0xFF475569),
    onSecondary = White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFFB45309),
    onTertiary = White,
    error = Color(0xFFB91C1C),
    onError = White,
    background = White,
    onBackground = Ink,
    surface = White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = White,
    surfaceContainerLow = White,
    surfaceContainer = White,
    surfaceContainerHigh = White,
    surfaceContainerHighest = White,
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFFE5E7EB),
)

private val DarkScheme: ColorScheme = darkColorScheme(
    // Lighter than the period blue, which is too dark for button text on black.
    primary = Color(0xFF60A5FA),
    onPrimary = Black,
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Chalk,
    secondary = Color(0xFFD4D4D4),
    onSecondary = Black,
    secondaryContainer = Color(0xFF1E3A8A),
    onSecondaryContainer = Chalk,
    tertiary = Amber,
    onTertiary = Black,
    error = Red,
    onError = Black,
    background = Black,
    onBackground = Chalk,
    surface = Black,
    onSurface = Chalk,
    surfaceVariant = Color(0xFF262626),
    onSurfaceVariant = Color(0xFFB4B4B4),
    surfaceContainerLowest = Black,
    surfaceContainerLow = Color(0xFF141414),
    surfaceContainer = Color(0xFF141414),
    surfaceContainerHigh = Color(0xFF141414),
    surfaceContainerHighest = Color(0xFF141414),
    outline = Color(0xFF8A8A8A),
    outlineVariant = Color(0xFF2E2E2E),
)

/** Narrow and sturdy like the numbers cast into weight plates, so long values fit small cards. */
private val Barlow = FontFamily(
    Font(R.font.barlow_semi_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_semi_condensed_bold, FontWeight.Bold),
)

private fun heading(size: Int, line: Int, weight: FontWeight = FontWeight.SemiBold) = TextStyle(
    fontFamily = Barlow,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    // Equal-width digits, so numbers don't shake while they count up.
    fontFeatureSettings = "tnum",
)

private val ComparisonTypography = Typography(
    displayLarge = heading(64, 64, FontWeight.Bold),
    displayMedium = heading(52, 56, FontWeight.Bold),
    displaySmall = heading(36, 40, FontWeight.Bold),
    headlineLarge = heading(32, 36, FontWeight.Bold),
    headlineMedium = heading(28, 32),
    headlineSmall = heading(24, 28),
    titleLarge = heading(24, 28),
    titleMedium = heading(18, 24),
    titleSmall = heading(16, 20),
)

private val ComparisonShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    // Material cards use the medium shape.
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(20.dp),
)

private val LocalComparisonColors = staticCompositionLocalOf { LightComparison }

/** Whether non-essential movement should be skipped. */
val LocalReducedMotion = staticCompositionLocalOf { false }

/** Reads the colours that [ComparisonTheme] adds to Material's. */
object ComparisonTheme {
    val colors: ComparisonColors
        @Composable
        @ReadOnlyComposable
        get() = LocalComparisonColors.current
}

/** The look of the Progress tab: two period colours on plain white or black. */
@Composable
fun ComparisonTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalComparisonColors provides if (darkTheme) DarkComparison else LightComparison,
        LocalReducedMotion provides rememberReducedMotion(),
        // Text outside a card would otherwise keep the content color of the app's own theme.
        LocalContentColor provides if (darkTheme) DarkScheme.onBackground else LightScheme.onBackground,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = ComparisonTypography,
            shapes = ComparisonShapes,
            content = content,
        )
    }
}
