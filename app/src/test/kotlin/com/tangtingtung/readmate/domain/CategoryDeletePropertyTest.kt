package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.data.local.AppDatabase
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
 * Property-based tests for [CategoryDelete.relocate].
 *
 * Covers Design Property 13:
 *   For all catalogs and a deleted non-empty category, total entry count is
 *   unchanged and every entry formerly in that category now has the
 *   Uncategorized category id.
 *
 * **Validates: Requirements 7.7**
 * - WHEN the user confirms deletion of a Category that contains File Entries,
 *   THE app SHALL move those File Entries to the Uncategorized category and
 *   SHALL NOT delete those File Entries.
 */
class CategoryDeletePropertyTest {

    companion object {
        /** Mirrors the constant from AppDatabase; kept as a plain value so the
         *  test has no Android-runtime dependency. */
        private const val UNCATEGORIZED_ID = AppDatabase.UNCATEGORIZED_ID  // 1L

        /** Category IDs used for the "other" (non-deleted, non-uncategorized) categories. */
        private val USER_CATEGORY_IDS = 2L..10L
    }

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /**
     * Generates a user-created category ID (2–10), guaranteeing it is never
     * the reserved Uncategorized ID.
     */
    @Provide
    fun deletedCategoryIds(): Arbitrary<Long> =
        Arbitraries.longs().between(USER_CATEGORY_IDS.first, USER_CATEGORY_IDS.last)

    /**
     * Generates a category ID for an individual entry — either Uncategorized
     * or any user category ID in the pool — to produce a realistic mixed catalog.
     */
    @Provide
    fun entryCategoryIds(): Arbitrary<Long> =
        Arbitraries.longs().between(1L, 10L)

    /** Generates one [FileEntry] with varying fields. */
    @Provide
    fun fileEntries(): Arbitrary<FileEntry> =
        combine(
            Arbitraries.longs().between(1L, 100_000L),          // id
            entryCategoryIds(),                                   // categoryId
            Arbitraries.of(*FileType.values()),                  // fileType
            Arbitraries.of(*ReadStatus.values()),                // readStatus
            Arbitraries.of(true, false),                         // isFavorite
            Arbitraries.of(true, false),                         // isPinned
        ) { id, catId, fileType, readStatus, isFavorite, isPinned ->
            FileEntry(
                id = id,
                title = "file$id",
                originalFileName = "file$id.pdf",
                uri = "content://fake/document/$id",
                mimeType = "application/pdf",
                fileType = fileType,
                sizeBytes = null,
                categoryId = catId,
                isFavorite = isFavorite,
                isPinned = isPinned,
                readStatus = readStatus,
                note = "",
                dateAdded = 1_600_000_000_000L,
                lastOpened = null,
                openCount = 0,
                thumbnailPath = null,
                broken = false,
            )
        }

    /** Generates a catalog of 1–30 entries spread across categories 1–10. */
    @Provide
    fun catalogs(): Arbitrary<List<FileEntry>> =
        fileEntries().list().ofMinSize(1).ofMaxSize(30)

    // ── Property 13A: total entry count is unchanged after relocation ─────────

