package com.tangtingtung.readmate.ui.theme

import androidx.compose.ui.graphics.Color

// ── Primary / accent ─────────────────────────────────────────────────────────
/** Deep Navy — primary brand color. */
val PrimaryNavy = Color(0xFF0F1B3D)

/**
 * Sky Blue — accent for key actions and markers only.
 *
 * Requirements:
 *   - Use on deep-navy or dark surfaces (passes WCAG AA).
 *   - MUST NOT be used as small text on a light background (Req 18.2).
 */
val AccentSkyBlue = Color(0xFF6AA3FF)

// ── Light theme ───────────────────────────────────────────────────────────────
val LightBackground = Color(0xFFF7F9FC)
val LightSurface    = Color(0xFFFFFFFF)
val LightOnSurface  = Color(0xFF14213D)   // text on surface / on background
val LightOnPrimary  = Color(0xFFFFFFFF)   // white text on Deep Navy

// ── Dark theme ────────────────────────────────────────────────────────────────
val DarkBackground  = Color(0xFF0B1226)
val DarkSurface     = Color(0xFF16213F)
val DarkOnSurface   = Color(0xFFEAF0FF)   // text on dark surface / background
val DarkOnPrimary   = Color(0xFFEAF0FF)

// ── Additional semantic helpers ───────────────────────────────────────────────
/** Slightly elevated container in dark theme (cards, chips). */
val DarkSurfaceVariant = Color(0xFF1E2D52)

/** Muted text / secondary label (light theme). */
val LightOnSurfaceVariant = Color(0xFF4A5568)

/** Muted text / secondary label (dark theme). */
val DarkOnSurfaceVariant = Color(0xFFB0C4DE)

// ── 8 Curated category color swatches ────────────────────────────────────────
//
// Rules (Req 18.5, 18.14, design.md):
//   • Users may pick ONLY from these 8 values — no free color picker.
//   • Lavender, Mint, and Peach appear only here, NEVER as a Material
//     ColorScheme background, surface, or container slot.
//
val SwatchCoral    = Color(0xFFFF6B6B)
val SwatchTeal     = Color(0xFF4ECDC4)
val SwatchAmber    = Color(0xFFFFB347)
val SwatchLavender = Color(0xFF9B8EC4)   // restricted: swatch only
val SwatchMint     = Color(0xFF98D8C8)   // restricted: swatch only
val SwatchPeach    = Color(0xFFFFB085)   // restricted: swatch only
val SwatchRose     = Color(0xFFE8749A)
val SwatchSage     = Color(0xFF8DB87C)

/**
 * Exactly 8 curated swatches available in the category-color picker.
 *
 * Order matches the grid displayed in the swatch picker dialog.
 * Lavender, Mint, and Peach are included here and MUST NOT be assigned to
 * any Material [ColorScheme] slot (background, surface, container, etc.).
 */
val CategorySwatches: List<Color> = listOf(
    SwatchCoral,
    SwatchTeal,
    SwatchAmber,
    SwatchLavender,
    SwatchMint,
    SwatchPeach,
    SwatchRose,
    SwatchSage,
)

// ── Home Header colors (v1.1, Requirement 23) ─────────────────────────────────
//
// The Home Header is a solid Deep Navy band in light theme and merges with the
// dark screen background in dark theme. These are the only header colors; no
// gradient, background image, glow, or blob is ever used with them.
//
// Pure functions of `isDark` so the palette/contrast property tests can read
// them on the JVM without a composition.
object HeaderColors {
    /** Light-theme header background — solid Deep Navy #0F1B3D (Req 23.1). */
    val LightBackground = PrimaryNavy

    /** Dark-theme header background — the dark screen background #0B1226 (Req 23.2). */
    val DarkBackground = Color(0xFF0B1226)

    /** Light-theme header text (wordmark and numbers) — #FFFFFF (Req 23.7). */
    val LightText = Color(0xFFFFFFFF)

    /** Dark-theme header text (wordmark and numbers) — #EAF0FF (Req 23.7). */
    val DarkText = DarkOnSurface

    /** Light-theme header label color — #C7D3EE (Req 23.10). */
    val LightLabel = Color(0xFFC7D3EE)

    /** Dark-theme header label color — #B0C4DE (Req 23.10). */
    val DarkLabel = DarkOnSurfaceVariant

    fun background(isDark: Boolean): Color = if (isDark) DarkBackground else LightBackground

    fun text(isDark: Boolean): Color = if (isDark) DarkText else LightText

    fun label(isDark: Boolean): Color = if (isDark) DarkLabel else LightLabel
}

// ── Book-spine Silhouette alphas (v1.1, Requirements 23.4–23.6) ───────────────
//
// The upright spines are drawn in the header text color at these alphas
// (light 0.12, dark 0.08 — both at most 0.20 and the dark value never higher
// than the light one), and exactly one tilted book is drawn in Sky Blue at
// ACCENT_BOOK_ALPHA in both themes.
const val SPINE_ALPHA_LIGHT = 0.12f
const val SPINE_ALPHA_DARK = 0.08f
const val ACCENT_BOOK_ALPHA = 0.85f

/** The single tilted silhouette book — Sky Blue #6AA3FF (Req 23.5). */
val AccentBookColor = AccentSkyBlue

// ── Bottom-bar label colors (v1.1, Requirement 28) ───────────────────────────
//
// Selected tab labels are bold `onSurface`; unselected labels are regular
// `onSurfaceVariant`. Expressed as pure functions of the theme so the
// contrast property test can read them on the JVM.
object BottomBarLabelColors {
    /** Selected label color — the theme's `onSurface`. */
    fun selected(isDark: Boolean): Color = if (isDark) DarkOnSurface else LightOnSurface

    /** Unselected label color — the theme's `onSurfaceVariant`. */
    fun unselected(isDark: Boolean): Color =
        if (isDark) DarkOnSurfaceVariant else LightOnSurfaceVariant
}

