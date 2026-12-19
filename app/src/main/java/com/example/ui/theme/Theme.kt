package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = KudosBlack,
    onPrimary = Color.White,
    primaryContainer = KudosYellowContainer,
    onPrimaryContainer = OnKudosYellowContainer,
    secondary = SignalGreen,
    onSecondary = Color.White,
    secondaryContainer = SignalGreenContainer,
    onSecondaryContainer = Color(0xFF052E16),
    tertiary = DispatchBlue,
    onTertiary = Color.White,
    tertiaryContainer = DispatchBlueContainer,
    onTertiaryContainer = Color(0xFF1E3A8A),
    error = AlertRed,
    onError = Color.White,
    errorContainer = AlertRedContainer,
    onErrorContainer = Color(0xFF7F1D1D),
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = KudosYellow,
    onPrimary = KudosBlack,
    primaryContainer = KudosYellowTintDark,
    onPrimaryContainer = KudosYellow,
    secondary = Color(0xFF4ADE80),
    onSecondary = Color(0xFF052E16),
    secondaryContainer = SignalGreenDarkContainer,
    onSecondaryContainer = SignalGreenContainer,
    tertiary = Color(0xFF60A5FA),
    onTertiary = Color(0xFF1E3A8A),
    tertiaryContainer = DispatchBlueDarkContainer,
    onTertiaryContainer = DispatchBlueContainer,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = AlertRedDarkContainer,
    onErrorContainer = AlertRedContainer,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

/**
 * Apple-inspired consistent 18–22dp card & sheet rounding system.
 */
val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun DriveDispatchTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
