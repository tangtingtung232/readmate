package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.AddFiles
import com.tangtingtung.readmate.domain.model.FileType
import com.tangtingtung.readmate.domain.model.ReadStatus
import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.ForAll
import net.jqwik.api.GenerationMode
import net.jqwik.api.Property
import net.jqwik.api.Provide
import net.jqwik.api.constraints.IntRange
import net.jqwik.api.constraints.Size
import net.jqwik.kotlin.api.combine
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue

/**
 * Property-based tests for the [AddFiles] domain object.
 *
 * Covers Properties 2–5 from the design document.
 *
 * Uses jqwik (JUnit 5, JVM, Kotlin-friendly) with at least 100 iterations per property.
 */
class AddFilesPropertyTest {

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /** A non-empty string URI. */
    @Provide
    fun uris(): Arbitrary<String> =
        Arbitraries.strings()
            .withCharRange('a', 'z')
            .ofMinLength(1).ofMaxLength(16)
            .map { "content://fake/$it" }

    /** A display name that may or may not have an extension. */
    @Provide
    fun displayNames(): Arbitrary<String> =
        Arbitraries.strings()
            .withCharRange('a', 'z')
            .ofMinLength(1).ofMaxLength(12)

    /** A MIME type string. */
    @Provide
    fun mimeStrings(): Arbitrary<String> =
        Arbitraries.of(
            "application/pdf",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.ms-powerpoint",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "application/epub+zip",
            "text/plain",
            "video/mp4",
            "audio/mpeg",
            "application/octet-stream",
        )

    /** A single [AddFiles.Candidate]. */
    @Provide
    fun candidates(): Arbitrary<AddFiles.Candidate> =
        combine(uris(), displayNames(), mimeStrings()) { uri, name, mime ->
            AddFiles.Candidate(uri = uri, displayName = name, mime = mime)
        }

    /** A list of 0–10 candidates, possibly with repeated URIs. */
    @Provide
    fun candidateLists(): Arbitrary<List<AddFiles.Candidate>> =
        candidates().list().ofMinSize(0).ofMaxSize(10)

    /** A set of "already existing" URIs (may overlap with candidates). */
    @Provide
    fun existingSets(): Arbitrary<Set<String>> =
        uris().set().ofMinSize(0).ofMaxSize(5)

    /** A positive category id. */
    @Provide
    fun categoryIds(): Arbitrary<Long> =
        Arbitraries.longs().between(1L, Long.MAX_VALUE)

    // ── Property 2: Deduplication and summary accounting ─────────────────────

