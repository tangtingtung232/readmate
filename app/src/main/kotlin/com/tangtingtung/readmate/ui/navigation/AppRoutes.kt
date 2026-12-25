package com.tangtingtung.readmate.ui.navigation

/**
 * Sealed hierarchy of all top-level and nested routes in the app.
 *
 * The four bottom-bar destinations are [Home], [Collection], [Favorites], and [Settings].
 * Secondary screens (file detail, category contents) are nested under their parent.
 *
 * Requirements: 12.1
 */
sealed class AppRoutes(val route: String) {
    // ── Bottom-bar destinations ───────────────────────────────────────────────
    data object Home       : AppRoutes("home")
    data object Collection : AppRoutes("collection")
    data object Favorites  : AppRoutes("favorites")
    data object Settings   : AppRoutes("settings")

    // ── Secondary destinations ────────────────────────────────────────────────
    /** File detail screen; [entryId] is the Room primary key. */
    data object FileDetail : AppRoutes("file_detail/{entryId}") {
        fun withId(entryId: Long) = "file_detail/$entryId"
        const val ARG_ENTRY_ID = "entryId"
    }

    /** Category contents screen; [categoryId] is the Room primary key. */
    data object CategoryContents : AppRoutes("category/{categoryId}") {
        fun withId(categoryId: Long) = "category/$categoryId"
        const val ARG_CATEGORY_ID = "categoryId"
    }
}
