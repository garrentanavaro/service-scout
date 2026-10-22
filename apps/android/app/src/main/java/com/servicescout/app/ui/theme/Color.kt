package com.servicescout.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** One full set of color tokens. Names match the Figma "Color" / "Color · Dark" variables. */
@Immutable
class AppPalette(
    val isDark: Boolean,
    val canvas: Color,
    val canvasTop: Color,
    val surface: Color,
    val surfaceSunken: Color,
    val surfaceTrack: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val hairline: Color,
    val primary: Color,
    val primaryPressed: Color,
    val primarySoft: Color,
    val onPrimary: Color,
    val heroInk: Color,
    val onHeroInk: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentInk: Color,
    val heat: Color,
    val butter: Color,
    val mintInk: Color,
    val glowBase: Color,
    val glowA: Color,
    val glowB: Color,
    val glowC: Color,
    val slate: List<Color>,
    val ice: List<Color>,
    val mint: List<Color>,
    val ember: List<Color>,
    val shadowCard: Color,
    val shadowFloating: Color,
    val shadowSegment: Color,
    /** Behind bottom sheets: dims the screen in both modes. */
    val scrim: Color,
)

/** The design ("Coolant + Marigold"). Source of truth: CLAUDE_CODE_UI_HANDOFF.md §3.1. */
val LightPalette = AppPalette(
    isDark = false,
    canvas = Color(0xFFF1F3F1),
    canvasTop = Color(0xFFF7F8F6),
    surface = Color(0xFFFFFFFF),
    surfaceSunken = Color(0xFFE7EBE9),
    surfaceTrack = Color(0xFFDAE0DE),
    inkPrimary = Color(0xFF141C1B),
    inkSecondary = Color(0xFF6E7B79),
    inkTertiary = Color(0xFFABB5B3),
    hairline = Color(0xFFE4E8E6),
    primary = Color(0xFF0E5E63),
    primaryPressed = Color(0xFF0A4A4E),
    primarySoft = Color(0xFFD7EBEA),
    onPrimary = Color(0xFFFFFFFF),
    heroInk = Color(0xFF1D2B2A),
    onHeroInk = Color(0xFFFFFFFF),
    accent = Color(0xFFF4A51C),
    accentSoft = Color(0xFFFDF1DC),
    accentInk = Color(0xFF5A3A06),
    heat = Color(0xFFFF6A55),
    butter = Color(0xFFF2C14E),
    mintInk = Color(0xFF1C6B50),
    glowBase = Color(0xFFF4F5F2),
    glowA = Color(0xB3FBE3B5), // 70%
    glowB = Color(0xCCD6F0E4), // 80%
    glowC = Color(0xFFF7F8F5),
    // Sphere families, dark → light (steps 1–4). White text on 1–2, HeroInk on 3–4.
    slate = listOf(Color(0xFF2E4A55), Color(0xFF5E7C87), Color(0xFFA7BCC3), Color(0xFFE1EAED)),
    ice = listOf(Color(0xFF1B7FA0), Color(0xFF2596B8), Color(0xFF9ED6E8), Color(0xFFD8F1F8)),
    mint = listOf(Color(0xFF1E7A5E), Color(0xFF3FA57F), Color(0xFFA8DEC8), Color(0xFFE1F5EC)),
    ember = listOf(Color(0xFFC9452F), Color(0xFFE8553F), Color(0xFFFFB2A5), Color(0xFFFFE3DE)),
    shadowCard = Color(0x0F0F2A2C), // #0F2A2C @ 6%
    shadowFloating = Color(0x380A4A4E), // #0A4A4E @ 22%
    shadowSegment = Color(0x401D2B2A), // #1D2B2A @ 25%
    scrim = Color(0x33141C1B), // InkPrimary @ 20%
)

/**
 * Dark mode, same tokens as the Figma "Color · Dark" collection. Surfaces go dark teal-grey, inks go light,
 * Primary turns light teal with dark text on it, and HeroInk flips so dark chips become light chips.
 * Sphere families keep steps 1–3 so spheres and status dots look the same; only the soft tints (step 4) darken.
 * Ember 1 is lighter so red text (Log out, Cancel) stays readable on dark cards.
 */