    /**
     * Property 2 — planned inserts are disjoint from existing URIs and pairwise distinct;
     * addedCount + skippedCount == selected.size.
     *
     * Validates: Requirements 10.5, 10.6
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun addFilesDeduplicationAndSummaryAccounting(
        @ForAll("candidateLists") selected: List<AddFiles.Candidate>,
        @ForAll("existingSets") existingUris: Set<String>,
        @ForAll("categoryIds") categoryId: Long,
    ) {
        val result = AddFiles.plan(selected, existingUris, categoryId, now = 0L)

        // Inserted URIs must not appear in existing set
        val insertedUris = result.toInsert.map { it.uri }.toSet()
        assertTrue(
            insertedUris.none { it in existingUris },
            "All inserted URIs must be absent from existingUris; overlap=${ insertedUris.intersect(existingUris) }"
        )

        // Inserted URIs must be pairwise distinct
        assertEquals(
            insertedUris.size,
            result.toInsert.size,
            "Inserted URIs must be pairwise distinct (duplicates within selection must be skipped)"
        )

        // addedCount == toInsert.size
        assertEquals(result.toInsert.size, result.addedCount, "addedCount must equal toInsert.size")

        // skippedCount == selected.size - addedCount
        assertEquals(selected.size - result.addedCount, result.skippedCount,
            "skippedCount must equal selected.size - addedCount")

        // addedCount + skippedCount == selected.size
        assertEquals(selected.size, result.addedCount + result.skippedCount,
            "addedCount + skippedCount must equal selected.size")
    }

    // ── Property 3: New-entry metadata defaults and assigned category ─────────

    /**
     * Property 3 — every planned NewEntry carries the correct categoryId and default values.
     *
     * Validates: Requirements 10.3, 10.7, 15.1
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun newEntryMetadataDefaultsAndAssignedCategory(
        @ForAll("candidateLists") selected: List<AddFiles.Candidate>,
        @ForAll("existingSets") existingUris: Set<String>,
        @ForAll("categoryIds") categoryId: Long,
    ) {
        val fixedNow = 1_700_000_000_000L
        val result = AddFiles.plan(selected, existingUris, categoryId, now = fixedNow)

        for (entry in result.toInsert) {
            assertEquals(categoryId, entry.categoryId, "Entry must carry the passed-in categoryId")
            assertEquals(ReadStatus.UNREAD, entry.readStatus, "readStatus must default to UNREAD")
            assertEquals(false, entry.isFavorite, "isFavorite must default to false")
            assertEquals(false, entry.isPinned, "isPinned must default to false")
            assertEquals(0, entry.openCount, "openCount must default to 0")
            assertEquals(null, entry.lastOpened, "lastOpened must default to null")
            assertEquals("", entry.note, "note must default to empty string")
            assertEquals(fixedNow, entry.dateAdded, "dateAdded must equal the supplied now")
            assertEquals(null, entry.sizeBytes, "sizeBytes must default to null")
            assertEquals(null, entry.thumbnailPath, "thumbnailPath must default to null")
        }
    }

    // ── Property 4: Title from filename strips only the final extension ────────

    /**
     * Property 4 — titleFromFileName removes only the last extension segment.
     *
     * Validates: Requirements 10.4
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun titleFromFileNameStripsOnlyFinalExtension(
        @ForAll("displayNames") baseName: String,
        @ForAll("displayNames") ext1: String,
        @ForAll("displayNames") ext2: String,
    ) {
        // No dot → unchanged
        val noDotName = baseName.replace(".", "")
        assertEquals(noDotName, AddFiles.titleFromFileName(noDotName),
            "A name with no dot must be unchanged")

        // Leading-dot-only (dotfile) → unchanged
        val dotfile = ".$baseName"
        assertEquals(dotfile, AddFiles.titleFromFileName(dotfile),
            "A dotfile (leading dot only) must be unchanged: $dotfile")

        // Single extension → strip it
        val singleExt = "$baseName.$ext1"
        assertEquals(baseName, AddFiles.titleFromFileName(singleExt),
            "Single-extension name must strip the extension: $singleExt → $baseName")

        // Multiple extensions → strip only the last
        val multiExt = "$baseName.$ext1.$ext2"
        val expectedMulti = "$baseName.$ext1"
        assertEquals(expectedMulti, AddFiles.titleFromFileName(multiExt),
            "Multi-extension name must strip only the last: $multiExt → $expectedMulti")
    }

    // ── Property 5: Accepted file-type predicate is total and exact ───────────

    /**
     * Property 5 — accepts returns true exactly for the specified accepted types
     * and false for clearly foreign MIME types.
     *
     * Validates: Requirements 10.2
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun acceptedFileTypePredicateIsTotalAndExact(
        @ForAll("mimeStrings") mime: String,
    ) {
        // Any video/* MIME must be accepted
        assertTrue(AddFiles.accepts("video/mp4", "mp4"), "video/mp4 must be accepted")
        assertTrue(AddFiles.accepts("video/webm", "webm"), "video/webm must be accepted")
        assertTrue(AddFiles.accepts("audio/mpeg", "mp3"), "audio/mpeg must be accepted")
        assertTrue(AddFiles.accepts("audio/aac", "aac"), "audio/aac must be accepted")

        // Exact known accepted types
        assertTrue(AddFiles.accepts("application/pdf", "pdf"), "PDF MIME must be accepted")
        assertTrue(AddFiles.accepts("application/msword", "doc"), "Word MIME must be accepted")
        assertTrue(AddFiles.accepts("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "docx"),
            "Word OOXML MIME must be accepted")
        assertTrue(AddFiles.accepts("application/vnd.ms-excel", "xls"), "Excel MIME must be accepted")
        assertTrue(AddFiles.accepts("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "xlsx"),
            "Excel OOXML MIME must be accepted")
        assertTrue(AddFiles.accepts("application/vnd.ms-powerpoint", "ppt"), "PowerPoint MIME must be accepted")
        assertTrue(AddFiles.accepts("application/vnd.openxmlformats-officedocument.presentationml.presentation", "pptx"),
            "PowerPoint OOXML MIME must be accepted")
        assertTrue(AddFiles.accepts("application/epub+zip", "epub"), "EPUB MIME must be accepted")
        assertTrue(AddFiles.accepts("text/plain", "txt"), "text/plain MIME must be accepted")

        // Extension-only acceptance (generic MIME)
        assertTrue(AddFiles.accepts("application/octet-stream", "pdf"), ".pdf extension must be accepted")
        assertTrue(AddFiles.accepts("application/octet-stream", "doc"), ".doc extension must be accepted")
        assertTrue(AddFiles.accepts("application/octet-stream", "docx"), ".docx extension must be accepted")
        assertTrue(AddFiles.accepts("application/octet-stream", "xls"), ".xls extension must be accepted")
        assertTrue(AddFiles.accepts("application/octet-stream", "xlsx"), ".xlsx extension must be accepted")
        assertTrue(AddFiles.accepts("application/octet-stream", "ppt"), ".ppt extension must be accepted")
        assertTrue(AddFiles.accepts("application/octet-stream", "pptx"), ".pptx extension must be accepted")
        assertTrue(AddFiles.accepts("application/octet-stream", "epub"), ".epub extension must be accepted")
        assertTrue(AddFiles.accepts("application/octet-stream", "txt"), ".txt extension must be accepted")

        // Clearly foreign MIME and no known extension → not accepted
        assertTrue(!AddFiles.accepts("image/png", "png"), "image/png must not be accepted")
        assertTrue(!AddFiles.accepts("application/zip", "zip"), "application/zip must not be accepted")
        assertTrue(!AddFiles.accepts("application/json", "json"), "application/json must not be accepted")
        assertTrue(!AddFiles.accepts("text/html", "html"), "text/html must not be accepted")
    }

    // ── Additional: title derivation is reflected in plan output ─────────────

    /**
     * Verifies that every NewEntry produced by plan has its title set to
     * titleFromFileName(candidate.displayName) and originalFileName set to candidate.displayName.
     *
     * Validates: Requirements 10.4
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun planEntryTitleMatchesTitleFromFileName(
        @ForAll("candidateLists") selected: List<AddFiles.Candidate>,
        @ForAll("existingSets") existingUris: Set<String>,
        @ForAll("categoryIds") categoryId: Long,
    ) {
        val result = AddFiles.plan(selected, existingUris, categoryId, now = 0L)

        // Build a lookup from URI to candidate (first occurrence) for verification
        val seen = mutableSetOf<String>()
        val candidateByUri = mutableMapOf<String, AddFiles.Candidate>()
        for (c in selected) {
            if (c.uri !in existingUris && seen.add(c.uri)) {
                candidateByUri[c.uri] = c
            }
        }

        for (entry in result.toInsert) {
            val candidate = candidateByUri[entry.uri]
                ?: error("Inserted URI ${entry.uri} has no corresponding candidate")
            assertEquals(
                AddFiles.titleFromFileName(candidate.displayName),
                entry.title,
                "Entry title must equal titleFromFileName(displayName)"
            )
            assertEquals(
                candidate.displayName,
                entry.originalFileName,
                "Entry originalFileName must equal candidate.displayName"
            )
        }
    }
}
