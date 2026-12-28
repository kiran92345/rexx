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
    val accentPrimary: Color,
    val accentListening: Color,
    val accentThinking: Color,
    val accentWarm: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val badgeSurface: Color
)

private val DarkExtended = RexxExtendedColors(
    isDark = true,
    neuSurface = RexxColors.GraphiteCard,
    neuElevated = RexxColors.CharcoalElevated,
    neuShadowDark = RexxColors.DarkShadow,
    neuShadowLight = RexxColors.DarkHighlight,
    accentPrimary = RexxColors.EmberOrange,
    accentListening = RexxColors.CrimsonRed,
    accentThinking = RexxColors.ElectricBlue,
    accentWarm = RexxColors.AmberGlow,
    textPrimary = RexxColors.DarkInk,
    textSecondary = RexxColors.DarkInkMuted,
    badgeSurface = Color(0xFF281812)
)

private val LightExtended = RexxExtendedColors(
    isDark = false,
    neuSurface = RexxColors.LightCard,
    neuElevated = RexxColors.LightSurfaceElevated,
    neuShadowDark = RexxColors.LightShadow,
    neuShadowLight = RexxColors.LightHighlight,
    accentPrimary = RexxColors.BurntOrange,
    accentListening = RexxColors.DeepCrimson,
    accentThinking = RexxColors.CobaltBlue,
    accentWarm = Color(0xFF8C3B00),
    textPrimary = RexxColors.LightInk,
    textSecondary = RexxColors.LightInkMuted,
    badgeSurface = RexxColors.WarmPeach
)

private val DarkScheme = darkColorScheme(
    primary = RexxColors.EmberOrange,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF3A1A0A),
    onPrimaryContainer = RexxColors.WarmPeach,
    secondary = RexxColors.ElectricBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF0C2340),
    onSecondaryContainer = RexxColors.SkyElectric,
    tertiary = RexxColors.AmberGlow,
    onTertiary = RexxColors.ObsidianBlack,
    background = RexxColors.ObsidianBlack,
    onBackground = RexxColors.DarkInk,
    surface = RexxColors.CarbonSurface,
    onSurface = RexxColors.DarkInk,
    surfaceVariant = RexxColors.GraphiteCard,
    onSurfaceVariant = RexxColors.DarkInkMuted,
    outline = RexxColors.DarkOutline,
    outlineVariant = RexxColors.DarkOutlineSubtle,
    error = RexxColors.ErrorDark,
    onError = Color.White
)

private val LightScheme = lightColorScheme(
    primary = RexxColors.BurntOrange,
    onPrimary = Color.White,
    primaryContainer = RexxColors.WarmPeach,
    onPrimaryContainer = Color(0xFF3B1500),
    secondary = RexxColors.CobaltBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCEEFF),
    onSecondaryContainer = Color(0xFF002D5C),
    tertiary = RexxColors.EmberBright,
    onTertiary = Color.Black,
    background = RexxColors.LightBackground,
    onBackground = RexxColors.LightInk,
    surface = RexxColors.LightCard,
    onSurface = RexxColors.LightInk,
    surfaceVariant = RexxColors.LightSurfaceElevated,
    onSurfaceVariant = RexxColors.LightInkMuted,
    outline = RexxColors.LightOutline,
    outlineVariant = RexxColors.LightOutlineSubtle,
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