val DarkPalette = AppPalette(
    isDark = true,
    canvas = Color(0xFF0F1514),
    canvasTop = Color(0xFF141B1A),
    surface = Color(0xFF1A2322),
    surfaceSunken = Color(0xFF232E2D),
    surfaceTrack = Color(0xFF2E3A39),
    inkPrimary = Color(0xFFEEF3F2),
    inkSecondary = Color(0xFF9AA8A6),
    inkTertiary = Color(0xFF66736F),
    hairline = Color(0xFF2A3534),
    primary = Color(0xFF5CC3BD),
    primaryPressed = Color(0xFF47AAA4),
    primarySoft = Color(0xFF163A39),
    onPrimary = Color(0xFF04282A),
    heroInk = Color(0xFFE6EEED),
    onHeroInk = Color(0xFF10201F),
    accent = Color(0xFFF6B23A),
    accentSoft = Color(0xFF3A2C12),
    accentInk = Color(0xFFF8CF86),
    heat = Color(0xFFFF7B68),
    butter = Color(0xFFF2C14E),
    mintInk = Color(0xFF6FD1A8),
    glowBase = Color(0xFF111817),
    glowA = Color(0x993D301A),
    glowB = Color(0xB3143428),
    glowC = Color(0xFF121918),
    slate = listOf(Color(0xFF2E4A55), Color(0xFF5E7C87), Color(0xFFA7BCC3), Color(0xFF1C282D)),
    ice = listOf(Color(0xFF1B7FA0), Color(0xFF2596B8), Color(0xFF9ED6E8), Color(0xFF11303A)),
    mint = listOf(Color(0xFF1E7A5E), Color(0xFF3FA57F), Color(0xFFA8DEC8), Color(0xFF11302A)),
    ember = listOf(Color(0xFFF0705A), Color(0xFFE8553F), Color(0xFFFFB2A5), Color(0xFF3A1A16)),
    shadowCard = Color(0x4D000000),
    shadowFloating = Color(0x66000000),
    shadowSegment = Color(0x66000000),
    scrim = Color(0x8C000000), // black @ 55%: a light ink scrim would brighten a dark screen
)

/**
 * ServiceScout design tokens. Each token reads the active palette, which [ServiceScoutTheme] swaps for
 * Light / Dark / System default. The palette is Compose state, so every screen recolors when it changes.
 */
object AppColors {
    internal var palette by mutableStateOf(LightPalette)

    val isDark: Boolean get() = palette.isDark

    // Neutrals
    val Canvas: Color get() = palette.canvas
    val CanvasTop: Color get() = palette.canvasTop
    val Surface: Color get() = palette.surface
    /** Text/icons on dark spheres and the glossy sphere rim. The same in both modes. */
    val White = Color(0xFFFFFFFF)
    /** Text on light spheres (steps 3–4). The same in both modes, unlike HeroInk. */
    val SphereInk = Color(0xFF1D2B2A)
    val SurfaceSunken: Color get() = palette.surfaceSunken
    val SurfaceTrack: Color get() = palette.surfaceTrack
    val InkPrimary: Color get() = palette.inkPrimary
    val InkSecondary: Color get() = palette.inkSecondary
    val InkTertiary: Color get() = palette.inkTertiary
    val Hairline: Color get() = palette.hairline

    // Brand / action
    val Primary: Color get() = palette.primary
    val PrimaryPressed: Color get() = palette.primaryPressed
    val PrimarySoft: Color get() = palette.primarySoft
    val OnPrimary: Color get() = palette.onPrimary
    val HeroInk: Color get() = palette.heroInk
    val OnHeroInk: Color get() = palette.onHeroInk

    // Accents
    val Accent: Color get() = palette.accent
    val AccentSoft: Color get() = palette.accentSoft
    val AccentInk: Color get() = palette.accentInk
    val Heat: Color get() = palette.heat
    val Butter: Color get() = palette.butter
    val MintInk: Color get() = palette.mintInk

    // Ambient glow (creation sheet, processing, onboarding)
    val GlowBase: Color get() = palette.glowBase
    val GlowA: Color get() = palette.glowA
    val GlowB: Color get() = palette.glowB
    val GlowC: Color get() = palette.glowC

    // Sphere families, dark → light (steps 1–4)
    val Slate: List<Color> get() = palette.slate
    val Ice: List<Color> get() = palette.ice
    val Mint: List<Color> get() = palette.mint
    val Ember: List<Color> get() = palette.ember

    // Shadow colors (alpha baked in)
    val ShadowCard: Color get() = palette.shadowCard
    val ShadowFloating: Color get() = palette.shadowFloating
    val ShadowSegment: Color get() = palette.shadowSegment
    val Scrim: Color get() = palette.scrim
}
