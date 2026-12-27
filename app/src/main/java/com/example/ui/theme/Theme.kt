package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CinovaDarkColorScheme = darkColorScheme(
    primary = CinovaGold,
    onPrimary = Color(0xFF140D00),
    primaryContainer = CinovaGoldContainer,
    onPrimaryContainer = CinovaGoldSoft,
    secondary = CinovaAmber,
    onSecondary = Color(0xFF140900),
    secondaryContainer = Color(0xFF361A00),
    onSecondaryContainer = Color(0xFFFFC285),
    tertiary = CinovaYellow,
    onTertiary = Color(0xFF1A1500),
    background = CinemaBlack,
    onBackground = TextPrimary,
    surface = CinemaCharcoal,
    onSurface = TextPrimary,
    surfaceVariant = CinemaSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = CinemaBlack,
    surfaceContainerLow = CinemaCharcoal,
    surfaceContainer = CinemaSurface,
    surfaceContainerHigh = CinemaSurfaceHigh,
    surfaceContainerHighest = CinemaSurfaceHighest,
    outline = CinemaBorder,
    outlineVariant = Color(0xFF20232E),
    error = StatusRed,
    onError = Color.White,
    errorContainer = StatusRedContainer,
    onErrorContainer = Color(0xFFFFB4B4),
)

val CinovaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun CinovaTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CinovaDarkColorScheme,
        typography = CinovaTypography,
        shapes = CinovaShapes,
        content = content
    )
}
