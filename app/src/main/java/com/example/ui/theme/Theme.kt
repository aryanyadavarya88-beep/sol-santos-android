package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SolSantosDarkColorScheme = darkColorScheme(
    primary = SunsetGold,
    onPrimary = ObsidianVoid,
    primaryContainer = SunsetAmber,
    onPrimaryContainer = TextPrimary,
    secondary = MoneyEmerald,
    onSecondary = ObsidianVoid,
    secondaryContainer = MoneyEmeraldDeep,
    onSecondaryContainer = TextPrimary,
    tertiary = CoastalCyan,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = AsphaltDark,
    onSurface = TextPrimary,
    surfaceVariant = AsphaltCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = AsphaltDark,
    surfaceContainer = AsphaltCard,
    surfaceContainerHigh = AsphaltElevated,
    surfaceContainerHighest = AsphaltOutline,
    outline = AsphaltOutline,
    error = SirenRed,
    onError = TextPrimary
)

private val SolSantosShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SolSantosTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SolSantosDarkColorScheme,
        typography = SolSantosTypography,
        shapes = SolSantosShapes,
        content = content
    )
}
