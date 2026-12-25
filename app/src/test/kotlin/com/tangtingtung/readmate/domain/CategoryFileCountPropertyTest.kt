package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.domain.model.FileType
import com.tangtingtung.readmate.domain.model.ReadStatus
import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.Assume
import net.jqwik.api.Example
import net.jqwik.api.ForAll
import net.jqwik.api.GenerationMode
import net.jqwik.api.Property
import net.jqwik.api.Provide
import net.jqwik.kotlin.api.combine
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue

/**
 * Property-based tests for [CategoryRules.countForCategory].
 *
 * Covers Design Property 11:
 *   For all catalogs, the reported count for a category equals the number of
 *   entries whose `categoryId` is that category.
 *
 * **Validates: Requirements 7.3**
 */
class CategoryFileCountPropertyTest {

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /**
     * Generates a small pool of category IDs (1–5) so the generated entries
     * are spread across a realistic number of categories while keeping the
     * search space tractable.
     */
    @Provide
    fun categoryIds(): Arbitrary<Long> = Arbitraries.longs().between(1L, 5L)

    /** Generates one [FileEntry] with a category ID drawn from the small pool. */
    @Provide
    fun fileEntries(): Arbitrary<FileEntry> =
        combine(
            Arbitraries.longs().between(1L, 100_000L),
            categoryIds(),
        ) { id, catId ->
            FileEntry(
                id = id,
                title = "file$id",
                originalFileName = "file$id.pdf",
                uri = "content://fake/document/$id",
                mimeType = "application/pdf",
                fileType = FileType.PDF,
                sizeBytes = null,
                categoryId = catId,
                isFavorite = false,
                isPinned = false,
                readStatus = ReadStatus.UNREAD,
                note = "",
                dateAdded = 0L,
                lastOpened = null,
                openCount = 0,
                thumbnailPath = null,
                broken = false,
            )
        }

    /** Generates a list of 0–30 [FileEntry] instances with varied category IDs. */
    @Provide
    fun catalogs(): Arbitrary<List<FileEntry>> =
        fileEntries().list().ofMinSize(0).ofMaxSize(30)

    // ── Property 11A: count matches manual filter ─────────────────────────────

