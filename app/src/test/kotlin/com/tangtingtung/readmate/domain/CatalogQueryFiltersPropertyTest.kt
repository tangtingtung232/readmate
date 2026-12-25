package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.domain.model.FileType
import com.tangtingtung.readmate.domain.model.ReadStatus
import com.tangtingtung.readmate.domain.model.TypeFilter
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
 * Property test: Filters select exactly the matching entries, including the category view.
 *
 * Design Property 16: For all catalogs, the type filter yields exactly the entries whose
 * file type is in the selected group (All yields all), and the read-status filter yields
 * exactly the entries whose status matches the selection (All yields all); the category
 * view yields exactly the entries in that category.
 *
 * Validates: Requirements 14.3, 14.5, 14.6
 */
class CatalogQueryFiltersPropertyTest {

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * The file types that [TypeFilter.DOCUMENTS] covers, mirroring the production constant.
     */
    private val documentTypes = setOf(
        FileType.WORD,
        FileType.EXCEL,
        FileType.POWERPOINT,
        FileType.EPUB,
        FileType.TEXT,
    )

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /** An arbitrary [FileType] value drawn uniformly from all enum members. */
    @Provide
    fun fileTypes(): Arbitrary<FileType> =
        Arbitraries.of(*FileType.entries.toTypedArray())

    /** An arbitrary [ReadStatus] value drawn uniformly from all enum members. */
    @Provide
    fun readStatuses(): Arbitrary<ReadStatus> =
        Arbitraries.of(*ReadStatus.entries.toTypedArray())

    /** An arbitrary [TypeFilter] value drawn uniformly from all enum members. */
    @Provide
    fun typeFilters(): Arbitrary<TypeFilter> =
        Arbitraries.of(*TypeFilter.entries.toTypedArray())

    /** A nullable [ReadStatus]: null represents the "All" selection. */
    @Provide
    fun nullableReadStatuses(): Arbitrary<ReadStatus?> =
        Arbitraries.of(null, ReadStatus.UNREAD, ReadStatus.READING, ReadStatus.FINISHED)

    /** A category id drawn from a small range so that category collisions arise naturally. */
    @Provide
    fun categoryIds(): Arbitrary<Long> =
        Arbitraries.longs().between(1L, 5L)

    /** A single [FileEntry] with randomly chosen type, status, and category. */
    @Provide
    fun fileEntries(): Arbitrary<FileEntry> =
        combine(
            Arbitraries.longs().between(1L, 100_000L),  // id
            fileTypes(),                                 // fileType
            readStatuses(),                              // readStatus
            categoryIds(),                               // categoryId
        ) { id, fileType, readStatus, categoryId ->
            FileEntry(
                id = id,
                title = "entry-$id",
                originalFileName = "file-$id.pdf",
                uri = "content://fake/$id",
                mimeType = "application/pdf",
                fileType = fileType,
                sizeBytes = null,
                categoryId = categoryId,
                isFavorite = false,
                isPinned = false,
                readStatus = readStatus,
                note = "",
                dateAdded = id,
                lastOpened = null,
                openCount = 0,
                thumbnailPath = null,
                broken = false,
            )
        }

    /** A list of 0–20 [FileEntry] instances. */
    @Provide
    fun fileEntryLists(): Arbitrary<List<FileEntry>> =
        fileEntries().list().ofMinSize(0).ofMaxSize(20)

    // ── Property 16a: Type filter selects exactly the matching entries ─────────

