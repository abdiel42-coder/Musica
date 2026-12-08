package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SonicaDarkColorScheme = darkColorScheme(
    primary = CoralElectric,
    onPrimary = ObsidianBg,
    primaryContainer = CoralContainer,
    onPrimaryContainer = CoralSoft,
    secondary = WarmGold,
    onSecondary = ObsidianBg,
    secondaryContainer = WarmGoldContainer,
    onSecondaryContainer = WarmGold,
    tertiary = IndigoGlow,
    onTertiary = ObsidianBg,
    tertiaryContainer = IndigoContainer,
    onTertiaryContainer = SnowText,
    background = ObsidianBg,
    onBackground = SnowText,
    surface = CharcoalSurface,
    onSurface = SnowText,
    surfaceVariant = StudioCard,
    onSurfaceVariant = MistText,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = StudioCard,
    surfaceContainerHigh = ElevatedCard,
    surfaceContainerHighest = CrispDivider,
    outline = MutedText,
    outlineVariant = CrispDivider,
)

private val SonicaLightColorScheme = lightColorScheme(
    primary = CoralLightPrimary,
    onPrimary = WarmWhiteCard,
    primaryContainer = CoralLightContainer,
    onPrimaryContainer = CoralContainer,
    secondary = GoldLightSecondary,
    onSecondary = WarmWhiteCard,
    secondaryContainer = GoldLightContainer,
    onSecondaryContainer = WarmGoldContainer,
    tertiary = IndigoLightTertiary,
    onTertiary = WarmWhiteCard,
    tertiaryContainer = IndigoLightContainer,
    onTertiaryContainer = IndigoContainer,
    background = AlabasterBg,
    onBackground = InkText,
    surface = CreamSurface,
    onSurface = InkText,
    surfaceVariant = SoftStoneCard,
    onSurfaceVariant = SlateText,
    surfaceContainerLowest = WarmWhiteCard,
    surfaceContainerLow = AlabasterBg,
    surfaceContainer = CreamSurface,
    surfaceContainerHigh = SoftStoneCard,
    surfaceContainerHighest = SoftStoneCard,
    outline = SlateText,
    outlineVariant = SoftStoneCard,
)

val SonicaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun SonicaTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) SonicaDarkColorScheme else SonicaLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SonicaTypography,
        shapes = SonicaShapes,
        content = content,
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    SonicaTheme(darkTheme = darkTheme, content = content)
}
