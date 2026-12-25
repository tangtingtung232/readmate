package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.domain.model.FileType
import com.tangtingtung.readmate.domain.model.ReadStatus
import com.tangtingtung.readmate.domain.model.SortOrder
import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.ForAll
import net.jqwik.api.GenerationMode
import net.jqwik.api.Property
import net.jqwik.api.Provide
import net.jqwik.kotlin.api.combine
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue

/**
 * Property test: Sort is a pinned-first permutation ordered by the chosen key.
 *
 * Design Property 17: For all catalogs and sort orders, the output is a permutation
 * of the input in which every pinned entry precedes every non-pinned entry, and
 * within each group entries are ordered by the selected key.
 *
 * Validates: Requirements 14.7, 14.8
 */
class CatalogQuerySortPropertyTest {

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /** An arbitrary [SortOrder] value drawn uniformly from all enum members. */
    @Provide
    fun sortOrders(): Arbitrary<SortOrder> =
        Arbitraries.of(*SortOrder.entries.toTypedArray())

    /** An arbitrary [FileType] value drawn uniformly from all enum members. */
    @Provide
    fun fileTypes(): Arbitrary<FileType> =
        Arbitraries.of(*FileType.entries.toTypedArray())

    /**
     * A single [FileEntry] with varied fields that drive sorting:
     * - [FileEntry.isPinned]: randomly true or false
     * - [FileEntry.title]: short strings with mixed case to exercise case-insensitive sort
     * - [FileEntry.dateAdded]: varies widely to exercise RECENTLY_ADDED
     * - [FileEntry.lastOpened]: nullable to exercise LAST_OPENED (nulls last)
     * - [FileEntry.openCount]: varies to exercise MOST_OPENED
     */
    @Provide
    fun fileEntries(): Arbitrary<FileEntry> =
        combine(
            Arbitraries.longs().between(1L, 100_000L),          // id
            Arbitraries.of(true, false),                              // isPinned
            Arbitraries.strings()
                .withCharRange('a', 'z')
                .withCharRange('A', 'Z')
                .ofMinLength(0).ofMaxLength(16),                 // title
            Arbitraries.longs().between(0L, 1_000_000L),        // dateAdded
            Arbitraries.longs().between(0L, 1_000_000L).flatMap { v -> Arbitraries.of<Long?>(null, v, v, v) }, // lastOpened (30% null)
            Arbitraries.integers().between(0, 1_000),            // openCount
            fileTypes(),                                         // fileType
        ) { id, pinned, title, dateAdded, lastOpened, openCount, fileType ->
            FileEntry(
                id = id,
                title = title,
                originalFileName = "file-$id",
                uri = "content://fake/$id",
                mimeType = "application/pdf",
                fileType = fileType,
                sizeBytes = null,
                categoryId = 1L,
                isFavorite = false,
                isPinned = pinned,
                readStatus = ReadStatus.UNREAD,
                note = "",
                dateAdded = dateAdded,
                lastOpened = lastOpened,
                openCount = openCount,
                thumbnailPath = null,
                broken = false,
            )
        }

    /** A list of 0–20 [FileEntry] instances. */
    @Provide
    fun fileEntryLists(): Arbitrary<List<FileEntry>> =
        fileEntries().list().ofMinSize(0).ofMaxSize(20)

    // ── Property 17: Sort is a pinned-first permutation ───────────────────────