    /**
     * Property 11A — For all catalogs and all target category IDs (1–5),
     * [CategoryRules.countForCategory] equals the number of entries whose
     * [FileEntry.categoryId] matches the target.
     *
     * This is the core correctness property: the count function is equivalent
     * to `entries.count { it.categoryId == categoryId }`.
     *
     * **Validates: Requirements 7.3**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun countEqualsManualFilter(
        @ForAll("catalogs") entries: List<FileEntry>,
        @ForAll("categoryIds") targetCategoryId: Long,
    ) {
        val reported = CategoryRules.countForCategory(entries, targetCategoryId)
        val expected = entries.count { it.categoryId == targetCategoryId }

        assertEquals(
            expected,
            reported,
            "countForCategory($targetCategoryId) must equal the number of entries " +
                "with that categoryId (catalog size=${entries.size})",
        )
    }

    // ── Property 11B: sum of all per-category counts equals total entry count ─

    /**
     * Property 11B — Summing [CategoryRules.countForCategory] over every distinct
     * category ID present in the catalog must equal the total number of entries.
     *
     * No entry is counted more than once; no entry is missed.
     *
     * **Validates: Requirements 7.3**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun perCategoryCountsSumToTotal(@ForAll("catalogs") entries: List<FileEntry>) {
        val distinctCategories = entries.map { it.categoryId }.toSet()
        val sumOfCounts = distinctCategories.sumOf { catId ->
            CategoryRules.countForCategory(entries, catId)
        }

        assertEquals(
            entries.size,
            sumOfCounts,
            "Sum of per-category counts must equal the total number of entries " +
                "(total=${entries.size}, distinctCategories=${distinctCategories.size})",
        )
    }

    // ── Property 11C: count is non-negative and at most catalog size ──────────

    /**
     * Property 11C — The count for any category is always a non-negative integer
     * no greater than the total catalog size.
     *
     * **Validates: Requirements 7.3**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun countIsWithinBounds(
        @ForAll("catalogs") entries: List<FileEntry>,
        @ForAll("categoryIds") targetCategoryId: Long,
    ) {
        val count = CategoryRules.countForCategory(entries, targetCategoryId)

        assertTrue(count >= 0, "count must be non-negative (got $count)")
        assertTrue(
            count <= entries.size,
            "count ($count) must not exceed catalog size (${entries.size})",
        )
    }

    // ── Property 11D: empty catalog always returns 0 ─────────────────────────

    /**
     * Property 11D — An empty catalog must yield a count of 0 for every category ID.
     *
     * **Validates: Requirements 7.3**
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun emptyEntriesAlwaysReturnsZero(@ForAll("categoryIds") targetCategoryId: Long) {
        val count = CategoryRules.countForCategory(emptyList(), targetCategoryId)

        assertEquals(
            0,
            count,
            "Empty catalog must yield count=0 for categoryId=$targetCategoryId",
        )
    }

    // ── Property 11E: absent category ID returns 0 ───────────────────────────

    /**
     * Property 11E — When the target category ID is not present in any entry,
     * the count must be 0.
     *
     * Constructs a catalog where all entries use category ID 1 and queries for
     * category ID 2 (guaranteed to be absent).
     *
     * **Validates: Requirements 7.3**
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun absentCategoryReturnsZero(@ForAll("catalogs") entries: List<FileEntry>) {
        // Category 99 is outside the generated pool (1–5), so it is always absent.
        val absentCategoryId = 99L
        Assume.that(entries.none { it.categoryId == absentCategoryId })

        val count = CategoryRules.countForCategory(entries, absentCategoryId)

        assertEquals(
            0,
            count,
            "Category ID $absentCategoryId is absent; count must be 0 " +
                "(catalog size=${entries.size})",
        )
    }

    // ── Edge-case @Example tests ──────────────────────────────────────────────

    private fun entry(id: Long, categoryId: Long) = FileEntry(
        id = id,
        title = "file$id",
        originalFileName = "file$id.pdf",
        uri = "content://fake/document/$id",
        mimeType = "application/pdf",
        fileType = FileType.PDF,
        categoryId = categoryId,
        dateAdded = 0L,
    )

    @Example
    fun emptyListReturnsZero() {
        assertEquals(0, CategoryRules.countForCategory(emptyList(), categoryId = 1L))
    }

    @Example
    fun singleEntryMatchingCategory() {
        val entries = listOf(entry(id = 1L, categoryId = 2L))
        assertEquals(1, CategoryRules.countForCategory(entries, categoryId = 2L))
    }

    @Example
    fun singleEntryNonMatchingCategory() {
        val entries = listOf(entry(id = 1L, categoryId = 2L))
        assertEquals(0, CategoryRules.countForCategory(entries, categoryId = 3L))
    }

    @Example
    fun allEntriesInSameCategory() {
        val entries = (1L..5L).map { entry(id = it, categoryId = 1L) }
        assertEquals(5, CategoryRules.countForCategory(entries, categoryId = 1L))
        assertEquals(0, CategoryRules.countForCategory(entries, categoryId = 2L))
    }

    @Example
    fun entriesSpreadAcrossCategories() {
        val entries = listOf(
            entry(id = 1L, categoryId = 1L),
            entry(id = 2L, categoryId = 2L),
            entry(id = 3L, categoryId = 1L),
            entry(id = 4L, categoryId = 3L),
            entry(id = 5L, categoryId = 2L),
        )
        assertEquals(2, CategoryRules.countForCategory(entries, categoryId = 1L),
            "Category 1 has 2 entries")
        assertEquals(2, CategoryRules.countForCategory(entries, categoryId = 2L),
            "Category 2 has 2 entries")
        assertEquals(1, CategoryRules.countForCategory(entries, categoryId = 3L),
            "Category 3 has 1 entry")
        assertEquals(0, CategoryRules.countForCategory(entries, categoryId = 4L),
            "Category 4 has 0 entries")
    }

    @Example
    fun sumOfAllCategoryCountsEqualsTotalForMixedCatalog() {
        val entries = listOf(
            entry(id = 1L, categoryId = 1L),
            entry(id = 2L, categoryId = 2L),
            entry(id = 3L, categoryId = 1L),
        )
        val total = setOf(1L, 2L).sumOf { CategoryRules.countForCategory(entries, it) }
        assertEquals(entries.size, total, "Sum of all category counts must equal total entries")
    }
}
