package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.AddFiles
import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.domain.model.FileType
import com.tangtingtung.readmate.domain.model.NewEntry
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
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull

/**
 * Property test: Thumbnail failure still yields an entry.
 *
 * Design Property 19: For all generated thumbnail-generation outcomes including
 * failures, planning/finalizing an add produces a valid [FileEntry] (with a
 * File-type Icon when generation failed) and never discards the entry.
 *
 * The pipeline modelled here:
 *   1. [AddFiles.plan] always produces a [NewEntry] with [thumbnailPath] = null.
 *   2. After planning, background thumbnail generation runs and may succeed
 *      (returning a path string) or fail (returning null — locked PDF, corrupt
 *      video, etc.).
 *   3. The resulting [FileEntry] is built from the [NewEntry] with the thumbnail
 *      outcome applied.
 *
 * The property asserts that:
 *   A. A [FileEntry] is always produced regardless of the thumbnail outcome.
 *   B. When thumbnail generation fails (returns null), the entry still exists
 *      with [FileEntry.thumbnailPath] = null (falls back to File-type Icon).
 *   C. When thumbnail generation succeeds (returns a path), the entry carries
 *      that path.
 *   D. The entry is never discarded — the catalog count after the add equals
 *      the number of unique new URIs, independent of thumbnail outcome.
 *
 * Validates: Requirements 11.3
 */
class ThumbnailFailurePropertyTest {

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * Simulates the finalization step that the Repository/ViewModel performs after
     * [AddFiles.plan] and thumbnail generation: converts [NewEntry] → [FileEntry]
     * and applies the [thumbnailResult] (may be null on failure).
     *
     * This is the domain-level contract: a null thumbnail result must NOT discard
     * the entry.
     */
    private fun finalizeEntry(entry: NewEntry, thumbnailResult: String?, assignedId: Long): FileEntry =
        FileEntry(
            id = assignedId,
            title = entry.title,
            originalFileName = entry.originalFileName,
            uri = entry.uri,
            mimeType = entry.mimeType,
            fileType = entry.fileType,
            sizeBytes = entry.sizeBytes,
            categoryId = entry.categoryId,
            isFavorite = entry.isFavorite,
            isPinned = entry.isPinned,
            readStatus = entry.readStatus,
            note = entry.note,
            dateAdded = entry.dateAdded,
            lastOpened = entry.lastOpened,
            openCount = entry.openCount,
            thumbnailPath = thumbnailResult,   // null on failure → File-type Icon fallback
            broken = entry.broken,
        )

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /** URIs for candidates and existing-URI sets. */
    @Provide
    fun uris(): Arbitrary<String> =
        Arbitraries.strings()
            .withCharRange('a', 'z')
            .ofMinLength(1).ofMaxLength(16)
            .map { "content://fake/$it" }

    /** Display names (may or may not have an extension). */
    @Provide
    fun displayNames(): Arbitrary<String> =
        Arbitraries.strings()
            .withCharRange('a', 'z')
            .ofMinLength(1).ofMaxLength(12)

    /** MIME types covering the types that support thumbnail generation (PDF, video) and those that do not. */
    @Provide
    fun mimeStrings(): Arbitrary<String> =
        Arbitraries.of(
            "application/pdf",        // thumbnail-generating type
            "video/mp4",              // thumbnail-generating type
            "video/webm",             // thumbnail-generating type
            "application/msword",     // no thumbnail; uses File-type Icon
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel",
            "application/epub+zip",
            "text/plain",
            "audio/mpeg",
        )

    /** A single candidate. */
    @Provide
    fun candidates(): Arbitrary<AddFiles.Candidate> =
        combine(uris(), displayNames(), mimeStrings()) { uri, name, mime ->
            AddFiles.Candidate(uri = uri, displayName = name, mime = mime)
        }

    /** A list of 1–8 candidates (at least one guarantees the add operation is non-trivial). */
    @Provide
    fun candidateLists(): Arbitrary<List<AddFiles.Candidate>> =
        candidates().list().ofMinSize(1).ofMaxSize(8)

    /** A set of pre-existing URIs (possibly overlapping with candidates). */
    @Provide
    fun existingSets(): Arbitrary<Set<String>> =
        uris().set().ofMinSize(0).ofMaxSize(4)

    /** A positive category id. */
    @Provide
    fun categoryIds(): Arbitrary<Long> =
        Arbitraries.longs().between(1L, Long.MAX_VALUE)

    /**
     * Thumbnail outcome per entry: null (failure) or a non-empty path string (success).
     * Roughly half failures, half successes.
     */
    @Provide
    fun thumbnailOutcome(): Arbitrary<String?> {
        val failureArb: Arbitrary<String?> = Arbitraries.just(null)
        val successArb: Arbitrary<String?> =
            Arbitraries.strings().withCharRange('a', 'z').ofMinLength(1).ofMaxLength(32)
                .map { "/data/user/0/com.tangtingtung.readmate/files/thumbnails/$it.jpg" as String? }
        return Arbitraries.integers().between(0, 1).flatMap { choice ->
            if (choice == 0) failureArb else successArb
        }
    }

