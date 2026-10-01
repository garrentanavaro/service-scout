package com.servicescout.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * ServiceScout design tokens ("Coolant + Marigold").
 * Source of truth: CLAUDE_CODE_UI_HANDOFF.md §3.1. Light mode only.
 */
object AppColors {
    // Neutrals
    val Canvas = Color(0xFFF1F3F1)
    val CanvasTop = Color(0xFFF7F8F6)
    val Surface = Color(0xFFFFFFFF)
    /** Text/icons on dark spheres and the glossy sphere rim. */
    val White = Color(0xFFFFFFFF)
    val SurfaceSunken = Color(0xFFE7EBE9)
    val SurfaceTrack = Color(0xFFDAE0DE)
    val InkPrimary = Color(0xFF141C1B)
    val InkSecondary = Color(0xFF6E7B79)
    val InkTertiary = Color(0xFFABB5B3)
    val Hairline = Color(0xFFE4E8E6)

    // Brand / action
    val Primary = Color(0xFF0E5E63)
    val PrimaryPressed = Color(0xFF0A4A4E)
    val PrimarySoft = Color(0xFFD7EBEA)
    val OnPrimary = Color(0xFFFFFFFF)
    val HeroInk = Color(0xFF1D2B2A)
    val OnHeroInk = Color(0xFFFFFFFF)

    // Accents
    val Accent = Color(0xFFF4A51C)
    val AccentSoft = Color(0xFFFDF1DC)
    val AccentInk = Color(0xFF5A3A06)
    val Heat = Color(0xFFFF6A55)
    val Butter = Color(0xFFF2C14E)
    val MintInk = Color(0xFF1C6B50)

    // Ambient glow (creation sheet, processing, onboarding)
    val GlowBase = Color(0xFFF4F5F2)
    val GlowA = Color(0xB3FBE3B5) // 70%
    val GlowB = Color(0xCCD6F0E4) // 80%
    val GlowC = Color(0xFFF7F8F5)

    // Sphere families, dark → light (steps 1–4). White text on 1–2, HeroInk on 3–4.
    val Slate = listOf(Color(0xFF2E4A55), Color(0xFF5E7C87), Color(0xFFA7BCC3), Color(0xFFE1EAED))
    val Ice = listOf(Color(0xFF1B7FA0), Color(0xFF2596B8), Color(0xFF9ED6E8), Color(0xFFD8F1F8))
    val Mint = listOf(Color(0xFF1E7A5E), Color(0xFF3FA57F), Color(0xFFA8DEC8), Color(0xFFE1F5EC))
    val Ember = listOf(Color(0xFFC9452F), Color(0xFFE8553F), Color(0xFFFFB2A5), Color(0xFFFFE3DE))

    // Shadow colors (alpha baked in)
    val ShadowCard = Color(0x0F0F2A2C) // #0F2A2C @ 6%
    val ShadowFloating = Color(0x380A4A4E) // #0A4A4E @ 22%
    val ShadowSegment = Color(0x401D2B2A) // #1D2B2A @ 25%
}
