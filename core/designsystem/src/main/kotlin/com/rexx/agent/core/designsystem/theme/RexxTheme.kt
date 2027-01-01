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
    val accentSuccess: Color,
    val surfaceGlass: Color,
    val hairline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val badgeSurface: Color
)

private val DarkExtended = RexxExtendedColors(
    isDark = true,
    neuSurface = RexxColors.ObsidianCard,
    neuElevated = RexxColors.ObsidianElevated,
    neuShadowDark = RexxColors.DarkShadow,
    neuShadowLight = RexxColors.DarkHighlight,
    accentPrimary = RexxColors.PureWhite,
    accentListening = RexxColors.AuroraMint,
    accentThinking = RexxColors.AuroraOrchid,
    accentWarm = RexxColors.AuroraSky,
    accentSuccess = RexxColors.SuccessDark,
    surfaceGlass = RexxColors.ObsidianGlass,
    hairline = Color(0x17FFFFFF),
    textPrimary = RexxColors.DarkInk,
    textSecondary = RexxColors.DarkInkMuted,
    badgeSurface = Color(0xFF1A1A22)
)

private val LightExtended = RexxExtendedColors(
    isDark = false,
    neuSurface = RexxColors.LightCard,
    neuElevated = RexxColors.LightSurfaceElevated,
    neuShadowDark = RexxColors.LightShadow,
    neuShadowLight = RexxColors.LightHighlight,
    accentPrimary = RexxColors.LightInk,
    accentListening = Color(0xFF0891B2),
    accentThinking = Color(0xFF7C3AED),
    accentWarm = Color(0xFF2563EB),
    accentSuccess = RexxColors.SuccessLight,
    surfaceGlass = RexxColors.LightGlass,
    hairline = Color(0x1409090B),
    textPrimary = RexxColors.LightInk,
    textSecondary = RexxColors.LightInkMuted,
    badgeSurface = RexxColors.LightSurfaceElevated
)

private val DarkScheme = darkColorScheme(
    primary = RexxColors.PureWhite,
    onPrimary = RexxColors.PureBlack,
    primaryContainer = Color(0xFF1E2028),
    onPrimaryContainer = RexxColors.PureWhite,
    secondary = RexxColors.AuroraCyan,
    onSecondary = Color(0xFF041720),
    secondaryContainer = Color(0xFF10222C),
    onSecondaryContainer = Color(0xFFD5F4FF),
    tertiary = RexxColors.AuroraOrchid,
    onTertiary = Color(0xFF180A2B),
    background = RexxColors.ObsidianBg,
    onBackground = RexxColors.DarkInk,
    surface = RexxColors.ObsidianSurface,
    onSurface = RexxColors.DarkInk,
    surfaceVariant = RexxColors.ObsidianCard,
    onSurfaceVariant = RexxColors.DarkInkMuted,
    outline = RexxColors.DarkOutline,
    outlineVariant = RexxColors.DarkOutlineSubtle,
    error = RexxColors.ErrorDark,
    onError = Color(0xFF26060C)
)

private val LightScheme = lightColorScheme(
    primary = RexxColors.LightInk,
    onPrimary = RexxColors.PureWhite,
    primaryContainer = Color(0xFFEBECEF),
    onPrimaryContainer = RexxColors.LightInk,
    secondary = Color(0xFF0891B2),
    onSecondary = RexxColors.PureWhite,
    secondaryContainer = Color(0xFFE0F7FB),
    onSecondaryContainer = Color(0xFF06323D),
    tertiary = Color(0xFF7C3AED),
    onTertiary = RexxColors.PureWhite,
    background = RexxColors.LightBackground,
    onBackground = RexxColors.LightInk,
    surface = RexxColors.LightCard,
    onSurface = RexxColors.LightInk,
    surfaceVariant = RexxColors.LightSurfaceElevated,
    onSurfaceVariant = RexxColors.LightInkMuted,
    outline = RexxColors.LightOutline,
    outlineVariant = RexxColors.LightOutlineSubtle,
    error = RexxColors.ErrorLight,
    onError = RexxColors.PureWhite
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
