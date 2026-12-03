package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AccentPalette

data class OmnixThemePalette(
    val isDark: Boolean = true,
    val primaryAccent: Color = ElectricCyan,
    val secondaryAccent: Color = ElectricBlue,
    val backgroundTop: Color = DeepSpaceNavy,
    val backgroundBottom: Color = MidnightNavy,
    val surfaceCard: Color = CyberNavySurface,
    val elevatedCard: Color = ElevatedNavyCard,
    val textPrimary: Color = IceWhite,
    val textSecondary: Color = MistBlue
)

val LocalOmnixPalette = staticCompositionLocalOf { OmnixThemePalette() }

val OmnixShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun OmnixTheme(
    isDarkTheme: Boolean = true,
    accentPalette: AccentPalette = AccentPalette.CYAN_BLUE,
    content: @Composable () -> Unit
) {
    val primaryAccent = Color(accentPalette.primaryHex)
    val secondaryAccent = Color(accentPalette.secondaryHex)

    val colorScheme = if (isDarkTheme) {
        darkColorScheme(
            primary = primaryAccent,
            onPrimary = DeepSpaceNavy,
            primaryContainer = CyanTintContainer,
            onPrimaryContainer = IceWhite,
            secondary = secondaryAccent,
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
    } else {
        lightColorScheme(
            primary = secondaryAccent,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFDCEBFF),
            onPrimaryContainer = Color(0xFF0A1D3B),
            secondary = primaryAccent,
            onSecondary = Color(0xFF06162E),
            secondaryContainer = Color(0xFFE0F7FA),
            onSecondaryContainer = Color(0xFF042636),
            background = Color(0xFFF3F7FD),
            onBackground = Color(0xFF0A1629),
            surface = Color.White,
            onSurface = Color(0xFF0A1629),
            surfaceVariant = Color(0xFFE7EFFA),
            onSurfaceVariant = Color(0xFF395070),
            outline = Color(0xFFB6C9E4),
            error = CrimsonError,
            onError = Color.White
        )
    }

    val omnixPalette = if (isDarkTheme) {
        OmnixThemePalette(
            isDark = true,
            primaryAccent = primaryAccent,
            secondaryAccent = secondaryAccent
        )
    } else {
        OmnixThemePalette(
            isDark = false,
            primaryAccent = secondaryAccent,
            secondaryAccent = primaryAccent,
            backgroundTop = Color(0xFFF3F7FD),
            backgroundBottom = Color(0xFFE4ECF8),
            surfaceCard = Color.White,
            elevatedCard = Color(0xFFEBF2FC),
            textPrimary = Color(0xFF0A1629),
            textSecondary = Color(0xFF395070)
        )
    }

    CompositionLocalProvider(LocalOmnixPalette provides omnixPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OmnixTypography,
            shapes = OmnixShapes,
            content = content
        )
    }
}
