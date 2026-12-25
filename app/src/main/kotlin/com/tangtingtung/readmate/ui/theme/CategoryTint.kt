package com.tangtingtung.readmate.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Category Tint — the opaque background fill of a category card (v1.1,
 * Requirement 24.3).
 *
 * The tint is the category's own curated swatch color composited over the
 * theme surface at a low opacity (`TINT_ALPHA_LIGHT = 0.16` in light theme,
 * `TINT_ALPHA_DARK = 0.24` in dark theme), producing a fully opaque color.
 * This is the narrow exception to Requirement 18.14: Lavender, Mint, and Peach
 * remain swatch values only and may appear as a card fill through this helper,
 * but never as a screen or surface background.
 *
 * The Uncategorized card uses [neutral], a low-opacity composite of the theme's
 * `surfaceVariant` over the theme surface.
 *
 * Pure color math on opaque sRGB values so the tint-contrast property test can
 * run on the JVM without a composition.
 */
object CategoryTint {

    /** Swatch-over-surface alpha in light theme. */
    const val TINT_ALPHA_LIGHT = 0.16f

    /** Swatch-over-surface alpha in dark theme. */
    const val TINT_ALPHA_DARK = 0.24f

    /**
     * Opaque category-card fill for a curated [swatch] color over the theme
     * [surface]. The swatch is never used beyond this card fill.
     */
    fun of(swatch: Color, surface: Color, isDark: Boolean): Color =
        blend(swatch, surface, alphaFor(isDark))

    /**
     * Opaque neutral fill for the Uncategorized card: the theme `surfaceVariant`
     * composited over the theme surface at the same low opacity.
     */
    fun neutral(isDark: Boolean): Color {
        val surface = if (isDark) DarkSurface else LightSurface
        val variant = if (isDark) DarkSurfaceVariant else LightBackground
        return blend(variant, surface, alphaFor(isDark))
    }

    private fun alphaFor(isDark: Boolean): Float =
        if (isDark) TINT_ALPHA_DARK else TINT_ALPHA_LIGHT

    /** Source-over composite of an opaque [source] over an opaque [backdrop]. */
    private fun blend(source: Color, backdrop: Color, alpha: Float): Color {
        val a = alpha.coerceIn(0f, 1f)
        fun channel(src: Float, back: Float): Float = back + (src - back) * a
        return Color(
            red = channel(source.red, backdrop.red),
            green = channel(source.green, backdrop.green),
            blue = channel(source.blue, backdrop.blue),
            alpha = 1f,
        )
    }
}
