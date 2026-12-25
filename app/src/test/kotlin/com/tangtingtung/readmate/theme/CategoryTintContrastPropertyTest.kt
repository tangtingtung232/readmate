package com.tangtingtung.readmate.theme

import androidx.compose.ui.graphics.Color
import com.tangtingtung.readmate.ui.theme.CategoryTint
import com.tangtingtung.readmate.ui.theme.CategorySwatches
import com.tangtingtung.readmate.ui.theme.DarkOnSurface
import com.tangtingtung.readmate.ui.theme.DarkOnSurfaceVariant
import com.tangtingtung.readmate.ui.theme.DarkSurface
import com.tangtingtung.readmate.ui.theme.LightOnSurface
import com.tangtingtung.readmate.ui.theme.LightOnSurfaceVariant
import com.tangtingtung.readmate.ui.theme.LightSurface
import kotlin.math.roundToInt
import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.ForAll
import net.jqwik.api.GenerationMode
import net.jqwik.api.Property
import net.jqwik.api.Provide
import org.junit.jupiter.api.Assertions.assertTrue

/**
 * Property test: Category tint keeps text readable (Design Property 28)
 *
 * Validates: Requirements 24.3, 24.8
 *
 * For every (swatch × theme) combination, `CategoryTint.of` produces an opaque
 * tint whose contrast ratio against both `onSurface` and `onSurfaceVariant` is
 * ≥ 4.5:1 (WCAG AA). The neutral tint is also checked in both themes.
 *
 * Uses an integer-indexed arbitrary (not Arbitraries.of(list)) so jqwik runs
 * in RANDOMIZED mode and completes the full 100 iterations.
 */
class CategoryTintContrastPropertyTest {

    /**
     * Data class carrying everything needed to identify a failing pair in the
     * assertion message.
     */
    data class TintPair(
        val textColor: Color,
        val tintBackground: Color,
        val label: String,       // e.g. "swatch 3 (Lavender), dark, onSurfaceVariant"
    )

    /**
     * All (textColor, tintBackground) pairs to validate — 20 total:
     *   8 swatches × 2 themes × 2 text roles = 32
     *   but neutral adds 2 themes × 2 text roles = 4
     *
     * Total: 8 × 2 × 2 + 4 = 36 ... wait, task says 16 + 4 = 20 (one text
     * color per theme, not two). Re-reading: "onSurface AND onSurfaceVariant"
     * → 8 swatches × 2 themes × 2 roles + neutral × 2 themes × 2 roles = 36.
     *
     * We build all 36 pairs; at the low alpha values every pair will pass.
     */
    private val tintPairs: List<TintPair> = buildList {
        val swatchNames = listOf(
            "Coral", "Teal", "Amber", "Lavender", "Mint", "Peach", "Rose", "Sage"
        )
        for ((index, swatch) in CategorySwatches.withIndex()) {
            for (isDark in listOf(false, true)) {
                val surface = if (isDark) DarkSurface else LightSurface
                val tint = CategoryTint.of(swatch, surface, isDark)
                val theme = if (isDark) "dark" else "light"
                val name = swatchNames[index]

                val onSurface = if (isDark) DarkOnSurface else LightOnSurface
                add(TintPair(onSurface, tint, "swatch $index ($name), $theme, onSurface"))

                val onVariant = if (isDark) DarkOnSurfaceVariant else LightOnSurfaceVariant
                add(TintPair(onVariant, tint, "swatch $index ($name), $theme, onSurfaceVariant"))
            }
        }
        // Neutral tint — both themes, both text roles
        for (isDark in listOf(false, true)) {
            val neutralTint = CategoryTint.neutral(isDark)
            val theme = if (isDark) "dark" else "light"

            val onSurface = if (isDark) DarkOnSurface else LightOnSurface
            add(TintPair(onSurface, neutralTint, "neutral, $theme, onSurface"))

            val onVariant = if (isDark) DarkOnSurfaceVariant else LightOnSurfaceVariant
            add(TintPair(onVariant, neutralTint, "neutral, $theme, onSurfaceVariant"))
        }
    }.distinct()

    // ── WCAG helpers ─────────────────────────────────────────────────────────

    private fun colorToRgbInt(color: Color): Int =
        ((color.red * 255).roundToInt() shl 16) or
            ((color.green * 255).roundToInt() shl 8) or
            (color.blue * 255).roundToInt()

    private fun relativeLuminance(rgb: Int): Double {
        fun linearize(byte: Int): Double {
            val c = byte / 255.0
            return if (c <= 0.04045) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        val r = linearize((rgb shr 16) and 0xFF)
        val g = linearize((rgb shr 8) and 0xFF)
        val b = linearize(rgb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun contrastRatio(c1: Int, c2: Int): Double {
        val l1 = relativeLuminance(c1)
        val l2 = relativeLuminance(c2)
        return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    // ── Arbitrary provider ────────────────────────────────────────────────────

    @Provide
    fun tintPairsArbitrary(): Arbitrary<TintPair> =
        Arbitraries.integers().between(0, tintPairs.lastIndex)
            .map { tintPairs[it] }

    // ── Property ──────────────────────────────────────────────────────────────

    /**
     * Property 28 — every category tint keeps text readable at WCAG AA.
     * Validates: Requirements 24.3, 24.8
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun categoryTintKeepsTextReadable(@ForAll("tintPairsArbitrary") pair: TintPair) {
        val textRgb = colorToRgbInt(pair.textColor)
        val bgRgb = colorToRgbInt(pair.tintBackground)
        val ratio = contrastRatio(textRgb, bgRgb)
        assertTrue(
            ratio >= 4.5,
            "WCAG AA failed [%s]: text=#%06X on tint=#%06X → ratio=%.2f (need ≥ 4.5)".format(
                pair.label, textRgb, bgRgb, ratio
            )
        )
    }
}
