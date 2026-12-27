package com.rexx.agent.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.rexx.agent.core.model.ThemeMode
import com.rexx.agent.core.model.VisualQualityMode

@Immutable
data class RexxExtendedColors(
    val isDark: Boolean,
    val neuSurface: Color,
    val neuElevated: Color,
    val neuShadowDark: Color,
    val neuShadowLight: Color,
    val accentNeon: Color,
    val accentEmerald: Color,
    val accentMint: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val badgeSurface: Color
)

private val DarkExtended = RexxExtendedColors(
    isDark = true,
    neuSurface = RexxColors.ForestCard,
    neuElevated = RexxColors.ForestSurfaceElevated,
    neuShadowDark = RexxColors.DarkShadow,
    neuShadowLight = RexxColors.DarkHighlight,
    accentNeon = RexxColors.NeonLime,
    accentEmerald = RexxColors.NeonEmerald,
    accentMint = RexxColors.MintGlow,
    textPrimary = RexxColors.DarkInk,
    textSecondary = RexxColors.DarkInkMuted,
    badgeSurface = Color(0xFF144834)
)

private val LightExtended = RexxExtendedColors(
    isDark = false,
    neuSurface = RexxColors.LightCard,
    neuElevated = RexxColors.LightSurfaceElevated,
    neuShadowDark = RexxColors.LightShadow,
    neuShadowLight = RexxColors.LightHighlight,
    accentNeon = RexxColors.EmeraldDeep,
    accentEmerald = RexxColors.EmeraldCore,
    accentMint = RexxColors.MintMist,
    textPrimary = RexxColors.LightInk,
    textSecondary = RexxColors.LightInkMuted,
    badgeSurface = Color(0xFFD5F0E0)
)

private val DarkScheme = darkColorScheme(
    primary = RexxColors.NeonLime,
    onPrimary = RexxColors.ForestNight,
    primaryContainer = Color(0xFF0E4A34),
    onPrimaryContainer = RexxColors.MintMist,
    secondary = RexxColors.NeonEmerald,
    onSecondary = RexxColors.ForestNight,
    secondaryContainer = Color(0xFF133E2E),
    onSecondaryContainer = RexxColors.MintGlow,
    tertiary = RexxColors.MintGlow,
    onTertiary = RexxColors.ForestDeep,
    background = RexxColors.ForestNight,
    onBackground = RexxColors.DarkInk,
    surface = RexxColors.ForestDeep,
    onSurface = RexxColors.DarkInk,
    surfaceVariant = RexxColors.ForestCard,
    onSurfaceVariant = RexxColors.DarkInkMuted,
    outline = Color(0xFF286C51),
    outlineVariant = Color(0xFF174534),
    error = RexxColors.ErrorDark,
    onError = Color(0xFF2E0B04)
)

private val LightScheme = lightColorScheme(
    primary = RexxColors.EmeraldDeep,
    onPrimary = Color.White,
    primaryContainer = RexxColors.MintMist,
    onPrimaryContainer = RexxColors.ForestDeep,
    secondary = RexxColors.EmeraldCore,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9F3E4),
    onSecondaryContainer = RexxColors.ForestDeep,
    tertiary = Color(0xFF1E7E5A),
    onTertiary = Color.White,
    background = RexxColors.LightBackground,
    onBackground = RexxColors.LightInk,
    surface = RexxColors.LightCard,
    onSurface = RexxColors.LightInk,
    surfaceVariant = Color(0xFFDCEFE4),
    onSurfaceVariant = RexxColors.LightInkMuted,
    outline = Color(0xFF5D967E),
    outlineVariant = Color(0xFFBBDAC9),
    error = RexxColors.ErrorLight,
    onError = Color.White
)

@Immutable
data class RexxMotionPreferences(
    val reduceMotion: Boolean = false,
    val qualityMode: VisualQualityMode = VisualQualityMode.AUTO,
    val lowEndFallbackActive: Boolean = false
) {
    val useRichEffects: Boolean
        get() = when (qualityMode) {
            VisualQualityMode.LITE -> false
            VisualQualityMode.FULL -> !reduceMotion
            VisualQualityMode.AUTO -> !reduceMotion && !lowEndFallbackActive
        }
}

val LocalRexxColors = staticCompositionLocalOf { DarkExtended }
val LocalRexxMotion = staticCompositionLocalOf { RexxMotionPreferences() }

@Composable
fun RexxTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    reduceMotion: Boolean = false,
    visualQualityMode: VisualQualityMode = VisualQualityMode.AUTO,
    lowEndFallbackActive: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val motion = RexxMotionPreferences(
        reduceMotion = reduceMotion,
        qualityMode = visualQualityMode,
        lowEndFallbackActive = lowEndFallbackActive
    )

    CompositionLocalProvider(
        LocalRexxColors provides if (useDark) DarkExtended else LightExtended,
        LocalRexxMotion provides motion
    ) {
        MaterialTheme(
            colorScheme = if (useDark) DarkScheme else LightScheme,
            typography = RexxTypography,
            content = content
        )
    }
}

object RexxThemeDefaults {
    val colors: RexxExtendedColors
        @Composable get() = LocalRexxColors.current

    val motion: RexxMotionPreferences
        @Composable get() = LocalRexxMotion.current
}
