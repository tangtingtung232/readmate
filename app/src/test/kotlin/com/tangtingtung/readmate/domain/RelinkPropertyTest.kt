package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.domain.model.FileType
import com.tangtingtung.readmate.domain.model.ReadStatus
import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.Example
import net.jqwik.api.ForAll
import net.jqwik.api.GenerationMode
import net.jqwik.api.Property
import net.jqwik.api.Provide
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse

/**
 * Property-based tests for [EntryRelink.relink].
 *
 * Covers Design Property 9:
 *   For all broken entries and any replacement URI, the relinked entry keeps
 *   title, categoryId, isFavorite, readStatus, and note unchanged, sets uri
 *   to the replacement, and sets broken=false.
 *
 * **Validates: Requirements 4.3, 4.4**
 */
class RelinkPropertyTest {

    // ── Arbitrary providers ───────────────────────────────────────────────────

    @Provide
    fun brokenFileEntries(): Arbitrary<FileEntry> {
        val idArb = Arbitraries.longs().between(1L, Long.MAX_VALUE)
        val titleArb = Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(32)
        val fileNameArb = titleArb.map { "$it.pdf" }
        val uriArb = Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(16)
            .map { "content://stale/$it" }
        val fileTypeArb = Arbitraries.of(*FileType.values())
        val readStatusArb = Arbitraries.of(*ReadStatus.values())
        val categoryIdArb = Arbitraries.longs().between(1L, 1_000L)
        val isFavoriteArb = Arbitraries.of(true, false)
        val isPinnedArb = Arbitraries.of(true, false)
        val noteArb = Arbitraries.strings().ofMinLength(0).ofMaxLength(64)
        val sizeArb: Arbitrary<Long?> = Arbitraries.longs().between(0L, 100_000_000L).injectNull(0.3)
        val lastOpenedArb: Arbitrary<Long?> = Arbitraries.longs()
            .between(1_000_000_000_000L, 2_000_000_000_000L)
            .injectNull(0.3)
        val openCountArb = Arbitraries.integers().between(0, 10_000)

        return idArb.flatMap { id ->
            titleArb.flatMap { title ->
                fileNameArb.flatMap { fileName ->
                    uriArb.flatMap { uri ->
                        fileTypeArb.flatMap { fileType ->
                            readStatusArb.flatMap { readStatus ->
                                categoryIdArb.flatMap { categoryId ->
                                    isFavoriteArb.flatMap { isFavorite ->
                                        isPinnedArb.flatMap { isPinned ->
                                            noteArb.flatMap { note ->
                                                sizeArb.flatMap { sizeBytes ->
                                                    lastOpenedArb.flatMap { lastOpened ->
                                                        openCountArb.map { openCount ->
                                                            FileEntry(
                                                                id = id,
                                                                title = title,
                                                                originalFileName = fileName,
                                                                uri = uri,
                                                                mimeType = "application/pdf",
                                                                fileType = fileType,
                                                                sizeBytes = sizeBytes,
                                                                categoryId = categoryId,
                                                                isFavorite = isFavorite,
                                                                isPinned = isPinned,
                                                                readStatus = readStatus,
                                                                note = note,
                                                                dateAdded = 1_600_000_000_000L,
                                                                lastOpened = lastOpened,
                                                                openCount = openCount,
                                                                thumbnailPath = null,
                                                                broken = true,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Provide
    fun replacementUris(): Arbitrary<String> =
        Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(32)
            .map { "content://replacement/$it" }

    // ── Property: organizing fields preserved and broken cleared ──────────────

    /**
     * Design Property 9 — Relink preserves organizing fields and clears broken state.
     *
     * For all broken entries and any replacement URI:
     * - title is unchanged
     * - categoryId is unchanged
     * - isFavorite is unchanged
     * - readStatus is unchanged
     * - note is unchanged
     * - uri equals the replacement URI
     * - broken is false
     *
     * **Validates: Requirements 4.3, 4.4**
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun relinkPreservesOrganizingFieldsAndClearsBrokenState(
        @ForAll("brokenFileEntries") entry: FileEntry,
        @ForAll("replacementUris") replacementUri: String,
    ) {
        val result = EntryRelink.relink(entry, replacementUri)

        // Organizing fields must be preserved (Requirement 4.3)
        assertEquals(entry.title, result.title,
            "title must be preserved after relink")
        assertEquals(entry.categoryId, result.categoryId,
            "categoryId must be preserved after relink")
        assertEquals(entry.isFavorite, result.isFavorite,
            "isFavorite must be preserved after relink")
        assertEquals(entry.readStatus, result.readStatus,
            "readStatus must be preserved after relink")
        assertEquals(entry.note, result.note,
            "note must be preserved after relink")

        // URI must point to the replacement (Requirement 4.4)
        assertEquals(replacementUri, result.uri,
            "uri must equal the replacement URI after relink")

        // Broken state must be cleared (Requirement 4.4)
        assertFalse(result.broken,
            "broken must be false after relink")
    }

    // ── Edge-case @Example tests ──────────────────────────────────────────────

    private fun brokenEntry() = FileEntry(
        id = 1L,
        title = "My Document",
        originalFileName = "document.pdf",
        uri = "content://stale/abc",
        mimeType = "application/pdf",
        fileType = FileType.PDF,
        categoryId = 42L,
        isFavorite = true,
        isPinned = false,
        readStatus = ReadStatus.READING,
        note = "Chapter 3 is excellent",
        dateAdded = 1_600_000_000_000L,
        lastOpened = 1_700_000_000_000L,
        openCount = 5,
        broken = true,
    )

    @Example
    fun relinkUpdateUriToReplacement() {
        val entry = brokenEntry()
        val replacement = "content://replacement/xyz"

        val result = EntryRelink.relink(entry, replacement)

        assertEquals(replacement, result.uri, "uri must be updated to the replacement")
    }

    @Example
    fun relinkClearsBrokenFlag() {
        val entry = brokenEntry()

        val result = EntryRelink.relink(entry, "content://replacement/xyz")

        assertFalse(result.broken, "broken must be cleared to false")
    }

    @Example
    fun relinkPreservesTitle() {
        val entry = brokenEntry().copy(title = "Important Notes")

        val result = EntryRelink.relink(entry, "content://replacement/new")

        assertEquals("Important Notes", result.title, "title must remain unchanged")
    }

    @Example
    fun relinkPreservesCategoryId() {
        val entry = brokenEntry().copy(categoryId = 99L)

        val result = EntryRelink.relink(entry, "content://replacement/new")

        assertEquals(99L, result.categoryId, "categoryId must remain unchanged")
    }

    @Example
    fun relinkPreservesIsFavorite() {
        val entry = brokenEntry().copy(isFavorite = true)

        val result = EntryRelink.relink(entry, "content://replacement/new")

        assertEquals(true, result.isFavorite, "isFavorite must remain true")
    }

    @Example
    fun relinkPreservesReadStatus() {
        val entry = brokenEntry().copy(readStatus = ReadStatus.FINISHED)

        val result = EntryRelink.relink(entry, "content://replacement/new")

        assertEquals(ReadStatus.FINISHED, result.readStatus, "readStatus must remain FINISHED")
    }

    @Example
    fun relinkPreservesNote() {
        val entry = brokenEntry().copy(note = "Some important annotation")

        val result = EntryRelink.relink(entry, "content://replacement/new")

        assertEquals("Some important annotation", result.note, "note must remain unchanged")
    }
}
