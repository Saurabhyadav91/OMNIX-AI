package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val OmnixDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = DeepSpaceNavy,
    primaryContainer = CyanTintContainer,
    onPrimaryContainer = IceWhite,
    secondary = ElectricBlue,
    onSecondary = IceWhite,
    secondaryContainer = BlueTintContainer,
    onSecondaryContainer = IceWhite,
    tertiary = GlowBlueSoft,
    onTertiary = DeepSpaceNavy,
    background = DeepSpaceNavy,
    onBackground = IceWhite,
    surface = MidnightNavy,
    onSurface = IceWhite,
    surfaceVariant = ElevatedNavyCard,
    onSurfaceVariant = MistBlue,
    surfaceContainerLowest = DeepSpaceNavy,
    surfaceContainerLow = MidnightNavy,
    surfaceContainer = CyberNavySurface,
    surfaceContainerHigh = ElevatedNavyCard,
    surfaceContainerHighest = HighNavyContainer,
    outline = GlassBorderBlue,
    outlineVariant = BrightGlowBorder,
    error = CrimsonError,
    onError = IceWhite,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = IceWhite
)

val OmnixShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun OmnixTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = OmnixDarkColorScheme,
        typography = OmnixTypography,
        shapes = OmnixShapes,
        content = content
    )
}
