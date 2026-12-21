package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class BruckeColors(
    val englishAccent: Color,
    val englishBubble: Color,
    val englishBorder: Color,
    val englishOnBubble: Color,
    val englishButton: Color,
    val onEnglishButton: Color,
    val germanAccent: Color,
    val germanBubble: Color,
    val germanBorder: Color,
    val germanOnBubble: Color,
    val germanButton: Color,
    val onGermanButton: Color,
    val recordingActive: Color,
    val recordingContainer: Color,
    val divider: Color,
    val mutedInk: Color,
    val dockSurface: Color
)

private val LightBruckeColors = BruckeColors(
    englishAccent = EnglishTeal,
    englishBubble = EnglishBubbleLight,
    englishBorder = EnglishBubbleBorderLight,
    englishOnBubble = EnglishOnBubbleLight,
    englishButton = EnglishTeal,
    onEnglishButton = Color.White,
    germanAccent = GermanAmber,
    germanBubble = GermanBubbleLight,
    germanBorder = GermanBubbleBorderLight,
    germanOnBubble = GermanOnBubbleLight,
    germanButton = GermanAmberBright,
    onGermanButton = BalticNavy,
    recordingActive = PulseCoral,
    recordingContainer = PulseCoralContainer,
    divider = HairlineLight,
    mutedInk = InkMuted,
    dockSurface = WarmWhite
)

private val DarkBruckeColors = BruckeColors(
    englishAccent = EnglishTealBright,
    englishBubble = EnglishBubbleDark,
    englishBorder = EnglishBubbleBorderDark,
    englishOnBubble = EnglishOnBubbleDark,
    englishButton = EnglishTealBright,
    onEnglishButton = DeepSlateBg,
    germanAccent = GermanAmberBright,
    germanBubble = GermanBubbleDark,
    germanBorder = GermanBubbleBorderDark,
    germanOnBubble = GermanOnBubbleDark,
    germanButton = GermanAmberBright,
    onGermanButton = DeepSlateBg,
    recordingActive = Color(0xFFFF7A6D),
    recordingContainer = PulseCoralDarkContainer,
    divider = HairlineDark,
    mutedInk = Color(0xFF9FB3C8),
    dockSurface = DeepSlateSurface
)

val LocalBruckeColors = staticCompositionLocalOf { LightBruckeColors }

private val LightColorScheme = lightColorScheme(
    primary = BalticNavy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E6F2),
    onPrimaryContainer = BalticNavy,
    secondary = EnglishTeal,
    onSecondary = Color.White,
    secondaryContainer = EnglishBubbleLight,
    onSecondaryContainer = EnglishOnBubbleLight,
    tertiary = GermanAmber,
    onTertiary = Color.White,
    tertiaryContainer = GermanBubbleLight,
    onTertiaryContainer = GermanOnBubbleLight,
    background = AlabasterCanvas,
    onBackground = InkPrimary,
    surface = WarmWhite,
    onSurface = InkPrimary,
    surfaceVariant = WarmStone,
    onSurfaceVariant = InkSecondary,
    outline = HairlineLight,
    error = ErrorRedLight,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = Color(0xFF410002)
)

private val DarkColorScheme = darkColorScheme(
    primary = EnglishTealBright,
    onPrimary = DeepSlateBg,
    primaryContainer = BalticNavyLight,
    onPrimaryContainer = Color(0xFFE6EEF6),
    secondary = GermanAmberBright,
    onSecondary = DeepSlateBg,
    secondaryContainer = GermanBubbleDark,
    onSecondaryContainer = GermanOnBubbleDark,
    tertiary = GermanAmberBright,
    onTertiary = DeepSlateBg,
    background = DeepSlateBg,
    onBackground = Color(0xFFF0F4F8),
    surface = DeepSlateSurface,
    onSurface = Color(0xFFF0F4F8),
    surfaceVariant = DeepSlateElevated,
    onSurfaceVariant = Color(0xFFBCCCDC),
    outline = HairlineDark,
    error = ErrorRedDark,
    onError = Color(0xFF690005),
    errorContainer = ErrorContainerDark,
    onErrorContainer = Color(0xFFFFDAD6)
)

private val BruckeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BruckeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val bruckeColors = if (darkTheme) DarkBruckeColors else LightBruckeColors

    CompositionLocalProvider(LocalBruckeColors provides bruckeColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = BruckeShapes,
            content = content
        )
    }
}

object BruckeTheme {
    val colors: BruckeColors
        @Composable
        get() = LocalBruckeColors.current
}