    /**
     * Property 17 (permutation) — the sorted result contains exactly the same
     * elements as the input (same entries, same count, nothing added or removed).
     *
     * Validates: Requirements 14.7, 14.8
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun sortedResultIsPermutationOfInput(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
        @ForAll("sortOrders") order: SortOrder,
    ) {
        val result = CatalogQuery.sorted(entries, order)

        assertEquals(
            entries.size,
            result.size,
            "sorted($order) must return a list of the same size as the input",
        )

        // Every input entry must appear in the output the same number of times.
        val inputCounts = entries.groupingBy { it }.eachCount()
        val resultCounts = result.groupingBy { it }.eachCount()
        assertEquals(
            inputCounts,
            resultCounts,
            "sorted($order) must be a permutation: every entry must appear the same number of times",
        )
    }

    /**
     * Property 17 (pinned-first) — in the sorted result, every pinned entry
     * appears before every non-pinned entry.
     *
     * Validates: Requirement 14.8
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun sortedResultHasPinnedEntriesFirst(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
        @ForAll("sortOrders") order: SortOrder,
    ) {
        val result = CatalogQuery.sorted(entries, order)

        // Find the last index of a pinned entry and the first index of a non-pinned entry.
        val lastPinnedIndex = result.indexOfLast { it.isPinned }
        val firstUnpinnedIndex = result.indexOfFirst { !it.isPinned }

        // If both groups are present, every pinned entry must come before every non-pinned one.
        if (lastPinnedIndex != -1 && firstUnpinnedIndex != -1) {
            assertTrue(
                lastPinnedIndex < firstUnpinnedIndex,
                "sorted($order) must place all pinned entries before all non-pinned entries: " +
                    "last pinned at index $lastPinnedIndex, first unpinned at index $firstUnpinnedIndex",
            )
        }
    }

    /**
     * Property 17 (within-group order: NAME_ASC) — within each pin group the entries
     * are ordered by title ascending, case-insensitively.
     *
     * Validates: Requirement 14.7
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun sortedNameAscOrdersEachGroupByTitle(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
    ) {
        val result = CatalogQuery.sorted(entries, SortOrder.NAME_ASC)
        assertWithinGroupOrder(result) { a, b ->
            String.CASE_INSENSITIVE_ORDER.compare(a.title, b.title) <= 0
        }
    }

    /**
     * Property 17 (within-group order: RECENTLY_ADDED) — within each pin group
     * the entries are ordered by dateAdded descending (most recent first).
     *
     * Validates: Requirement 14.7
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun sortedRecentlyAddedOrdersEachGroupByDateDesc(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
    ) {
        val result = CatalogQuery.sorted(entries, SortOrder.RECENTLY_ADDED)
        assertWithinGroupOrder(result) { a, b ->
            a.dateAdded >= b.dateAdded
        }
    }

    /**
     * Property 17 (within-group order: LAST_OPENED) — within each pin group
     * the entries are ordered by lastOpened descending with null values sorted last.
     *
     * Validates: Requirement 14.7
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun sortedLastOpenedOrdersEachGroupNullsLast(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
    ) {
        val result = CatalogQuery.sorted(entries, SortOrder.LAST_OPENED)
        assertWithinGroupOrder(result) { a, b ->
            when {
                // Both non-null: larger value must come first (descending).
                a.lastOpened != null && b.lastOpened != null -> a.lastOpened >= b.lastOpened
                // a is non-null, b is null: a is correctly before b.
                a.lastOpened != null && b.lastOpened == null -> true
                // a is null, b is non-null: a must NOT precede b (violation).
                a.lastOpened == null && b.lastOpened != null -> false
                // Both null: ordering between them is unconstrained.
                else -> true
            }
        }
    }

    /**
     * Property 17 (within-group order: MOST_OPENED) — within each pin group
     * the entries are ordered by openCount descending (highest count first).
     *
     * Validates: Requirement 14.7
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun sortedMostOpenedOrdersEachGroupByOpenCountDesc(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
    ) {
        val result = CatalogQuery.sorted(entries, SortOrder.MOST_OPENED)
        assertWithinGroupOrder(result) { a, b ->
            a.openCount >= b.openCount
        }
    }

    /**
     * Property 17 (combined: permutation + pinned-first + within-group order) —
     * all three aspects hold simultaneously for all sort orders.
     *
     * This is the core Design Property 17 assertion run across all sort orders.
     *
     * Validates: Requirements 14.7, 14.8
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun sortedSatisfiesDesignProperty17(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
        @ForAll("sortOrders") order: SortOrder,
    ) {
        val result = CatalogQuery.sorted(entries, order)

        // 1. Permutation: same size and same multiset of entries.
        assertEquals(entries.size, result.size, "Result must be the same size as input")
        assertEquals(
            entries.groupingBy { it }.eachCount(),
            result.groupingBy { it }.eachCount(),
            "Result must contain the same entries as input (permutation check)",
        )

        // 2. Pinned-first: no non-pinned entry appears before a pinned entry.
        for (i in result.indices) {
            for (j in i + 1 until result.size) {
                val earlier = result[i]
                val later = result[j]
                if (!earlier.isPinned && later.isPinned) {
                    throw AssertionError(
                        "sorted($order): non-pinned entry at index $i (id=${earlier.id}) " +
                            "precedes pinned entry at index $j (id=${later.id})",
                    )
                }
            }
        }

        // 3. Within-group ordering by the chosen key.
        val pinnedGroup = result.filter { it.isPinned }
        val unpinnedGroup = result.filter { !it.isPinned }

        fun assertGroupOrdered(group: List<FileEntry>, label: String) {
            for (i in 0 until group.size - 1) {
                val a = group[i]
                val b = group[i + 1]
                val inOrder = when (order) {
                    SortOrder.NAME_ASC ->
                        String.CASE_INSENSITIVE_ORDER.compare(a.title, b.title) <= 0
                    SortOrder.RECENTLY_ADDED ->
                        a.dateAdded >= b.dateAdded
                    SortOrder.LAST_OPENED ->
                        when {
                            a.lastOpened != null && b.lastOpened != null -> a.lastOpened >= b.lastOpened
                            a.lastOpened != null && b.lastOpened == null -> true
                            a.lastOpened == null && b.lastOpened != null -> false
                            else -> true // both null, unconstrained
                        }
                    SortOrder.MOST_OPENED ->
                        a.openCount >= b.openCount
                }
                assertTrue(
                    inOrder,
                    "sorted($order): $label group out of order at indices $i/${ i + 1} — " +
                        "entry[i]=(id=${a.id}, title=${a.title}, dateAdded=${a.dateAdded}, " +
                        "lastOpened=${a.lastOpened}, openCount=${a.openCount}) should precede " +
                        "entry[i+1]=(id=${b.id}, title=${b.title}, dateAdded=${b.dateAdded}, " +
                        "lastOpened=${b.lastOpened}, openCount=${b.openCount})",
                )
            }
        }

        assertGroupOrdered(pinnedGroup, "pinned")
        assertGroupOrdered(unpinnedGroup, "non-pinned")
    }

    // ── Edge cases ────────────────────────────────────────────────────────────

    /**
     * An empty input produces an empty output for every sort order.
     *
     * Validates: Requirements 14.7, 14.8
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun sortedEmptyListIsEmpty(
        @ForAll("sortOrders") order: SortOrder,
    ) {
        val result = CatalogQuery.sorted(emptyList(), order)
        assertTrue(result.isEmpty(), "sorted($order) on an empty list must return an empty list")
    }

    /**
     * A list of only pinned entries remains a permutation and all entries are pinned.
     *
     * Validates: Requirement 14.8
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun sortedAllPinnedEntriesPreservesPinnedGroup(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
        @ForAll("sortOrders") order: SortOrder,
    ) {
        // Force all entries to be pinned.
        val allPinned = entries.map { it.copy(isPinned = true) }
        val result = CatalogQuery.sorted(allPinned, order)

        // All results must still be pinned.
        assertTrue(
            result.all { it.isPinned },
            "sorted($order): all pinned input → all pinned output",
        )
        // Size is preserved.
        assertEquals(allPinned.size, result.size, "Size must be preserved")
    }

    /**
     * A list of only non-pinned entries remains a permutation and all entries are non-pinned.
     *
     * Validates: Requirement 14.8
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun sortedAllUnpinnedEntriesPreservesUnpinnedGroup(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
        @ForAll("sortOrders") order: SortOrder,
    ) {
        val allUnpinned = entries.map { it.copy(isPinned = false) }
        val result = CatalogQuery.sorted(allUnpinned, order)

        assertTrue(
            result.none { it.isPinned },
            "sorted($order): all non-pinned input → all non-pinned output",
        )
        assertEquals(allUnpinned.size, result.size, "Size must be preserved")
    }

    // ── Helper functions ──────────────────────────────────────────────────────

    /**
     * Asserts that for each consecutive pair within each pin group, [inOrder] holds.
     *
     * The result is split into the pinned group (entries where [FileEntry.isPinned] is true)
     * and the non-pinned group, preserving their relative positions from [result]. Then for
     * each consecutive pair (a, b) in each group, [inOrder](a, b) must be true.
     */
    private fun assertWithinGroupOrder(
        result: List<FileEntry>,
        inOrder: (FileEntry, FileEntry) -> Boolean,
    ) {
        val pinnedGroup = result.filter { it.isPinned }
        val unpinnedGroup = result.filter { !it.isPinned }

        for (group in listOf(pinnedGroup, unpinnedGroup)) {
            for (i in 0 until group.size - 1) {
                assertTrue(
                    inOrder(group[i], group[i + 1]),
                    "Within-group ordering violated between index $i (id=${group[i].id}) " +
                        "and index ${i + 1} (id=${group[i + 1].id})",
                )
            }
        }
    }
}
