package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val UltronDarkColorScheme = darkColorScheme(
    primary = ReactorOrange,
    onPrimary = ObsidianVoid,
    primaryContainer = ReactorContainer,
    onPrimaryContainer = ReactorAmber,
    secondary = IceCyan,
    onSecondary = ObsidianVoid,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = IceCyan,
    tertiary = SignalEmerald,
    onTertiary = ObsidianVoid,
    tertiaryContainer = SignalEmeraldContainer,
    onTertiaryContainer = SignalEmerald,
    background = ObsidianVoid,
    onBackground = InkPrimary,
    surface = DeepSpaceSurface,
    onSurface = InkPrimary,
    surfaceVariant = HudCardSurface,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = DeepSpaceSurface,
    surfaceContainer = HudCardSurface,
    surfaceContainerHigh = HudCardElevated,
    surfaceContainerHighest = HudBorderSubtle,
    outline = HudBorderSubtle,
    outlineVariant = HudGridLine,
    error = AlertCrimson,
    onError = InkPrimary,
    errorContainer = AlertContainer,
    onErrorContainer = AlertCrimson
)

val UltronShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun UltronHarmesTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = UltronDarkColorScheme,
        typography = UltronTypography,
        shapes = UltronShapes,
        content = content
    )
}