    /**
     * Property 16a — [CatalogQuery.applyTypeFilter] returns exactly the entries
     * whose [FileEntry.fileType] falls in the group defined by the given [TypeFilter]:
     * - ALL        → all entries
     * - PDF        → fileType == PDF
     * - DOCUMENTS  → fileType in {WORD, EXCEL, POWERPOINT, EPUB, TEXT}
     * - VIDEO      → fileType == VIDEO
     * - AUDIO      → fileType == AUDIO
     *
     * Validates: Requirements 14.5
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun typeFilterSelectsExactlyMatchingEntries(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
        @ForAll("typeFilters") filter: TypeFilter,
    ) {
        val result = CatalogQuery.applyTypeFilter(entries, filter)

        // Build the expected set from the reference predicate.
        val expected = entries.filter { entry ->
            when (filter) {
                TypeFilter.ALL -> true
                TypeFilter.PDF -> entry.fileType == FileType.PDF
                TypeFilter.DOCUMENTS -> entry.fileType in documentTypes
                TypeFilter.VIDEO -> entry.fileType == FileType.VIDEO
                TypeFilter.AUDIO -> entry.fileType == FileType.AUDIO
            }
        }

        // The result must equal the expected list element-by-element and in order.
        assertEquals(
            expected,
            result,
            "applyTypeFilter($filter) must return exactly the entries matching the filter",
        )
    }

    /**
     * Property 16a (totality check) — every entry in the result must satisfy the filter
     * predicate, and every entry that satisfies it must appear in the result.
     *
     * This runs the two-direction membership check explicitly for extra clarity.
     *
     * Validates: Requirements 14.5
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun typeFilterResultContainsOnlyMatchingEntries(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
        @ForAll("typeFilters") filter: TypeFilter,
    ) {
        val result = CatalogQuery.applyTypeFilter(entries, filter)
        val resultSet = result.toSet()

        // Every result entry must match the filter.
        for (entry in result) {
            val matches = when (filter) {
                TypeFilter.ALL -> true
                TypeFilter.PDF -> entry.fileType == FileType.PDF
                TypeFilter.DOCUMENTS -> entry.fileType in documentTypes
                TypeFilter.VIDEO -> entry.fileType == FileType.VIDEO
                TypeFilter.AUDIO -> entry.fileType == FileType.AUDIO
            }
            assertTrue(
                matches,
                "Entry id=${entry.id} fileType=${entry.fileType} is in result but does not match filter=$filter",
            )
        }

        // Every entry that matches the filter must be in the result.
        for (entry in entries) {
            val matches = when (filter) {
                TypeFilter.ALL -> true
                TypeFilter.PDF -> entry.fileType == FileType.PDF
                TypeFilter.DOCUMENTS -> entry.fileType in documentTypes
                TypeFilter.VIDEO -> entry.fileType == FileType.VIDEO
                TypeFilter.AUDIO -> entry.fileType == FileType.AUDIO
            }
            if (matches) {
                assertTrue(
                    entry in resultSet,
                    "Entry id=${entry.id} fileType=${entry.fileType} matches filter=$filter but is absent from result",
                )
            }
        }
    }

    /**
     * Property 16a (ALL is identity) — [TypeFilter.ALL] must return the original list
     * unchanged, with the same elements in the same order.
     *
     * Validates: Requirements 14.5
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun typeFilterAllReturnsAllEntries(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
    ) {
        val result = CatalogQuery.applyTypeFilter(entries, TypeFilter.ALL)
        assertEquals(
            entries,
            result,
            "TypeFilter.ALL must return all entries unchanged",
        )
    }

    // ── Property 16b: Read-status filter selects exactly the matching entries ──

    /**
     * Property 16b — [CatalogQuery.applyStatusFilter] returns exactly the entries
     * whose [FileEntry.readStatus] matches [status]:
     * - null (All) → all entries
     * - UNREAD / READING / FINISHED → exactly those with the matching status
     *
     * Validates: Requirements 14.6
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun statusFilterSelectsExactlyMatchingEntries(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
        @ForAll("nullableReadStatuses") status: ReadStatus?,
    ) {
        val result = CatalogQuery.applyStatusFilter(entries, status)

        val expected = if (status == null) {
            entries
        } else {
            entries.filter { it.readStatus == status }
        }

        assertEquals(
            expected,
            result,
            "applyStatusFilter(status=$status) must return exactly the entries matching the status",
        )
    }

    /**
     * Property 16b (totality check) — every entry in the result must carry the requested
     * status, and every entry with that status must appear in the result.
     *
     * Validates: Requirements 14.6
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun statusFilterResultContainsOnlyMatchingEntries(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
        @ForAll("nullableReadStatuses") status: ReadStatus?,
    ) {
        val result = CatalogQuery.applyStatusFilter(entries, status)
        val resultSet = result.toSet()

        if (status == null) {
            // null means "All" — result must be the full list.
            assertEquals(
                entries,
                result,
                "applyStatusFilter(null) must return all entries unchanged",
            )
            return
        }

        // Every result entry must have the requested status.
        for (entry in result) {
            assertEquals(
                status,
                entry.readStatus,
                "Entry id=${entry.id} readStatus=${entry.readStatus} is in result but does not match status=$status",
            )
        }

        // Every entry with the matching status must be in the result.
        for (entry in entries) {
            if (entry.readStatus == status) {
                assertTrue(
                    entry in resultSet,
                    "Entry id=${entry.id} readStatus=${entry.readStatus} matches status=$status but is absent from result",
                )
            }
        }
    }

    /**
     * Property 16b (null is identity) — a null status must return the original list
     * unchanged, with the same elements in the same order.
     *
     * Validates: Requirements 14.6
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun statusFilterNullReturnsAllEntries(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
    ) {
        val result = CatalogQuery.applyStatusFilter(entries, null)
        assertEquals(
            entries,
            result,
            "applyStatusFilter(null) must return all entries unchanged",
        )
    }

    // ── Property 16c: Category view yields exactly the entries in that category ─

    /**
     * Property 16c — [CatalogQuery.filterByCategory] returns exactly the entries
     * whose [FileEntry.categoryId] equals the given [categoryId].
     *
     * Validates: Requirements 14.3
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun categoryViewSelectsExactlyMatchingEntries(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
        @ForAll("categoryIds") categoryId: Long,
    ) {
        val result = CatalogQuery.filterByCategory(entries, categoryId)

        val expected = entries.filter { it.categoryId == categoryId }

        assertEquals(
            expected,
            result,
            "filterByCategory($categoryId) must return exactly the entries in that category",
        )
    }

    /**
     * Property 16c (totality check) — every entry in the result must carry the requested
     * categoryId, and every entry with that categoryId must appear in the result.
     *
     * Validates: Requirements 14.3
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun categoryViewResultContainsOnlyMatchingEntries(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
        @ForAll("categoryIds") categoryId: Long,
    ) {
        val result = CatalogQuery.filterByCategory(entries, categoryId)
        val resultSet = result.toSet()

        // Every result entry must belong to the requested category.
        for (entry in result) {
            assertEquals(
                categoryId,
                entry.categoryId,
                "Entry id=${entry.id} categoryId=${entry.categoryId} is in result but does not match categoryId=$categoryId",
            )
        }

        // Every entry in the requested category must be in the result.
        for (entry in entries) {
            if (entry.categoryId == categoryId) {
                assertTrue(
                    entry in resultSet,
                    "Entry id=${entry.id} categoryId=${entry.categoryId} matches categoryId=$categoryId but is absent from result",
                )
            }
        }
    }

    /**
     * Property 16c (unknown category yields empty) — filtering by a categoryId that no
     * entry carries must return an empty list, never null or a partial result.
     *
     * Validates: Requirements 14.3
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun categoryViewForUnknownCategoryIsEmpty(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
    ) {
        // categoryId 999_999L is outside the generated range (1–5), so no entry can match.
        val absentId = 999_999L
        val result = CatalogQuery.filterByCategory(entries, absentId)
        assertTrue(
            result.isEmpty(),
            "filterByCategory with an absent categoryId must return an empty list",
        )
    }

    // ── Composed filter: type AND status ──────────────────────────────────────

    /**
     * Property 16 (composed) — composing a type filter and a status filter is equivalent
     * to filtering independently and intersecting the results.
     *
     * This verifies that the two filter functions are independent and compose correctly,
     * which is required by the Collection screen (requirements 14.5 and 14.6 applied together).
     *
     * Validates: Requirements 14.5, 14.6
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun composedTypeAndStatusFiltersAreIndependent(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
        @ForAll("typeFilters") typeFilter: TypeFilter,
        @ForAll("nullableReadStatuses") statusFilter: ReadStatus?,
    ) {
        // Apply both filters in sequence.
        val sequential = CatalogQuery.applyStatusFilter(
            CatalogQuery.applyTypeFilter(entries, typeFilter),
            statusFilter,
        )

        // Build the expected result by applying both predicates independently.
        val expected = entries.filter { entry ->
            val matchesType = when (typeFilter) {
                TypeFilter.ALL -> true
                TypeFilter.PDF -> entry.fileType == FileType.PDF
                TypeFilter.DOCUMENTS -> entry.fileType in documentTypes
                TypeFilter.VIDEO -> entry.fileType == FileType.VIDEO
                TypeFilter.AUDIO -> entry.fileType == FileType.AUDIO
            }
            val matchesStatus = statusFilter == null || entry.readStatus == statusFilter
            matchesType && matchesStatus
        }

        assertEquals(
            expected,
            sequential,
            "Composing applyTypeFilter($typeFilter) then applyStatusFilter($statusFilter) must " +
                "yield the same result as applying both predicates directly",
        )
    }
}
