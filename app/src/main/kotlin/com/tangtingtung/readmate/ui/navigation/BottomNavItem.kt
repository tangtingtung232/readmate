package com.tangtingtung.readmate.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.tangtingtung.readmate.R

/**
 * Descriptor for each of the four bottom-bar tabs.
 *
 * Requirements: 12.1 (four text-labeled tabs), 12.2 (text label, not icon alone),
 *               12.3 (no Downloads / Profile tab), 5.4 (label follows the language),
 *               28.1 (bundled Navigation Icons), 28.2 (32–36 dp icon size).
 *
 * @param route     Navigation route this item maps to.
 * @param labelRes  String resource for the tab label (English / Bahasa Indonesia).
 * @param iconRes   Drawable resource for the bundled Navigation Icon (Req 28.1).
 */
data class BottomNavItem(
    val route: String,
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
) {
    companion object {
        /**
         * Exactly four tabs — no Downloads, no Profile (Req 12.3).
         *
         * Order: Home → Collection → Favorites → Settings.
         * Icon mapping (Req 28.1):
         *   Home       → nav_beranda   (open book with bookmark)
         *   Collection → nav_koleksi   (book spines on a shelf)
         *   Favorites  → nav_favorit   (heart with bookmark)
         *   Settings   → nav_pengaturan (gear with wrench)
         */
        val items: List<BottomNavItem> = listOf(
            BottomNavItem(
                route    = AppRoutes.Home.route,
                labelRes = R.string.tab_home,
                iconRes  = R.drawable.nav_beranda,
            ),
            BottomNavItem(
                route    = AppRoutes.Collection.route,
                labelRes = R.string.tab_collection,
                iconRes  = R.drawable.nav_koleksi,
            ),
            BottomNavItem(
                route    = AppRoutes.Favorites.route,
                labelRes = R.string.tab_favorites,
                iconRes  = R.drawable.nav_favorit,
            ),
            BottomNavItem(
                route    = AppRoutes.Settings.route,
                labelRes = R.string.tab_settings,
                iconRes  = R.drawable.nav_pengaturan,
            ),
        )
    }
}
