package com.rexx.agent.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * REXX Flagship Living-AI Palette (Gemini Live / Apple Intelligence aesthetic):
 * - Dark ("True Obsidian"): pure OLED black canvas with frosted charcoal elevation,
 *   crisp monochrome white chrome, whisper-thin hairlines.
 * - Light ("Pure Alabaster"): bright studio white canvas with soft slate surfaces and
 *   deep charcoal ink.
 * - Iridescent color lives inside the living liquid-light voice orb and its subtle
 *   optical aura on Home — keeping text, chrome, and navigation calm and timeless.
 */
object RexxColors {
    // Monochrome Brand Chrome
    val PureBlack = Color(0xFF000000)
    val PureWhite = Color(0xFFFFFFFF)

    // Iridescent Liquid-Light Voice Spectrum (orb & optical aura)
    val AuroraSapphire = Color(0xFF4F7CFF)
    val AuroraCyan = Color(0xFF38BDF8)
    val AuroraMint = Color(0xFF22D3EE)
    val AuroraViolet = Color(0xFF8B5CF6)
    val AuroraOrchid = Color(0xFFC084FC)
    val AuroraMagenta = Color(0xFFEC4899)
    val AuroraSky = Color(0xFF7DD3FC)
    val AuroraEmerald = Color(0xFF34D399)
    val AuroraTeal = Color(0xFF2DD4BF)
    val AuroraRose = Color(0xFFFB7185)
    val AuroraCrimson = Color(0xFFF43F5E)

    // Semantic UI Accents (restrained, high contrast)
    val AccentDarkPrimary = Color(0xFFFFFFFF)
    val AccentLightPrimary = Color(0xFF0A0A0D)
    val SuccessDark = Color(0xFF34D399)
    val SuccessLight = Color(0xFF059669)
    val ErrorDark = Color(0xFFFB7185)
    val ErrorLight = Color(0xFFE11D48)

    // Dark theme — True Obsidian surfaces
    val ObsidianBg = Color(0xFF030305)
    val ObsidianSurface = Color(0xFF0C0C10)
    val ObsidianCard = Color(0xFF131318)
    val ObsidianGlass = Color(0xB814141A)
    val ObsidianElevated = Color(0xFF1C1C23)
    val DarkShadow = Color(0xFF000000)
    val DarkHighlight = Color(0xFF2A2A34)
    val DarkOutline = Color(0xFF272730)
    val DarkOutlineSubtle = Color(0xFF1A1A22)

    // Light theme — Pure Alabaster surfaces
    val LightBackground = Color(0xFFFAFAFC)
    val LightCard = Color(0xFFFFFFFF)
    val LightGlass = Color(0xDCFFFFFF)
    val LightSurfaceElevated = Color(0xFFF1F2F6)
    val LightShadow = Color(0xFFDDE0E8)
    val LightHighlight = Color(0xFFFFFFFF)
    val LightOutline = Color(0xFFE2E4EC)
    val LightOutlineSubtle = Color(0xFFECEDF2)

    // High-contrast ink colors (WCAG AA+)
    val DarkInk = Color(0xFFF8F9FA)
    val DarkInkMuted = Color(0xFF9CA3AF)
    val LightInk = Color(0xFF09090B)
    val LightInkMuted = Color(0xFF6B7280)
}
