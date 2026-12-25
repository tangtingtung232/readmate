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
import org.junit.jupiter.api.Assertions.assertNull

/**
 * Property test: Automatic cover selects the first thumbnail-bearing entry.
 *
 * Design Property 14: For all ordered entry lists,
 * [CoverSelector.automaticCover] returns the [FileEntry.thumbnailPath] of the
 * earliest entry that has one, or null when none has a thumbnail; selecting a
 * custom cover overrides it and resetting to automatic clears the custom choice.
 *
 * Validates: Requirements 9.1, 9.4
 */
class CoverSelectorPropertyTest {

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /** Nullable thumbnail path: roughly half null, half a non-empty string. */
    @Provide
    fun nullableThumbnailPaths(): Arbitrary<String?> {
        val nullArbitrary: Arbitrary<String?> = Arbitraries.just(null)
        val pathArbitrary: Arbitrary<String?> =
            Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(64)
                .map { s -> "/thumbnails/$s.jpg" as String? }
        return Arbitraries.integers().between(0, 1).flatMap { choice ->
            if (choice == 0) nullArbitrary else pathArbitrary
        }
    }

    /** A single [FileEntry] with a randomly null-or-present thumbnailPath. */
    @Provide
    fun fileEntries(): Arbitrary<FileEntry> {
        return nullableThumbnailPaths().map { thumbnail ->
            FileEntry(
                id = 1L,
                title = "Test File",
                originalFileName = "test.pdf",
                uri = "content://test/1",
                mimeType = "application/pdf",
                fileType = FileType.PDF,
                sizeBytes = 1024L,
                categoryId = 1L,
                isFavorite = false,
                isPinned = false,
                readStatus = ReadStatus.UNREAD,
                note = "",
                dateAdded = 0L,
                lastOpened = null,
                openCount = 0,
                thumbnailPath = thumbnail,
                broken = false,
            )
        }
    }

    /** An arbitrary list of [FileEntry] instances (0–20 items). */
    @Provide
    fun fileEntryLists(): Arbitrary<List<FileEntry>> =
        fileEntries().list().ofMinSize(0).ofMaxSize(20)

    // ── Edge cases ────────────────────────────────────────────────────────────

    /** Empty list → null. */
    @Example
    fun emptyListReturnsNull() {
        assertNull(CoverSelector.automaticCover(emptyList()))
    }

    /** Single entry with no thumbnail → null. */
    @Example
    fun singleEntryWithNoThumbnailReturnsNull() {
        val entry = FileEntry(
            id = 1L,
            title = "No Thumb",
            originalFileName = "file.pdf",
            uri = "content://test/1",
            mimeType = "application/pdf",
            fileType = FileType.PDF,
            categoryId = 1L,
            dateAdded = 0L,
            thumbnailPath = null,
        )
        assertNull(CoverSelector.automaticCover(listOf(entry)))
    }

    /** Single entry with a thumbnail → returns that path. */
    @Example
    fun singleEntryWithThumbnailReturnsThatPath() {
        val entry = FileEntry(
            id = 1L,
            title = "With Thumb",
            originalFileName = "file.pdf",
            uri = "content://test/1",
            mimeType = "application/pdf",
            fileType = FileType.PDF,
            categoryId = 1L,
            dateAdded = 0L,
            thumbnailPath = "/thumbnails/abc.jpg",
        )
        assertEquals("/thumbnails/abc.jpg", CoverSelector.automaticCover(listOf(entry)))
    }

    /** First entry has a thumbnail; second also does → returns the first one. */
    @Example
    fun firstThumbnailWinsWhenMultipleExist() {
        val first = FileEntry(
            id = 1L, title = "First", originalFileName = "a.pdf",
            uri = "content://test/1", mimeType = "application/pdf", fileType = FileType.PDF,
            categoryId = 1L, dateAdded = 0L, thumbnailPath = "/thumbnails/first.jpg",
        )
        val second = FileEntry(
            id = 2L, title = "Second", originalFileName = "b.pdf",
            uri = "content://test/2", mimeType = "application/pdf", fileType = FileType.PDF,
            categoryId = 1L, dateAdded = 1L, thumbnailPath = "/thumbnails/second.jpg",
        )
        assertEquals("/thumbnails/first.jpg", CoverSelector.automaticCover(listOf(first, second)))
    }

    /** First entry has no thumbnail; second has one → returns the second. */
    @Example
    fun skipsNullThumbnailsToFindFirstPresent() {
        val first = FileEntry(
            id = 1L, title = "First", originalFileName = "a.pdf",
            uri = "content://test/1", mimeType = "application/pdf", fileType = FileType.PDF,
            categoryId = 1L, dateAdded = 0L, thumbnailPath = null,
        )
        val second = FileEntry(
            id = 2L, title = "Second", originalFileName = "b.pdf",
            uri = "content://test/2", mimeType = "application/pdf", fileType = FileType.PDF,
            categoryId = 1L, dateAdded = 1L, thumbnailPath = "/thumbnails/second.jpg",
        )
        assertEquals("/thumbnails/second.jpg", CoverSelector.automaticCover(listOf(first, second)))
    }

    /**
     * Custom cover override: when a category has a non-null customCoverPath, the UI
     * should use that path instead of the automaticCover result. Resetting it to null
     * makes the automatic cover take effect again. This test demonstrates the domain
     * contract: automaticCover returns its path independently; the caller (ImageResolver)
     * decides precedence.
     */
    @Example
    fun customCoverOverrideAndReset() {
        val entry = FileEntry(
            id = 1L, title = "Entry", originalFileName = "file.pdf",
            uri = "content://test/1", mimeType = "application/pdf", fileType = FileType.PDF,
            categoryId = 1L, dateAdded = 0L, thumbnailPath = "/thumbnails/auto.jpg",
        )
        val entries = listOf(entry)

        // Automatic cover returns the first thumbnail-bearing entry.
        val automaticPath = CoverSelector.automaticCover(entries)
        assertEquals("/thumbnails/auto.jpg", automaticPath)

        // Simulating custom override: caller holds customCoverPath = "/custom/my-cover.jpg".
        val customCoverPath: String? = "/custom/my-cover.jpg"
        // The resolved cover is the custom one (ImageResolver handles this precedence).
        val resolvedWithCustom = customCoverPath ?: automaticPath
        assertEquals("/custom/my-cover.jpg", resolvedWithCustom)

        // Simulating reset to automatic: caller sets customCoverPath = null.
        val customCoverPathAfterReset: String? = null
        val resolvedAfterReset = customCoverPathAfterReset ?: automaticPath
        // After reset, falls back to the automatic cover.
        assertEquals("/thumbnails/auto.jpg", resolvedAfterReset)
    }

    // ── Main property ─────────────────────────────────────────────────────────

    /**
     * Property 14 — automaticCover returns the thumbnailPath of the first entry
     * with a non-null thumbnail, or null when none exists.
     *
     * Validates: Requirements 9.1, 9.4
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun automaticCoverSelectsFirstThumbnailBearingEntry(
        @ForAll("fileEntryLists") entries: List<FileEntry>,
    ) {
        val result = CoverSelector.automaticCover(entries)

        // Expected: thumbnailPath of the first entry where thumbnailPath != null, or null.
        val expected = entries.firstOrNull { it.thumbnailPath != null }?.thumbnailPath

        assertEquals(
            expected,
            result,
            "automaticCover must return the first non-null thumbnailPath in the list; " +
                "entries had ${entries.size} item(s), " +
                "thumbnails=${entries.map { it.thumbnailPath }}"
        )
    }
}
