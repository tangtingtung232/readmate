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
import org.junit.jupiter.api.Assertions.assertSame

/**
 * Property-based tests for [OpenCount.onDispatch].
 *
 * Covers Design Property 7:
 *   For all entries and dispatch outcomes, OpenCount.onDispatch with success=true
 *   increments openCount by exactly 1 and sets lastOpened to `now`, and with
 *   success=false leaves openCount, lastOpened, and readStatus unchanged.
 *
 * Validates: Requirements 2.3, 2.4, 15.3
 */
class OpenCountPropertyTest {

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

        return idArb.flatMap { id ->
            titleArb.flatMap { title ->
                uriArb.flatMap { uri ->
                    fileTypeArb.flatMap { fileType ->
                        readStatusArb.flatMap { readStatus ->
                            openCountArb.flatMap { openCount ->
                                lastOpenedArb.flatMap { lastOpened ->
                                    isFavoriteArb.flatMap { isFavorite ->
                                        isPinnedArb.map { isPinned ->
                                            FileEntry(
                                                id = id,
                                                title = title,
                                                originalFileName = "$title.pdf",
                                                uri = uri,
                                                mimeType = "application/pdf",
                                                fileType = fileType,
                                                sizeBytes = null,
                                                categoryId = 1L,
                                                isFavorite = isFavorite,
                                                isPinned = isPinned,
                                                readStatus = readStatus,
                                                note = "",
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

    @Provide
    fun nowTimestamps(): Arbitrary<Long> =
        Arbitraries.longs().between(1_000_000_000_000L, 2_000_000_000_000L)

    // ── Property A: success=true increments openCount and sets lastOpened ─────

    /**
     * Property 7A — On success, openCount increases by exactly 1, lastOpened equals now,
     * readStatus is unchanged, and all other fields are identical.
     *
     * Validates: Requirements 2.3, 2.4, 15.3
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun successIncrementsBehavior(
        @ForAll("fileEntries") entry: FileEntry,
        @ForAll("nowTimestamps") now: Long,
    ) {
        val result = OpenCount.onDispatch(entry, success = true, now = now)

        assertEquals(entry.openCount + 1, result.openCount,
            "success=true must increment openCount by exactly 1")
        assertEquals(now, result.lastOpened,
            "success=true must set lastOpened to now")
        assertEquals(entry.readStatus, result.readStatus,
            "success=true must NOT change readStatus")

        // All other fields must be preserved
        assertEquals(entry.id, result.id, "id must not change")
        assertEquals(entry.title, result.title, "title must not change")
        assertEquals(entry.originalFileName, result.originalFileName, "originalFileName must not change")
        assertEquals(entry.uri, result.uri, "uri must not change")
        assertEquals(entry.mimeType, result.mimeType, "mimeType must not change")
        assertEquals(entry.fileType, result.fileType, "fileType must not change")
        assertEquals(entry.sizeBytes, result.sizeBytes, "sizeBytes must not change")
        assertEquals(entry.categoryId, result.categoryId, "categoryId must not change")
        assertEquals(entry.isFavorite, result.isFavorite, "isFavorite must not change")
        assertEquals(entry.isPinned, result.isPinned, "isPinned must not change")
        assertEquals(entry.note, result.note, "note must not change")
        assertEquals(entry.dateAdded, result.dateAdded, "dateAdded must not change")
        assertEquals(entry.thumbnailPath, result.thumbnailPath, "thumbnailPath must not change")
        assertEquals(entry.broken, result.broken, "broken must not change")
    }

    // ── Property B: success=false returns the same instance unchanged ─────────

    /**
     * Property 7B — On failure, the exact same instance is returned unchanged.
     *
     * Validates: Requirements 2.3, 2.4, 15.3
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun failureReturnsUnchangedEntry(
        @ForAll("fileEntries") entry: FileEntry,
        @ForAll("nowTimestamps") now: Long,
    ) {
        val result = OpenCount.onDispatch(entry, success = false, now = now)

        assertSame(entry, result,
            "success=false must return the exact same instance")
        assertEquals(entry.openCount, result.openCount,
            "success=false must leave openCount unchanged")
        assertEquals(entry.lastOpened, result.lastOpened,
            "success=false must leave lastOpened unchanged")
        assertEquals(entry.readStatus, result.readStatus,
            "success=false must leave readStatus unchanged")
    }

    // ── Edge-case @Example tests ──────────────────────────────────────────────

    private fun baseEntry() = FileEntry(
        id = 1L,
        title = "sample",
        originalFileName = "sample.pdf",
        uri = "content://fake/sample",
        mimeType = "application/pdf",
        fileType = FileType.PDF,
        categoryId = 1L,
        dateAdded = 0L,
    )

    @Example
    fun successIncrementOpenCountFromZero() {
        val entry = baseEntry().copy(openCount = 0, lastOpened = null)
        val now = 1_700_000_000_000L

        val result = OpenCount.onDispatch(entry, success = true, now = now)

        assertEquals(1, result.openCount, "openCount must become 1 when starting from 0")
        assertEquals(now, result.lastOpened, "lastOpened must be set to now")
    }

    @Example
    fun successDoesNotChangeReadStatus() {
        val entry = baseEntry().copy(readStatus = ReadStatus.READING)
        val now = 1_700_000_000_000L

        val result = OpenCount.onDispatch(entry, success = true, now = now)

        assertEquals(ReadStatus.READING, result.readStatus,
            "readStatus must remain READING after a successful open")
    }

    @Example
    fun failureReturnsExactSameInstance() {
        val entry = baseEntry()
        val now = 1_700_000_000_000L

        val result = OpenCount.onDispatch(entry, success = false, now = now)

        assertSame(entry, result, "success=false must return the exact same object reference")
    }

    @Example
    fun failureLeavesOpenCountUnchanged() {
        val entry = baseEntry().copy(openCount = 42)
        val now = 1_700_000_000_000L

        val result = OpenCount.onDispatch(entry, success = false, now = now)

        assertEquals(42, result.openCount, "openCount must remain 42 after a failed open")
    }

    @Example
    fun failureLeavesLastOpenedUnchanged() {
        val entry = baseEntry().copy(lastOpened = 12345L)
        val now = 1_700_000_000_000L

        val result = OpenCount.onDispatch(entry, success = false, now = now)

        assertEquals(12345L, result.lastOpened, "lastOpened must remain 12345L after a failed open")
    }
}
