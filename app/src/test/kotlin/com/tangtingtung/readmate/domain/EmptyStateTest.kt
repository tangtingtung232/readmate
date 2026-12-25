package com.tangtingtung.readmate.domain

import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.Example
import net.jqwik.api.ForAll
import net.jqwik.api.Property
import net.jqwik.api.Provide
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull

/**
 * Tests for [EmptyState.decide]: the empty state names the real cause.
 *
 * Validates: Requirements 18.9
 */
class EmptyStateTest {

    @Example
    fun `empty catalog on root view offers add first file`() {
        assertEquals(
            EmptyState.Catalog,
            EmptyState.decide(0, 0, 0, isCategoryView = false, isFavoritesView = false, query = ""),
        )
    }

    @Example
    fun `empty catalog with a typed query is still an empty catalog`() {
        assertEquals(
            EmptyState.Catalog,
            EmptyState.decide(0, 0, 0, isCategoryView = false, isFavoritesView = false, query = "math"),
        )
    }

    @Example
    fun `empty category explains how to fill it even when filters are active`() {
        assertEquals(
            EmptyState.Category,
            EmptyState.decide(0, 5, 0, isCategoryView = true, isFavoritesView = false, query = "x"),
        )
    }

    @Example
    fun `no favorites in a non-empty catalog shows favorites state`() {
        assertEquals(
            EmptyState.Favorites,
            EmptyState.decide(0, 5, 0, isCategoryView = false, isFavoritesView = true, query = ""),
        )
    }

    @Example
    fun `search with no results names the trimmed query`() {
        assertEquals(
            EmptyState.NoResults("Kalkulus"),
            EmptyState.decide(0, 5, 5, isCategoryView = false, isFavoritesView = false, query = "  Kalkulus "),
        )
    }

    @Example
    fun `type or status filter without query offers clear filters`() {
        assertEquals(
            EmptyState.NoFilterMatch,
            EmptyState.decide(0, 5, 3, isCategoryView = true, isFavoritesView = false, query = ""),
        )
    }

    @Provide
    fun counts(): Arbitrary<Int> = Arbitraries.integers().between(0, 50)

    @Provide
    fun queries(): Arbitrary<String> = Arbitraries.strings().ofMaxLength(12)

    /** Any visible content means no empty state. */
    @Property
    fun `visible content never shows an empty state`(
        @ForAll("counts") catalog: Int,
        @ForAll category: Boolean,
        @ForAll favorites: Boolean,
        @ForAll("queries") query: String,
    ) {
        val visible = catalog + 1
        assertNull(EmptyState.decide(visible, visible, visible, category, favorites, query))
    }

    /** When the unfiltered scope has entries, the empty state blames the search/filters. */
    @Property
    fun `non-empty scope yields a filter-caused state naming the query`(
        @ForAll("counts") extra: Int,
        @ForAll category: Boolean,
        @ForAll favorites: Boolean,
        @ForAll("queries") query: String,
    ) {
        val scope = extra + 1
        val state = EmptyState.decide(0, scope + extra, scope, category, favorites, query)
        val expected = if (query.isNotBlank()) EmptyState.NoResults(query.trim()) else EmptyState.NoFilterMatch
        assertEquals(expected, state)
    }
}
