package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = LiquidChampagne,
    onPrimary = ObsidianDeep,
    primaryContainer = LiquidChampagneRich,
    onPrimaryContainer = ObsidianDeep,
    secondary = GlacierPearl,
    onSecondary = ObsidianDeep,
    secondaryContainer = FrostedGlassHighest,
    onSecondaryContainer = PearlInk,
    tertiary = SapphireVerified,
    onTertiary = ObsidianDeep,
    background = ObsidianDeep,
    onBackground = PearlInk,
    surface = MidnightCanvas,
    onSurface = PearlInk,
    surfaceVariant = SmokedGlassDark,
    onSurfaceVariant = SilverInk,
    surfaceContainerLowest = ObsidianDeep,
    surfaceContainerLow = Color(0xFF0E1320),
    surfaceContainer = SmokedGlassDark,
    surfaceContainerHigh = FrostedGlassHigh,
    surfaceContainerHighest = FrostedGlassHighest,
    outline = GlassStrokeLight,
    outlineVariant = GlassStrokeSoft,
)

private val LightColorScheme = lightColorScheme(
    primary = SatinObsidian,
    onPrimary = ChampagneIvory,
    primaryContainer = SatinBronze.copy(alpha = 0.14f),
    onPrimaryContainer = SatinBronze,
    secondary = SatinBronze,
    onSecondary = CrystalSurface,
    secondaryContainer = CrystalSurfaceHigh,
    onSecondaryContainer = ObsidianInk,
    tertiary = Color(0xFF2B6CB0),
    onTertiary = CrystalSurface,
    background = AlabasterTop,
    onBackground = ObsidianInk,
    surface = AlabasterTop,
    onSurface = ObsidianInk,
    surfaceVariant = CrystalSurfaceHigh,
    onSurfaceVariant = GraphiteInk,
    surfaceContainerLowest = CrystalSurface,
    surfaceContainerLow = Color(0xFFFAF8F5),
    surfaceContainer = CrystalSurfaceHigh,
    surfaceContainerHigh = CrystalSurfaceHighest,
    surfaceContainerHighest = Color(0xFFD6D2C9),
    outline = LightGlassEdgeSlate,
    outlineVariant = Color(0x2211141E),
)

val ClipFrameShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ClipFrameTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ClipFrameTypography,
        shapes = ClipFrameShapes,
        content = content,
    )
}
