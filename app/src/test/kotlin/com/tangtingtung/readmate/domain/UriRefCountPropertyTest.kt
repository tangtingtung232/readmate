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
import net.jqwik.kotlin.api.combine
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue

/**
 * Property-based tests for [UriRefCount.shouldRelease].
 *
 * Covers Design Property 8:
 *   For all catalogs and a removed URI, [UriRefCount.shouldRelease] returns true
 *   exactly when no remaining entry uses that URI.
 *
 * Validates: Requirements 3.3, 3.4
 */
class UriRefCountPropertyTest {

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /** Generates realistic SAF-style URI strings. */
    @Provide
    fun uris(): Arbitrary<String> =
        Arbitraries.strings()
            .withCharRange('a', 'z')
            .withCharRange('0', '9')
            .ofMinLength(4)
            .ofMaxLength(20)
            .map { "content://com.example.provider/document/$it" }

    /** Generates a single arbitrary [FileEntry] using an explicitly provided URI. */
    private fun entryWithUri(uri: String, id: Long): FileEntry = FileEntry(
        id = id,
        title = "file$id",
        originalFileName = "file$id.pdf",
        uri = uri,
        mimeType = "application/pdf",
        fileType = FileType.PDF,
        sizeBytes = null,
        categoryId = 1L,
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

    /** Generates an arbitrary [FileEntry] with a random URI drawn from [uris]. */
    @Provide
    fun fileEntries(): Arbitrary<FileEntry> =
        combine(
            Arbitraries.longs().between(1L, 100_000L),
            uris(),
        ) { id, uri -> entryWithUri(uri, id) }

    /** Generates a list of 0–20 [FileEntry] instances. */
    @Provide
    fun fileEntryLists(): Arbitrary<List<FileEntry>> =
        fileEntries().list().ofMinSize(0).ofMaxSize(20)

    // ── Property 8A: core correctness — shouldRelease iff no remaining entry has that URI ──

    /**
     * Property 8A — For arbitrary remaining-entry lists and an arbitrary URI,
     * [UriRefCount.shouldRelease] returns true exactly when none of the remaining
     * entries has that URI, and false when at least one does.
     *
     * Validates: Requirements 3.3, 3.4
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun shouldReleaseExactlyWhenNoRemainingEntryHasThatUri(
        @ForAll("fileEntryLists") remainingEntries: List<FileEntry>,
        @ForAll("uris") uri: String,
    ) {
        val result = UriRefCount.shouldRelease(uri, remainingEntries)
        val anyRemaining = remainingEntries.any { it.uri == uri }

        assertEquals(
            !anyRemaining,
            result,
            "shouldRelease must be true iff no remaining entry uses uri=$uri " +
                "(anyRemaining=$anyRemaining, result=$result)",
        )
    }

    // ── Property 8B: inverse — at least one remaining entry with that URI => do NOT release ──

    /**
     * Property 8B — When at least one remaining entry still uses the URI,
     * [UriRefCount.shouldRelease] must return false (retain the permission).
     *
     * Explicitly injects an entry with the target URI into the remaining list,
     * guaranteeing the invariant is exercised with at least one holder present.
     *
     * Validates: Requirements 3.4
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun shouldNotReleaseWhenAtLeastOneRemainingEntryHasThatUri(
        @ForAll("fileEntryLists") others: List<FileEntry>,
        @ForAll("uris") uri: String,
    ) {
        // Inject an entry with the target URI so there is always at least one holder.
        val holder = entryWithUri(uri, id = 999_999L)
        val remaining = others + holder

        val result = UriRefCount.shouldRelease(uri, remaining)

        assertFalse(
            result,
            "shouldRelease must be false when at least one remaining entry uses uri=$uri",
        )
    }

    // ── Property 8C: empty remaining list always means release ────────────────

    /**
     * Property 8C — An empty remaining list must always yield shouldRelease=true,
     * regardless of the URI, because there are no entries left to reference it.
     *
     * Validates: Requirements 3.3
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun emptyRemainingListAlwaysReleasesPermission(@ForAll("uris") uri: String) {
        val result = UriRefCount.shouldRelease(uri, emptyList())

        assertTrue(
            result,
            "shouldRelease must be true for an empty remaining list (uri=$uri)",
        )
    }

    // ── Property 8D: remaining entries with different URIs => release ──────────

    /**
     * Property 8D — When remaining entries all use a URI that differs from the
     * removed URI, [UriRefCount.shouldRelease] must return true.
     *
     * Constructs a catalog where every entry uses an alternate URI so the removed
     * URI has zero remaining references.
     *
     * Validates: Requirements 3.3
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun releasesWhenRemainingEntriesAllUseDifferentUri(
        @ForAll("uris") removedUri: String,
        @ForAll("uris") otherUri: String,
    ) {
        // Skip the degenerate case where both URIs happen to be identical.
        net.jqwik.api.Assume.that(removedUri != otherUri)

        val remaining = (1..5).map { i -> entryWithUri(otherUri, id = i.toLong()) }

        val result = UriRefCount.shouldRelease(removedUri, remaining)

        assertTrue(
            result,
            "shouldRelease must be true when remaining entries all use a different URI " +
                "(removedUri=$removedUri, otherUri=$otherUri)",
        )
    }

    // ── Property 8E: mix of matching and non-matching entries => do NOT release ─

    /**
     * Property 8E — When the remaining list contains a mix of entries, some using
     * the target URI and some using other URIs, [UriRefCount.shouldRelease] must
     * return false because at least one reference remains.
     *
     * Validates: Requirements 3.4
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun doesNotReleaseWithMixedRemainingEntries(
        @ForAll("uris") uri: String,
        @ForAll("uris") otherUri: String,
    ) {
        net.jqwik.api.Assume.that(uri != otherUri)

        val remaining = listOf(
            entryWithUri(uri, id = 1L),       // references the target URI
            entryWithUri(otherUri, id = 2L),  // references a different URI
        )

        val result = UriRefCount.shouldRelease(uri, remaining)

        assertFalse(
            result,
            "shouldRelease must be false when at least one remaining entry uses the URI " +
                "(uri=$uri, otherUri=$otherUri)",
        )
    }

    // ── Edge-case @Example tests ──────────────────────────────────────────────

    private val targetUri = "content://com.example.provider/document/abc123"
    private val differentUri = "content://com.example.provider/document/xyz789"

    @Example
    fun emptyListShouldRelease() {
        assertTrue(
            UriRefCount.shouldRelease(targetUri, emptyList()),
            "Empty remaining list must yield shouldRelease=true",
        )
    }

    @Example
    fun singleEntryWithSameUriShouldNotRelease() {
        val entry = entryWithUri(targetUri, id = 1L)
        assertFalse(
            UriRefCount.shouldRelease(targetUri, listOf(entry)),
            "Single remaining entry with the same URI must yield shouldRelease=false",
        )
    }

    @Example
    fun singleEntryWithDifferentUriShouldRelease() {
        val entry = entryWithUri(differentUri, id = 1L)
        assertTrue(
            UriRefCount.shouldRelease(targetUri, listOf(entry)),
            "Single remaining entry with a different URI must yield shouldRelease=true",
        )
    }

    @Example
    fun multipleEntriesAllSameUriShouldNotRelease() {
        val entries = (1L..5L).map { entryWithUri(targetUri, id = it) }
        assertFalse(
            UriRefCount.shouldRelease(targetUri, entries),
            "All remaining entries using the same URI must yield shouldRelease=false",
        )
    }

    @Example
    fun multipleEntriesNoneMatchShouldRelease() {
        val entries = (1L..5L).map { entryWithUri(differentUri, id = it) }
        assertTrue(
            UriRefCount.shouldRelease(targetUri, entries),
            "No remaining entry matching the URI must yield shouldRelease=true",
        )
    }

    @Example
    fun oneMatchingAmongManyNonMatchingShouldNotRelease() {
        val entries = listOf(
            entryWithUri(differentUri, id = 1L),
            entryWithUri(differentUri, id = 2L),
            entryWithUri(targetUri, id = 3L),  // the one holder
            entryWithUri(differentUri, id = 4L),
        )
        assertFalse(
            UriRefCount.shouldRelease(targetUri, entries),
            "One holder among many non-matching entries must yield shouldRelease=false",
        )
    }

    @Example
    fun uriNotPresentInEmptyCatalog() {
        // Equivalent to removing the last entry from a single-entry catalog.
        assertTrue(
            UriRefCount.shouldRelease("content://any/uri", emptyList()),
            "Removing the last entry (empty remaining) must release the URI permission",
        )
    }
}
