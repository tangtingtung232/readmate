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
import org.junit.jupiter.api.Assertions.assertNotEquals

/**
 * Property-based tests for [EntryToggles.togglePin] and [EntryToggles.toggleFavorite].
 *
 * Covers Design Property 18:
 *   For all entries, toggling the pin flag leaves the favorite flag unchanged,
 *   and toggling the favorite flag leaves the pin flag unchanged.
 *
 * **Validates: Requirements 15.5**
 */
class PinFavoriteTogglesPropertyTest {

    // ── Arbitrary providers ───────────────────────────────────────────────────

    @Provide
    fun fileEntries(): Arbitrary<FileEntry> {
        val idArb = Arbitraries.longs().between(1L, Long.MAX_VALUE)
        val titleArb = Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(16)
        val uriArb = Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(16)
            .map { "content://fake/$it" }
        val fileTypeArb = Arbitraries.of(*FileType.values())
        val readStatusArb = Arbitraries.of(*ReadStatus.values())
        val openCountArb = Arbitraries.integers().between(0, 10_000)
        val lastOpenedArb: Arbitrary<Long?> = Arbitraries.longs()
            .between(1_000_000_000_000L, 2_000_000_000_000L)
            .injectNull(0.3)
        val isFavoriteArb = Arbitraries.of(true, false)
        val isPinnedArb = Arbitraries.of(true, false)
        val noteArb = Arbitraries.strings().ofMinLength(0).ofMaxLength(32)
        val sizeArb: Arbitrary<Long?> = Arbitraries.longs().between(0L, 100_000_000L).injectNull(0.3)

        return idArb.flatMap { id ->
            titleArb.flatMap { title ->
                uriArb.flatMap { uri ->
                    fileTypeArb.flatMap { fileType ->
                        readStatusArb.flatMap { readStatus ->
                            openCountArb.flatMap { openCount ->
                                lastOpenedArb.flatMap { lastOpened ->
                                    isFavoriteArb.flatMap { isFavorite ->
                                        isPinnedArb.flatMap { isPinned ->
                                            noteArb.flatMap { note ->
                                                sizeArb.map { sizeBytes ->
                                                    FileEntry(
                                                        id = id,
                                                        title = title,
                                                        originalFileName = "$title.pdf",
                                                        uri = uri,
                                                        mimeType = "application/pdf",
                                                        fileType = fileType,
                                                        sizeBytes = sizeBytes,
                                                        categoryId = 1L,
                                                        isFavorite = isFavorite,
                                                        isPinned = isPinned,
                                                        readStatus = readStatus,
                                                        note = note,
                                                        dateAdded = 0L,
                                                        lastOpened = lastOpened,
                                                        openCount = openCount,
                                                        thumbnailPath = null,
                                                        broken = false,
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

    // ── Property A: togglePin flips isPinned and leaves isFavorite unchanged ──

    /**
     * Design Property 18A — togglePin flips isPinned and does NOT affect isFavorite
     * or any other field.
     *
     * **Validates: Requirements 15.5**
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun togglePinFlipsPinnedLeavingFavoriteUnchanged(
        @ForAll("fileEntries") entry: FileEntry,
    ) {
        val result = EntryToggles.togglePin(entry)

        // isPinned must be flipped
        assertNotEquals(entry.isPinned, result.isPinned,
            "togglePin must flip isPinned (was ${entry.isPinned}, should be ${!entry.isPinned})")

        // isFavorite must be unchanged
        assertEquals(entry.isFavorite, result.isFavorite,
            "togglePin must NOT change isFavorite")

        // All other fields must be preserved
        assertEquals(entry.id, result.id, "id must not change")
        assertEquals(entry.title, result.title, "title must not change")
        assertEquals(entry.originalFileName, result.originalFileName, "originalFileName must not change")
        assertEquals(entry.uri, result.uri, "uri must not change")
        assertEquals(entry.mimeType, result.mimeType, "mimeType must not change")
        assertEquals(entry.fileType, result.fileType, "fileType must not change")
        assertEquals(entry.sizeBytes, result.sizeBytes, "sizeBytes must not change")
        assertEquals(entry.categoryId, result.categoryId, "categoryId must not change")
        assertEquals(entry.readStatus, result.readStatus, "readStatus must not change")
        assertEquals(entry.note, result.note, "note must not change")
        assertEquals(entry.dateAdded, result.dateAdded, "dateAdded must not change")
        assertEquals(entry.lastOpened, result.lastOpened, "lastOpened must not change")
        assertEquals(entry.openCount, result.openCount, "openCount must not change")
        assertEquals(entry.thumbnailPath, result.thumbnailPath, "thumbnailPath must not change")
        assertEquals(entry.broken, result.broken, "broken must not change")
    }

    // ── Property B: toggleFavorite flips isFavorite and leaves isPinned unchanged

    /**
     * Design Property 18B — toggleFavorite flips isFavorite and does NOT affect isPinned
     * or any other field.
     *
     * **Validates: Requirements 15.5**
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun toggleFavoriteFlipsFavoriteLeavesPinnedUnchanged(
        @ForAll("fileEntries") entry: FileEntry,
    ) {
        val result = EntryToggles.toggleFavorite(entry)

        // isFavorite must be flipped
        assertNotEquals(entry.isFavorite, result.isFavorite,
            "toggleFavorite must flip isFavorite (was ${entry.isFavorite}, should be ${!entry.isFavorite})")

        // isPinned must be unchanged
        assertEquals(entry.isPinned, result.isPinned,
            "toggleFavorite must NOT change isPinned")

        // All other fields must be preserved
        assertEquals(entry.id, result.id, "id must not change")
        assertEquals(entry.title, result.title, "title must not change")
        assertEquals(entry.originalFileName, result.originalFileName, "originalFileName must not change")
        assertEquals(entry.uri, result.uri, "uri must not change")
        assertEquals(entry.mimeType, result.mimeType, "mimeType must not change")
        assertEquals(entry.fileType, result.fileType, "fileType must not change")
        assertEquals(entry.sizeBytes, result.sizeBytes, "sizeBytes must not change")
        assertEquals(entry.categoryId, result.categoryId, "categoryId must not change")
        assertEquals(entry.readStatus, result.readStatus, "readStatus must not change")
        assertEquals(entry.note, result.note, "note must not change")
        assertEquals(entry.dateAdded, result.dateAdded, "dateAdded must not change")
        assertEquals(entry.lastOpened, result.lastOpened, "lastOpened must not change")
        assertEquals(entry.openCount, result.openCount, "openCount must not change")
        assertEquals(entry.thumbnailPath, result.thumbnailPath, "thumbnailPath must not change")
        assertEquals(entry.broken, result.broken, "broken must not change")
    }

    // ── Edge-case @Example tests ──────────────────────────────────────────────

    private fun baseEntry(isPinned: Boolean = false, isFavorite: Boolean = false) = FileEntry(
        id = 1L,
        title = "sample",
        originalFileName = "sample.pdf",
        uri = "content://fake/sample",
        mimeType = "application/pdf",
        fileType = FileType.PDF,
        categoryId = 1L,
        isFavorite = isFavorite,
        isPinned = isPinned,
        dateAdded = 0L,
    )

    @Example
    fun togglePinFalseToTrue() {
        val entry = baseEntry(isPinned = false, isFavorite = true)
        val result = EntryToggles.togglePin(entry)
        assertEquals(true, result.isPinned, "isPinned must become true")
        assertEquals(true, result.isFavorite, "isFavorite must remain true")
    }

    @Example
    fun togglePinTrueToFalse() {
        val entry = baseEntry(isPinned = true, isFavorite = false)
        val result = EntryToggles.togglePin(entry)
        assertEquals(false, result.isPinned, "isPinned must become false")
        assertEquals(false, result.isFavorite, "isFavorite must remain false")
    }

    @Example
    fun toggleFavoriteFalseToTrue() {
        val entry = baseEntry(isPinned = true, isFavorite = false)
        val result = EntryToggles.toggleFavorite(entry)
        assertEquals(true, result.isFavorite, "isFavorite must become true")
        assertEquals(true, result.isPinned, "isPinned must remain true")
    }

    @Example
    fun toggleFavoriteTrueToFalse() {
        val entry = baseEntry(isPinned = false, isFavorite = true)
        val result = EntryToggles.toggleFavorite(entry)
        assertEquals(false, result.isFavorite, "isFavorite must become false")
        assertEquals(false, result.isPinned, "isPinned must remain false")
    }

    @Example
    fun togglePinAndFavoriteAreCommutative() {
        // Applying both toggles in either order should yield the same result
        val entry = baseEntry(isPinned = false, isFavorite = false)

        val pinThenFav = EntryToggles.toggleFavorite(EntryToggles.togglePin(entry))
        val favThenPin = EntryToggles.togglePin(EntryToggles.toggleFavorite(entry))

        assertEquals(pinThenFav.isPinned, favThenPin.isPinned,
            "isPinned must be the same regardless of toggle order")
        assertEquals(pinThenFav.isFavorite, favThenPin.isFavorite,
            "isFavorite must be the same regardless of toggle order")
    }
}
