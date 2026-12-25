package com.tangtingtung.readmate.ui.navigation

/**
 * Visual style parameters for a single bottom-bar tab, capturing the difference
 * between the selected and unselected states.
 *
 * Requirements: 28.2 (32–36 dp icon), 28.3 (≥48 dp touch target),
 *               28.5 (selected: full color, ring, bold label),
 *               28.6 (unselected: desaturated, reduced opacity, no ring, regular label).
 *
 * @param saturation  ColorMatrix saturation value: 1f = full color, 0f = grayscale.
 * @param alpha       Image alpha: 1f = fully opaque, 0.55f = reduced opacity.
 * @param showRing    Whether to draw the selection ring around the icon.
 * @param boldLabel   Whether the tab label should use bold weight.
 */
data class NavTabStyle(
    val saturation: Float,
    val alpha: Float,
    val showRing: Boolean,
    val boldLabel: Boolean,
) {
    companion object {
        /** Icon size in dp (Req 28.2: between 32 dp and 36 dp). */
        const val ICON_SIZE_DP = 34

        /** Width of the selection ring drawn around the icon when selected (Req 28.5). */
        const val RING_WIDTH_DP = 2

        /** Minimum touch-target size in dp for each tab item (Req 28.3). */
        const val MIN_TOUCH_DP = 48

        /**
         * Returns the [NavTabStyle] for the given selection state.
         *
         * Selected  → saturation 1f, alpha 1f,    ring shown,     bold label (Req 28.5).
         * Unselected → saturation 0f, alpha 0.55f, no ring,        regular label (Req 28.6).
         */
        fun forState(selected: Boolean): NavTabStyle = if (selected) {
            NavTabStyle(
                saturation = 1f,
                alpha      = 1f,
                showRing   = true,
                boldLabel  = true,
            )
        } else {
            NavTabStyle(
                saturation = 0f,
                alpha      = 0.55f,
                showRing   = false,
                boldLabel  = false,
            )
        }
    }
}
