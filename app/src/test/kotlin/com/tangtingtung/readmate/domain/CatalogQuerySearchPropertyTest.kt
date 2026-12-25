package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.domain.model.FileType
import com.tangtingtung.readmate.domain.model.ReadStatus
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
 * Property test: Search matches title or note case-insensitively.
 *
 * Design Property 15: For all catalogs and queries, an entry is in the
 * search result exactly when the query is a case-insensitive substring of
 * its title or its note.
 *
 * Validates: Requirements 14.4
 */
class CatalogQuerySearchPropertyTest {

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /**
     * Generates arbitrary text strings (title / note / query candidates).
     * Includes lowercase, uppercase, digits, and spaces so that case-folding
     * edge cases are exercised.
     */
    @Provide
    fun textStrings(): Arbitrary<String> =
        Arbitraries.strings()
            .withCharRange('a', 'z')
            .withCharRange('A', 'Z')
            .withCharRange('0', '9')
            .ofMinLength(0).ofMaxLength(24)

    /** Non-empty text strings — used as substrings that will definitely match. */
    @Provide
    fun nonEmptyTextStrings(): Arbitrary<String> =
        Arbitraries.strings()
            .withCharRange('a', 'z')
            .withCharRange('A', 'Z')
            .ofMinLength(1).ofMaxLength(16)

    /** An arbitrary [FileType] value. */
    @Provide
    fun fileTypes(): Arbitrary<FileType> =
        Arbitraries.of(*FileType.entries.toTypedArray())

    /** A single [FileEntry] with randomly generated title and note. */
    @Provide
    fun fileEntries(): Arbitrary<FileEntry> =
        combine(
            Arbitraries.longs().between(1L, 10_000L),   // id
            textStrings(),                               // title
            textStrings(),                               // note
            fileTypes(),                                 // fileType
        ) { id, title, note, fileType ->
            FileEntry(
                id = id,
                title = title,
                originalFileName = "file.pdf",
                uri = "content://fake/$id",
                mimeType = "application/pdf",
                fileType = fileType,
                sizeBytes = null,
                categoryId = 1L,
                isFavorite = false,
                isPinned = false,
                readStatus = ReadStatus.UNREAD,
                note = note,
                dateAdded = 0L,
                lastOpened = null,
                openCount = 0,
                thumbnailPath = null,
                broken = false,
            )
        }

    /** A list of 0–15 [FileEntry] instances. */
    @Provide
    fun fileEntryLists(): Arbitrary<List<FileEntry>> =
        fileEntries().list().ofMinSize(0).ofMaxSize(15)

    /** Search queries: a mix of empty strings and non-empty strings. */
    @Provide
    fun searchQueries(): Arbitrary<String> =
        Arbitraries.integers().between(0, 3).flatMap { kind ->
            when (kind) {
                0 -> Arbitraries.just("")
                1 -> nonEmptyTextStrings()
                2 -> nonEmptyTextStrings().map { it.uppercase() }
                else -> nonEmptyTextStrings().map { it.lowercase() }
            }
        }

    // ── Property 15: Search matches exactly the right entries ─────────────────

