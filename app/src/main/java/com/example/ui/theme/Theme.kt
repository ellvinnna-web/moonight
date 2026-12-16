package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp

private val MoonightColorScheme = darkColorScheme(
    primary = MoonPurpleAccent,
    onPrimary = CreamText,
    primaryContainer = MoonPurpleContainer,
    onPrimaryContainer = CreamText,
    secondary = MoonPurpleSoft,
    onSecondary = NightDeepTop,
    secondaryContainer = NightCardElevated,
    onSecondaryContainer = CreamText,
    tertiary = SleepGreen,
    onTertiary = NightDeepTop,
    background = NightDeepTop,
    onBackground = CreamText,
    surface = NightCardSurface,
    onSurface = CreamText,
    surfaceVariant = NightCardElevated,
    onSurfaceVariant = CreamTextMuted,
    outline = NightBorder,
    outlineVariant = NightBorder,
    error = SleepRose,
    onError = NightDeepTop
)

val MoonightShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

val MoonightBackgroundBrush = Brush.verticalGradient(
    colors = listOf(NightDeepTop, NightIndigoBottom)
)

@Composable
fun MoonightTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MoonightColorScheme,
        typography = MoonightTypography,
        shapes = MoonightShapes,
        content = content
    )
}