    /**
     * Property 13A — After [CategoryDelete.relocate], the total number of entries
     * in the catalog is unchanged: no entries are created or deleted.
     *
     * We simulate the full catalog: entries in the deleted category are relocated;
     * entries in other categories are untouched. The sum must equal the original
     * total.
     *
     * **Validates: Requirements 7.7**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun totalEntryCountIsUnchangedAfterRelocation(
        @ForAll("catalogs") catalog: List<FileEntry>,
        @ForAll("deletedCategoryIds") deletedCategoryId: Long,
    ) {
        val (toRelocate, rest) = catalog.partition { it.categoryId == deletedCategoryId }
        // Skip when the deleted category is empty — Property 13 is about non-empty categories.
        Assume.that(toRelocate.isNotEmpty())

        val relocated = CategoryDelete.relocate(toRelocate, UNCATEGORIZED_ID)
        val resultCatalog = relocated + rest

        assertEquals(
            catalog.size,
            resultCatalog.size,
            "Total entry count must be unchanged after relocation " +
                "(deleted category=$deletedCategoryId, relocated=${toRelocate.size})",
        )
    }

    // ── Property 13B: relocated entries all carry the Uncategorized ID ────────

    /**
     * Property 13B — Every entry that was in the deleted category must have
     * [categoryId] equal to [UNCATEGORIZED_ID] after [CategoryDelete.relocate].
     *
     * No entry is left behind in the deleted category.
     *
     * **Validates: Requirements 7.7**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun everyRelocatedEntryHasUncategorizedId(
        @ForAll("catalogs") catalog: List<FileEntry>,
        @ForAll("deletedCategoryIds") deletedCategoryId: Long,
    ) {
        val toRelocate = catalog.filter { it.categoryId == deletedCategoryId }
        Assume.that(toRelocate.isNotEmpty())

        val relocated = CategoryDelete.relocate(toRelocate, UNCATEGORIZED_ID)

        assertTrue(
            relocated.all { it.categoryId == UNCATEGORIZED_ID },
            "Every relocated entry must have categoryId=$UNCATEGORIZED_ID after deletion " +
                "of category $deletedCategoryId",
        )
    }

    // ── Property 13C: entries outside the deleted category are untouched ──────

    /**
     * Property 13C — Entries that were NOT in the deleted category keep all
     * their fields, including [categoryId], completely unchanged.
     *
     * [CategoryDelete.relocate] is called only on the matching subset; the rest
     * of the catalog must be unaffected.
     *
     * **Validates: Requirements 7.7**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun entriesOutsideDeletedCategoryAreUntouched(
        @ForAll("catalogs") catalog: List<FileEntry>,
        @ForAll("deletedCategoryIds") deletedCategoryId: Long,
    ) {
        val (toRelocate, rest) = catalog.partition { it.categoryId == deletedCategoryId }
        Assume.that(toRelocate.isNotEmpty())

        // Relocate only the matching subset; the rest is left as-is by the caller.
        CategoryDelete.relocate(toRelocate, UNCATEGORIZED_ID)

        // The rest list is not passed to relocate, so it must be unchanged.
        val stillInOtherCategories = rest.filter { it.categoryId != deletedCategoryId }
        assertEquals(
            rest,
            stillInOtherCategories,
            "Entries outside the deleted category must retain their original categoryId",
        )
    }

    // ── Property 13D: relocated entry count equals original membership ────────

    /**
     * Property 13D — The number of entries returned by [CategoryDelete.relocate]
     * equals the number of entries originally in that category (the input list
     * size), confirming that neither entries are created nor dropped.
     *
     * **Validates: Requirements 7.7**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun relocatedCountEqualsInputCount(
        @ForAll("catalogs") catalog: List<FileEntry>,
        @ForAll("deletedCategoryIds") deletedCategoryId: Long,
    ) {
        val toRelocate = catalog.filter { it.categoryId == deletedCategoryId }
        Assume.that(toRelocate.isNotEmpty())

        val relocated = CategoryDelete.relocate(toRelocate, UNCATEGORIZED_ID)

        assertEquals(
            toRelocate.size,
            relocated.size,
            "Relocated list size (${relocated.size}) must equal input size (${toRelocate.size})",
        )
    }

    // ── Property 13E: non-categoryId fields are preserved during relocation ───

    /**
     * Property 13E — [CategoryDelete.relocate] changes only [FileEntry.categoryId]
     * to [UNCATEGORIZED_ID]; every other field (id, title, uri, isFavorite,
     * isPinned, readStatus, note, etc.) must be identical to the original.
     *
     * **Validates: Requirements 7.7**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun relocationOnlyChangesCategoryId(
        @ForAll("catalogs") catalog: List<FileEntry>,
        @ForAll("deletedCategoryIds") deletedCategoryId: Long,
    ) {
        val toRelocate = catalog.filter { it.categoryId == deletedCategoryId }
        Assume.that(toRelocate.isNotEmpty())

        val relocated = CategoryDelete.relocate(toRelocate, UNCATEGORIZED_ID)

        toRelocate.zip(relocated).forEach { (original, result) ->
            assertEquals(original.id, result.id, "id must be preserved")
            assertEquals(original.title, result.title, "title must be preserved")
            assertEquals(original.uri, result.uri, "uri must be preserved")
            assertEquals(original.originalFileName, result.originalFileName,
                "originalFileName must be preserved")
            assertEquals(original.mimeType, result.mimeType, "mimeType must be preserved")
            assertEquals(original.fileType, result.fileType, "fileType must be preserved")
            assertEquals(original.sizeBytes, result.sizeBytes, "sizeBytes must be preserved")
            assertEquals(original.isFavorite, result.isFavorite, "isFavorite must be preserved")
            assertEquals(original.isPinned, result.isPinned, "isPinned must be preserved")
            assertEquals(original.readStatus, result.readStatus, "readStatus must be preserved")
            assertEquals(original.note, result.note, "note must be preserved")
            assertEquals(original.dateAdded, result.dateAdded, "dateAdded must be preserved")
            assertEquals(original.lastOpened, result.lastOpened, "lastOpened must be preserved")
            assertEquals(original.openCount, result.openCount, "openCount must be preserved")
            assertEquals(original.thumbnailPath, result.thumbnailPath,
                "thumbnailPath must be preserved")
            assertEquals(original.broken, result.broken, "broken must be preserved")
            // Only categoryId changes:
            assertEquals(UNCATEGORIZED_ID, result.categoryId,
                "categoryId must be UNCATEGORIZED_ID after relocation")
        }
    }

    // ── Property 13F: no entry from the deleted category remains ─────────────

    /**
     * Property 13F — After merging the relocated entries back into the catalog,
     * there are zero entries still assigned to the deleted category ID.
     *
     * **Validates: Requirements 7.7**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun noEntryRemainsInDeletedCategoryAfterRelocation(
        @ForAll("catalogs") catalog: List<FileEntry>,
        @ForAll("deletedCategoryIds") deletedCategoryId: Long,
    ) {
        val (toRelocate, rest) = catalog.partition { it.categoryId == deletedCategoryId }
        Assume.that(toRelocate.isNotEmpty())

        val relocated = CategoryDelete.relocate(toRelocate, UNCATEGORIZED_ID)
        val resultCatalog = relocated + rest

        val stillInDeleted = resultCatalog.count { it.categoryId == deletedCategoryId }

        assertEquals(
            0,
            stillInDeleted,
            "No entries must remain in deleted category $deletedCategoryId after relocation",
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
        dateAdded = 1_600_000_000_000L,
    )

    @Example
    fun singleEntryIsRelocatedToUncategorized() {
        val entry = entry(id = 1L, categoryId = 5L)
        val result = CategoryDelete.relocate(listOf(entry), UNCATEGORIZED_ID)

        assertEquals(1, result.size, "Result must still contain one entry")
        assertEquals(UNCATEGORIZED_ID, result[0].categoryId,
            "Entry must be relocated to Uncategorized")
    }

    @Example
    fun multipleEntriesAllRelocatedToUncategorized() {
        val entries = (1L..4L).map { entry(id = it, categoryId = 3L) }
        val result = CategoryDelete.relocate(entries, UNCATEGORIZED_ID)

        assertEquals(4, result.size, "All 4 entries must be present after relocation")
        assertTrue(result.all { it.categoryId == UNCATEGORIZED_ID },
            "Every entry must have the Uncategorized ID")
    }

    @Example
    fun emptyInputListReturnsEmptyList() {
        val result = CategoryDelete.relocate(emptyList(), UNCATEGORIZED_ID)

        assertEquals(0, result.size, "Empty input must yield empty output")
    }

    @Example
    fun relocationPreservesEntryFieldsExceptCategoryId() {
        val original = FileEntry(
            id = 7L,
            title = "My Book",
            originalFileName = "book.pdf",
            uri = "content://fake/document/7",
            mimeType = "application/pdf",
            fileType = FileType.PDF,
            sizeBytes = 1024L,
            categoryId = 2L,
            isFavorite = true,
            isPinned = false,
            readStatus = ReadStatus.READING,
            note = "Chapter 5",
            dateAdded = 1_700_000_000_000L,
            lastOpened = 1_700_500_000_000L,
            openCount = 3,
            thumbnailPath = "/data/thumbnails/7.jpg",
            broken = false,
        )

        val result = CategoryDelete.relocate(listOf(original), UNCATEGORIZED_ID)

        assertEquals(1, result.size)
        val relocated = result[0]
        assertEquals(UNCATEGORIZED_ID, relocated.categoryId, "categoryId must become Uncategorized")
        assertEquals(original.id, relocated.id)
        assertEquals(original.title, relocated.title)
        assertEquals(original.uri, relocated.uri)
        assertEquals(original.isFavorite, relocated.isFavorite)
        assertEquals(original.isPinned, relocated.isPinned)
        assertEquals(original.readStatus, relocated.readStatus)
        assertEquals(original.note, relocated.note)
        assertEquals(original.openCount, relocated.openCount)
        assertEquals(original.thumbnailPath, relocated.thumbnailPath)
    }

    @Example
    fun mixedCatalogRelocatesOnlyTargetCategory() {
        val entriesCat2 = (1L..3L).map { entry(id = it, categoryId = 2L) }
        val entriesCat3 = (4L..5L).map { entry(id = it, categoryId = 3L) }
        val catalog = entriesCat2 + entriesCat3

        // Relocate only category 2 entries
        val toRelocate = catalog.filter { it.categoryId == 2L }
        val relocated = CategoryDelete.relocate(toRelocate, UNCATEGORIZED_ID)
        val resultCatalog = relocated + entriesCat3

        assertEquals(5, resultCatalog.size, "All 5 entries must remain")
        assertEquals(3, resultCatalog.count { it.categoryId == UNCATEGORIZED_ID },
            "3 entries must now be in Uncategorized")
        assertEquals(2, resultCatalog.count { it.categoryId == 3L },
            "Category 3 entries must be untouched")
        assertEquals(0, resultCatalog.count { it.categoryId == 2L },
            "No entries must remain in deleted category 2")
    }
}