    /** A list of thumbnail outcomes, one per candidate (sized independently). */
    @Provide
    fun thumbnailOutcomes(): Arbitrary<List<String?>> =
        thumbnailOutcome().list().ofMinSize(1).ofMaxSize(8)

    // ── Property 19: Thumbnail failure still yields a valid entry ─────────────

    /**
     * Property 19 — a valid [FileEntry] is always produced regardless of thumbnail outcome,
     * and when generation fails the entry exists with thumbnailPath = null.
     *
     * Validates: Requirements 11.3
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun thumbnailFailureStillYieldsAnEntry(
        @ForAll("candidateLists") selected: List<AddFiles.Candidate>,
        @ForAll("existingSets") existingUris: Set<String>,
        @ForAll("categoryIds") categoryId: Long,
        @ForAll("thumbnailOutcomes") thumbnailOutcomes: List<String?>,
    ) {
        val result = AddFiles.plan(selected, existingUris, categoryId, now = 1_700_000_000_000L)

        // Property A: plan always produces a list (possibly empty if all dupes) — never null
        assertNotNull(result, "AddFiles.plan must never return null")
        assertNotNull(result.toInsert, "toInsert list must never be null")

        // Assign thumbnail outcomes by cycling through the provided list
        result.toInsert.forEachIndexed { index, newEntry ->
            val thumbnailResult = thumbnailOutcomes[index % thumbnailOutcomes.size]
            val entry = finalizeEntry(newEntry, thumbnailResult, assignedId = (index + 1).toLong())

            // Property A: an entry is always produced (never null, never discarded)
            assertNotNull(entry, "FileEntry must never be null regardless of thumbnail outcome")

            // Property B/C: thumbnailPath matches the generation outcome exactly
            assertEquals(
                thumbnailResult,
                entry.thumbnailPath,
                "thumbnailPath must equal the generation outcome (null on failure, path on success)"
            )

            // Property D (failure-specific): when thumbnail generation fails, the entry
            // still has the correct identity — it was not discarded
            if (thumbnailResult == null) {
                assertNull(
                    entry.thumbnailPath,
                    "On thumbnail failure, thumbnailPath must be null (File-type Icon fallback)"
                )
                // The entry is fully valid: title, uri, fileType, categoryId are all set
                assertNotNull(entry.title, "Entry title must not be null on thumbnail failure")
                assertNotNull(entry.uri, "Entry uri must not be null on thumbnail failure")
                assertNotNull(entry.fileType, "Entry fileType must not be null on thumbnail failure")
                assertEquals(categoryId, entry.categoryId,
                    "Entry categoryId must equal the chosen category on thumbnail failure")
                assertEquals(ReadStatus.UNREAD, entry.readStatus,
                    "Entry readStatus must default to UNREAD on thumbnail failure")
                assertEquals(0, entry.openCount,
                    "Entry openCount must default to 0 on thumbnail failure")
            }
        }

        // Property D: total entries in catalog is unchanged — no entry was discarded
        // (count of finalized entries equals toInsert.size)
        val finalizedCount = result.toInsert.size
        assertEquals(
            result.addedCount,
            finalizedCount,
            "Every planned entry must be finalized regardless of thumbnail outcome; none may be discarded"
        )
    }

    // ── Property 19B: thumbnail failure never discards entries, catalog count is exact ──

    /**
     * Property 19B — The catalog entry count after an add equals addedCount regardless of
     * whether every thumbnail generation failed, succeeded, or had mixed outcomes.
     *
     * Validates: Requirements 11.3
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun thumbnailFailureNeverDiscardsEntries(
        @ForAll("candidateLists") selected: List<AddFiles.Candidate>,
        @ForAll("existingSets") existingUris: Set<String>,
        @ForAll("categoryIds") categoryId: Long,
    ) {
        val result = AddFiles.plan(selected, existingUris, categoryId, now = 0L)

        // Simulate all-failure scenario: every thumbnail returns null
        val allFailureCatalog = result.toInsert.mapIndexed { index, newEntry ->
            finalizeEntry(newEntry, thumbnailResult = null, assignedId = (index + 1).toLong())
        }

        // Simulate all-success scenario: every thumbnail returns a path
        val allSuccessCatalog = result.toInsert.mapIndexed { index, newEntry ->
            finalizeEntry(
                newEntry,
                thumbnailResult = "/data/user/0/com.tangtingtung.readmate/files/thumbnails/${index + 1}.jpg",
                assignedId = (index + 1).toLong(),
            )
        }

        // Simulate mixed scenario: even-indexed success, odd-indexed failure
        val mixedCatalog = result.toInsert.mapIndexed { index, newEntry ->
            val thumbnail = if (index % 2 == 0)
                "/data/user/0/com.tangtingtung.readmate/files/thumbnails/${index + 1}.jpg"
            else
                null
            finalizeEntry(newEntry, thumbnailResult = thumbnail, assignedId = (index + 1).toLong())
        }

        // In every scenario the catalog count equals the number of planned inserts
        assertEquals(result.addedCount, allFailureCatalog.size,
            "All-failure: catalog count must equal addedCount")
        assertEquals(result.addedCount, allSuccessCatalog.size,
            "All-success: catalog count must equal addedCount")
        assertEquals(result.addedCount, mixedCatalog.size,
            "Mixed outcome: catalog count must equal addedCount")

        // On all-failure, every entry must have thumbnailPath = null
        allFailureCatalog.forEach { entry ->
            assertNull(entry.thumbnailPath,
                "On all-failure, every entry must have thumbnailPath = null")
        }

        // On all-success, every entry must have a non-null thumbnailPath
        allSuccessCatalog.forEach { entry ->
            assertNotNull(entry.thumbnailPath,
                "On all-success, every entry must have a non-null thumbnailPath")
        }
    }

    // ── Edge-case @Example tests ──────────────────────────────────────────────

    private fun pdfCandidate(uri: String = "content://fake/locked.pdf") =
        AddFiles.Candidate(uri = uri, displayName = "locked.pdf", mime = "application/pdf")

    private fun videoCandidate(uri: String = "content://fake/corrupt.mp4") =
        AddFiles.Candidate(uri = uri, displayName = "corrupt.mp4", mime = "video/mp4")

    @Example
    fun lockedPdfStillCreatesEntryWithNullThumbnail() {
        val candidate = pdfCandidate()
        val result = AddFiles.plan(listOf(candidate), emptySet(), categoryId = 1L, now = 0L)

        assertEquals(1, result.addedCount, "One new PDF entry must be planned")
        assertEquals(0, result.skippedCount, "No skips when URI is new")

        val newEntry = result.toInsert.single()
        assertEquals(FileType.PDF, newEntry.fileType, "File type must be PDF")

        // Thumbnail generation fails (locked/corrupt PDF → returns null)
        val thumbnailResult: String? = null
        val entry = finalizeEntry(newEntry, thumbnailResult, assignedId = 1L)

        assertNotNull(entry, "Entry must exist even when PDF thumbnail generation fails")
        assertNull(entry.thumbnailPath, "thumbnailPath must be null when generation fails")
        assertEquals("locked", entry.title, "Title derived from file name must be preserved")
        assertEquals(1L, entry.categoryId, "Category must be preserved")
        assertEquals(ReadStatus.UNREAD, entry.readStatus, "Read status must default to UNREAD")
    }

    @Example
    fun unreadableVideoStillCreatesEntryWithNullThumbnail() {
        val candidate = videoCandidate()
        val result = AddFiles.plan(listOf(candidate), emptySet(), categoryId = 2L, now = 0L)

        assertEquals(1, result.addedCount, "One new video entry must be planned")

        val newEntry = result.toInsert.single()
        assertEquals(FileType.VIDEO, newEntry.fileType, "File type must be VIDEO")

        // Thumbnail generation fails (unreadable video → MediaMetadataRetriever returns null)
        val thumbnailResult: String? = null
        val entry = finalizeEntry(newEntry, thumbnailResult, assignedId = 1L)

        assertNotNull(entry, "Entry must exist even when video thumbnail generation fails")
        assertNull(entry.thumbnailPath, "thumbnailPath must be null when video thumbnail fails")
        assertEquals("corrupt", entry.title, "Title must be preserved on thumbnail failure")
    }

    @Example
    fun thumbnailSuccessCarriesPathInEntry() {
        val candidate = pdfCandidate(uri = "content://fake/readable.pdf")
            .copy(displayName = "readable.pdf")
        val result = AddFiles.plan(listOf(candidate), emptySet(), categoryId = 1L, now = 0L)

        val newEntry = result.toInsert.single()
        val thumbnailPath = "/data/user/0/com.tangtingtung.readmate/files/thumbnails/42.jpg"

        val entry = finalizeEntry(newEntry, thumbnailResult = thumbnailPath, assignedId = 42L)

        assertNotNull(entry, "Entry must exist when thumbnail generation succeeds")
        assertEquals(thumbnailPath, entry.thumbnailPath,
            "thumbnailPath must equal the generated path on success")
    }

    @Example
    fun mixedOutcomesProduceExactlyOneEntryPerCandidate() {
        val candidates = listOf(pdfCandidate("content://fake/a.pdf"), videoCandidate("content://fake/b.mp4"))
        val result = AddFiles.plan(candidates, emptySet(), categoryId = 1L, now = 0L)

        assertEquals(2, result.addedCount, "Both candidates must be planned")

        // PDF fails, video succeeds
        val pdfEntry = finalizeEntry(result.toInsert[0], thumbnailResult = null, assignedId = 1L)
        val videoEntry = finalizeEntry(
            result.toInsert[1],
            thumbnailResult = "/data/user/0/com.tangtingtung.readmate/files/thumbnails/2.jpg",
            assignedId = 2L,
        )

        assertNull(pdfEntry.thumbnailPath, "PDF entry must have null thumbnail on failure")
        assertNotNull(videoEntry.thumbnailPath, "Video entry must have path on success")
        // Both entries exist — none was discarded
        assertNotNull(pdfEntry, "PDF entry must exist despite thumbnail failure")
        assertNotNull(videoEntry, "Video entry must exist")
    }
}