    /**
     * Property 15 — an entry is in the result exactly when the query is a
     * case-insensitive substring of its title or its note.
     *
     * Also verifies that an empty query returns every entry unchanged.
     *
     * Validates: Requirements 14.4
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun searchMatchesTitleOrNoteCaseInsensitively(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
        @ForAll("searchQueries") query: String,
    ) {
        val result = CatalogQuery.search(entries, query)

        if (query.isEmpty()) {
            // Empty query must return all entries unchanged (same list, same order).
            assertEquals(
                entries,
                result,
                "An empty query must return all entries unchanged",
            )
            return
        }

        val lowerQuery = query.lowercase()

        // Every entry in the result must match the query in title or note.
        for (entry in result) {
            val matchesTitle = entry.title.lowercase().contains(lowerQuery)
            val matchesNote = entry.note.lowercase().contains(lowerQuery)
            assertTrue(
                matchesTitle || matchesNote,
                "Entry id=${entry.id} in result does not match query \"$query\": " +
                    "title=\"${entry.title}\", note=\"${entry.note}\"",
            )
        }

        // Every entry that matches the query must be in the result.
        for (entry in entries) {
            val matchesTitle = entry.title.lowercase().contains(lowerQuery)
            val matchesNote = entry.note.lowercase().contains(lowerQuery)
            if (matchesTitle || matchesNote) {
                assertTrue(
                    entry in result,
                    "Entry id=${entry.id} matches query \"$query\" but was absent from result: " +
                        "title=\"${entry.title}\", note=\"${entry.note}\"",
                )
            }
        }

        // The result count must equal the number of matching entries in the input.
        val expectedCount = entries.count { entry ->
            entry.title.lowercase().contains(lowerQuery) ||
                entry.note.lowercase().contains(lowerQuery)
        }
        assertEquals(
            expectedCount,
            result.size,
            "Result size must equal the count of matching entries for query \"$query\"",
        )
    }

    // ── Property: empty query is identity ─────────────────────────────────────

    /**
     * An empty query always returns all entries, even when the catalog is non-empty.
     *
     * Validates: Requirements 14.4 (edge case: empty query = no filtering)
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun emptyQueryReturnsAllEntries(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
    ) {
        val result = CatalogQuery.search(entries, "")
        assertEquals(entries, result, "Empty query must return the full entry list unchanged")
    }

    // ── Property: exact title match is always included ─────────────────────────

    /**
     * When the query equals an entry's title exactly (case-insensitively),
     * that entry must always appear in the result.
     *
     * Validates: Requirements 14.4 (title match)
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun exactTitleMatchIsAlwaysIncluded(
        @ForAll("fileEntryLists") others: List<FileEntry>,
        @ForAll("nonEmptyTextStrings") title: String,
    ) {
        // Create a target entry whose title is exactly `title`.
        val target = FileEntry(
            id = 99_999L,
            title = title,
            originalFileName = "target.pdf",
            uri = "content://fake/target",
            mimeType = "application/pdf",
            fileType = FileType.PDF,
            categoryId = 1L,
            dateAdded = 0L,
        )
        val catalog = others + target

        // Query with the title's uppercase variant to exercise case-folding.
        val result = CatalogQuery.search(catalog, title.uppercase())

        assertTrue(
            target in result,
            "Target entry with title=\"$title\" must be in results when query=\"${title.uppercase()}\"",
        )
    }

    // ── Property: exact note match is always included ──────────────────────────

    /**
     * When the query equals an entry's note exactly (case-insensitively),
     * that entry must always appear in the result.
     *
     * Validates: Requirements 14.4 (note match)
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun exactNoteMatchIsAlwaysIncluded(
        @ForAll("fileEntryLists") others: List<FileEntry>,
        @ForAll("nonEmptyTextStrings") note: String,
    ) {
        // Create a target entry whose note is exactly `note` and title does not contain the note.
        val target = FileEntry(
            id = 88_888L,
            title = "untitled",
            originalFileName = "noted.pdf",
            uri = "content://fake/noted",
            mimeType = "application/pdf",
            fileType = FileType.PDF,
            categoryId = 1L,
            dateAdded = 0L,
            note = note,
        )
        val catalog = others + target

        // Query with the note's lowercase variant.
        val result = CatalogQuery.search(catalog, note.lowercase())

        assertTrue(
            target in result,
            "Target entry with note=\"$note\" must be in results when query=\"${note.lowercase()}\"",
        )
    }

    // ── Property: non-matching entry is never included ─────────────────────────

    /**
     * An entry whose title and note do not contain the query must never appear
     * in the result.
     *
     * Constructs a deliberately non-matching entry by using a title/note of
     * digits only and a query of letters only (and vice versa).
     *
     * Validates: Requirements 14.4 (exclusion of non-matches)
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun nonMatchingEntryIsNeverIncluded(
        @ForAll("fileEntryLists") others: List<FileEntry>,
    ) {
        // Entry with purely numeric title and note.
        val numericEntry = FileEntry(
            id = 77_777L,
            title = "12345678",
            originalFileName = "nums.pdf",
            uri = "content://fake/nums",
            mimeType = "application/pdf",
            fileType = FileType.PDF,
            categoryId = 1L,
            dateAdded = 0L,
            note = "00000",
        )
        val catalog = others + numericEntry

        // Query of only letters — cannot appear in a purely numeric title/note.
        val query = "alphabetical"
        val result = CatalogQuery.search(catalog, query)

        assertTrue(
            numericEntry !in result,
            "Entry with numeric-only title and note must not match a letter-only query",
        )
    }
}
