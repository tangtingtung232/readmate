package com.tangtingtung.readmate.ui

import com.tangtingtung.readmate.R
import com.tangtingtung.readmate.ui.navigation.AppRoutes
import com.tangtingtung.readmate.ui.navigation.BottomNavItem
import com.tangtingtung.readmate.ui.navigation.NavTabStyle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Example tests verifying the bottom navigation tab definitions and [NavTabStyle] constants.
 *
 * These are plain JVM tests with no Android framework dependency — every assertion
 * reads directly from the production source values so a constant change fails
 * immediately.
 *
 * **Validates: Requirements 28.1, 28.2, 28.3, 28.5, 28.6**
 */
class NavTabStyleTest {

    // ── Tab-to-drawable mapping (Requirement 28.1) ───────────────────────────

    /**
     * The four tabs must map to the four `nav_*` drawables in the exact order:
     * Home → nav_beranda, Collection → nav_koleksi,
     * Favorites → nav_favorit, Settings → nav_pengaturan.
     */
    @Test
    fun `BottomNavItem items maps Home to nav_beranda`() {
        val home = BottomNavItem.items.first { it.route == AppRoutes.Home.route }
        assertEquals(
            R.drawable.nav_beranda,
            home.iconRes,
            "Home tab must use R.drawable.nav_beranda (Req 28.1)",
        )
    }

    @Test
    fun `BottomNavItem items maps Collection to nav_koleksi`() {
        val collection = BottomNavItem.items.first { it.route == AppRoutes.Collection.route }
        assertEquals(
            R.drawable.nav_koleksi,
            collection.iconRes,
            "Collection tab must use R.drawable.nav_koleksi (Req 28.1)",
        )
    }

    @Test
    fun `BottomNavItem items maps Favorites to nav_favorit`() {
        val favorites = BottomNavItem.items.first { it.route == AppRoutes.Favorites.route }
        assertEquals(
            R.drawable.nav_favorit,
            favorites.iconRes,
            "Favorites tab must use R.drawable.nav_favorit (Req 28.1)",
        )
    }

    @Test
    fun `BottomNavItem items maps Settings to nav_pengaturan`() {
        val settings = BottomNavItem.items.first { it.route == AppRoutes.Settings.route }
        assertEquals(
            R.drawable.nav_pengaturan,
            settings.iconRes,
            "Settings tab must use R.drawable.nav_pengaturan (Req 28.1)",
        )
    }

    @Test
    fun `BottomNavItem items appear in Home, Collection, Favorites, Settings order`() {
        val routes = BottomNavItem.items.map { it.route }
        assertEquals(
            listOf(
                AppRoutes.Home.route,
                AppRoutes.Collection.route,
                AppRoutes.Favorites.route,
                AppRoutes.Settings.route,
            ),
            routes,
            "Tabs must appear in Home → Collection → Favorites → Settings order (Req 28.1)",
        )
    }

    // ── Icon size constant (Requirement 28.2) ────────────────────────────────

    @Test
    fun `ICON_SIZE_DP is between 32 and 36 inclusive`() {
        assertTrue(
            NavTabStyle.ICON_SIZE_DP in 32..36,
            "ICON_SIZE_DP (${NavTabStyle.ICON_SIZE_DP}) must be between 32 and 36 dp (Req 28.2)",
        )
    }

    // ── Minimum touch target (Requirement 28.3) ──────────────────────────────

    @Test
    fun `MIN_TOUCH_DP is at least 48`() {
        assertTrue(
            NavTabStyle.MIN_TOUCH_DP >= 48,
            "MIN_TOUCH_DP (${NavTabStyle.MIN_TOUCH_DP}) must be at least 48 dp (Req 28.3)",
        )
    }

    // ── Selected vs unselected style values (Requirements 28.5, 28.6) ────────

    @Test
    fun `selected style has showRing true`() {
        val selected = NavTabStyle.forState(selected = true)
        assertTrue(
            selected.showRing,
            "Selected NavTabStyle must have showRing = true (Req 28.5)",
        )
    }

    @Test
    fun `unselected style has showRing false`() {
        val unselected = NavTabStyle.forState(selected = false)
        assertFalse(
            unselected.showRing,
            "Unselected NavTabStyle must have showRing = false (Req 28.6)",
        )
    }

    @Test
    fun `selected style has boldLabel true`() {
        val selected = NavTabStyle.forState(selected = true)
        assertTrue(
            selected.boldLabel,
            "Selected NavTabStyle must have boldLabel = true (Req 28.5)",
        )
    }

    @Test
    fun `unselected style has boldLabel false`() {
        val unselected = NavTabStyle.forState(selected = false)
        assertFalse(
            unselected.boldLabel,
            "Unselected NavTabStyle must have boldLabel = false (Req 28.6)",
        )
    }

    @Test
    fun `selected style has saturation 1f`() {
        val selected = NavTabStyle.forState(selected = true)
        assertEquals(
            1f,
            selected.saturation,
            "Selected NavTabStyle must have saturation = 1f (Req 28.5)",
        )
    }

    @Test
    fun `unselected style has saturation 0f`() {
        val unselected = NavTabStyle.forState(selected = false)
        assertEquals(
            0f,
            unselected.saturation,
            "Unselected NavTabStyle must have saturation = 0f (Req 28.6)",
        )
    }

    @Test
    fun `selected style has alpha 1f`() {
        val selected = NavTabStyle.forState(selected = true)
        assertEquals(
            1f,
            selected.alpha,
            "Selected NavTabStyle must have alpha = 1f (Req 28.5)",
        )
    }

    @Test
    fun `unselected style has alpha 0_55f`() {
        val unselected = NavTabStyle.forState(selected = false)
        assertEquals(
            0.55f,
            unselected.alpha,
            "Unselected NavTabStyle must have alpha = 0.55f (Req 28.6)",
        )
    }

    @Test
    fun `selected and unselected styles differ in all four dimensions`() {
        val selected   = NavTabStyle.forState(selected = true)
        val unselected = NavTabStyle.forState(selected = false)

        assertTrue(selected.showRing  != unselected.showRing,  "showRing must differ")
        assertTrue(selected.boldLabel != unselected.boldLabel,  "boldLabel must differ")
        assertTrue(selected.saturation != unselected.saturation, "saturation must differ")
        assertTrue(selected.alpha     != unselected.alpha,     "alpha must differ")
    }
}
