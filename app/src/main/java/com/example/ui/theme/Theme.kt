package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
import com.example.data.local.ThemeMode

val LocalIsSkyDarkTheme = staticCompositionLocalOf { false }

private val NexoraSkyLightColorScheme = lightColorScheme(
    primary = SoftBlueAccent,
    onPrimary = PureWhite,
    primaryContainer = SkyMistTint,
    onPrimaryContainer = DarkNavyText,
    secondary = SkyBluePrimary,
    onSecondary = DarkNavyText,
    secondaryContainer = LightSkyBlueBg,
    onSecondaryContainer = DeepSkyAction,
    tertiary = DeepSkyAction,
    onTertiary = PureWhite,
    tertiaryContainer = Color(0xFFE0F2FE),
    onTertiaryContainer = DarkNavyText,
    background = PureWhite,
    onBackground = DarkNavyText,
    surface = PureWhite,
    onSurface = DarkNavyText,
    surfaceVariant = LightSkyBlueBg,
    onSurfaceVariant = SlateGrayText,
    surfaceContainerLow = PureWhite,
    surfaceContainer = LightSkyBlueBg,
    surfaceContainerHigh = GlassWhiteStrong,
    surfaceContainerHighest = SkyMistTint,
    outline = SkyBorderTint,
    outlineVariant = CoolDivider,
    error = SkyRose,
    onError = PureWhite
)

private val NexoraSkyNightColorScheme = darkColorScheme(
    primary = SkyBluePrimary,
    onPrimary = DarkNavyText,
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = SoftBlueAccent,
    onSecondary = PureWhite,
    secondaryContainer = Color(0xFF075985),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = SkyGlowTint,
    onTertiary = DarkNavyText,
    tertiaryContainer = Color(0xFF164E63),
    onTertiaryContainer = Color(0xFFE0F2FE),
    background = NightOceanBg,
    onBackground = NightOceanOnSurface,
    surface = NightOceanSurface,
    onSurface = NightOceanOnSurface,
    surfaceVariant = NightOceanSurfaceHigh,
    onSurfaceVariant = NightOceanMuted,
    surfaceContainerLow = NightOceanSurface,
    surfaceContainer = NightOceanSurface,
    surfaceContainerHigh = NightOceanSurfaceHigh,
    surfaceContainerHighest = NightOceanSurfaceBright,
    outline = NightOceanOutline,
    outlineVariant = Color(0xFF1E3256),
    error = Color(0xFFF87171),
    onError = DarkNavyText
)

private val NexoraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun NovaIndiaTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) NexoraSkyNightColorScheme else NexoraSkyLightColorScheme

    CompositionLocalProvider(LocalIsSkyDarkTheme provides useDark) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NovaTypography,
            shapes = NexoraShapes,
            content = content
        )
    }
}
