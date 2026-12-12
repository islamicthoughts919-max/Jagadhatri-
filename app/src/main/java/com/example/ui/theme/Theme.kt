package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CinemaDarkColorScheme = darkColorScheme(
    primary = SaffronGold,
    onPrimary = OnSaffronGold,
    primaryContainer = SaffronGoldContainer,
    onPrimaryContainer = OnSaffronGoldContainer,
    secondary = CrimsonSilk,
    onSecondary = OnCrimsonSilk,
    secondaryContainer = CrimsonSilkContainer,
    onSecondaryContainer = OnCrimsonSilkContainer,
    tertiary = MarigoldAmber,
    onTertiary = OnSaffronGold,
    background = ObsidianBg,
    onBackground = IvoryText,
    surface = ObsidianSurface,
    onSurface = IvoryText,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = LavenderMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = CrimsonSilk,
    onError = Color.White
)

private val CinemaLightColorScheme = lightColorScheme(
    primary = DeepSaffron,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5A8),
    onPrimaryContainer = Color(0xFF2D1C00),
    secondary = DeepCrimson,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9DC),
    onSecondaryContainer = Color(0xFF40000D),
    tertiary = SaffronGold,
    background = WarmIvoryBg,
    onBackground = DeepPlumInk,
    surface = WarmIvorySurface,
    onSurface = DeepPlumInk,
    surfaceVariant = WarmIvorySurfaceHigh,
    onSurfaceVariant = WarmPlumMuted,
    outline = Color(0xFFC5B9CE),
    outlineVariant = Color(0xFFE0D6E6)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TeluguSerialsTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) CinemaDarkColorScheme else CinemaLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
