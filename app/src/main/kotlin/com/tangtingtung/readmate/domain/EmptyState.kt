package com.tangtingtung.readmate.domain

/**
 * Which designed empty state a list screen shows when it has no content (Req 18.9).
 *
 * The state names the actual cause, so the decision looks at the unfiltered scope
 * first: a scope that is empty before any search/filter is applied is an empty
 * catalog, category, or favorites list, never a "no results" state.
 *
 * Requirements: 18.9
 */
sealed interface EmptyState {
    /** The whole catalog has no entries; offers "Add first file". */
    data object Catalog : EmptyState

    /** The opened category holds no entries; explains how to fill it. */
    data object Category : EmptyState

    /** No entry is marked Favorite. */
    data object Favorites : EmptyState

    /** The search query matched nothing; names the query and offers to clear filters. */
    data class NoResults(val query: String) : EmptyState

    /** Type/status filters (without a query) matched nothing; offers to clear filters. */
    data object NoFilterMatch : EmptyState

    companion object {
        /**
         * Decides the empty state to show, or null when the visible list has content.
         *
         * @param visibleCount entries shown after scope, search, and filters.
         * @param catalogCount entries in the whole catalog, unfiltered.
         * @param scopeCount entries in the screen's scope (category or favorites),
         *   before search and filters; equals [catalogCount] on the root view.
         * @param isCategoryView the screen shows one category.
         * @param isFavoritesView the screen shows favorites only.
         * @param query the active search query; blank means no search.
         */
        fun decide(
            visibleCount: Int,
            catalogCount: Int,
            scopeCount: Int,
            isCategoryView: Boolean,
            isFavoritesView: Boolean,
            query: String,
        ): EmptyState? = when {
            visibleCount > 0 -> null
            isCategoryView && scopeCount == 0 -> Category
            catalogCount == 0 -> Catalog
            isFavoritesView && scopeCount == 0 -> Favorites
            query.isNotBlank() -> NoResults(query.trim())
            else -> NoFilterMatch
        }
    }
}
