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

/**
 * Property test: Home and Smart Collection counts (Design Property 27).
 *
 * For all catalogs, [HomeCounts.of] returns:
 *   - [HomeCounts.total]    == entries.size
 *   - [HomeCounts.reading]  == entries.count { it.readStatus == ReadStatus.READING }
 *   - [HomeCounts.finished] == entries.count { it.readStatus == ReadStatus.FINISHED }
 *   - [HomeCounts.frequent] == entries.count { it.openCount >= 1 }  (uncapped)
 *
 * **Validates: Requirements 25.4, 23.7**
 */
class HomeCountsPropertyTest {

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /** A single [FileEntry] with randomly generated readStatus and openCount. */
    @Provide
    fun fileEntries(): Arbitrary<FileEntry> =
        combine(
            Arbitraries.longs().between(1L, 100_000L),          // id
            Arbitraries.of(*ReadStatus.entries.toTypedArray()),  // readStatus
            Arbitraries.integers().between(0, 20),               // openCount
            Arbitraries.of(*FileType.entries.toTypedArray()),    // fileType
        ) { id, readStatus, openCount, fileType ->
            FileEntry(
                id = id,
                title = "entry$id",
                originalFileName = "entry$id.pdf",
                uri = "content://fake/$id",
                mimeType = "application/pdf",
                fileType = fileType,
                sizeBytes = null,
                categoryId = 1L,
                isFavorite = false,
                isPinned = false,
                readStatus = readStatus,
                note = "",
                dateAdded = 0L,
                lastOpened = null,
                openCount = openCount,
                thumbnailPath = null,
                broken = false,
            )
        }

    /** A list of 0–30 [FileEntry] instances. */
    @Provide
    fun catalogs(): Arbitrary<List<FileEntry>> =
        fileEntries().list().ofMinSize(0).ofMaxSize(30)

    // ── Property 27 ──────────────────────────────────────────────────────────

    /**
     * Property 27 — All four counts in [HomeCounts.of] must equal their direct
     * definitions over the same list.
     *
     * Covers total, reading, finished, and uncapped frequent in one shot.
     *
     * **Validates: Requirements 25.4, 23.7**
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun homeCountsMatchDirectDefinitions(
        @ForAll("catalogs") entries: List<FileEntry>,
    ) {
        val counts = HomeCounts.of(entries)

        assertEquals(
            entries.size,
            counts.total,
            "total must equal the catalog size (${entries.size})",
        )
        assertEquals(
            entries.count { it.readStatus == ReadStatus.READING },
            counts.reading,
            "reading must equal the number of READING entries",
        )
        assertEquals(
            entries.count { it.readStatus == ReadStatus.FINISHED },
            counts.finished,
            "finished must equal the number of FINISHED entries",
        )
        assertEquals(
            entries.count { it.openCount >= 1 },
            counts.frequent,
            "frequent must equal the number of entries with openCount >= 1, with no cap",
        )
    }

    // ── Property: frequent count is strictly uncapped ─────────────────────────

    /**
     * When the catalog has more than 5 entries with openCount >= 1, [HomeCounts.frequent]
     * must still equal the full count, not be capped at 5 (the old v1.0 behavior).
     *
     * **Validates: Requirements 25.4**
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun frequentCountIsUncapped(
        @ForAll("catalogs") base: List<FileEntry>,
    ) {
        // Build a catalog that guarantees at least 6 frequent entries on top of base.
        val frequentEntries = (1..6).map { i ->
            FileEntry(
                id = 900_000L + i,
                title = "frequent$i",
                originalFileName = "frequent$i.pdf",
                uri = "content://fake/frequent$i",
                mimeType = "application/pdf",
                fileType = FileType.PDF,
                categoryId = 1L,
                dateAdded = 0L,
                openCount = i,          // all >= 1
                readStatus = ReadStatus.UNREAD,
            )
        }
        val catalog = base + frequentEntries

        val counts = HomeCounts.of(catalog)
        val expectedFrequent = catalog.count { it.openCount >= 1 }

        assertEquals(
            expectedFrequent,
            counts.frequent,
            "frequent must count all ${expectedFrequent} entries with openCount >= 1, " +
                "not be capped at 5 (old behavior). Catalog size: ${catalog.size}",
        )
    }

    // ── Edge-case @Example tests ──────────────────────────────────────────────

    private fun entry(id: Long, readStatus: ReadStatus, openCount: Int) = FileEntry(
        id = id,
        title = "e$id",
        originalFileName = "e$id.pdf",
        uri = "content://fake/$id",
        mimeType = "application/pdf",
        fileType = FileType.PDF,
        categoryId = 1L,
        dateAdded = 0L,
        readStatus = readStatus,
        openCount = openCount,
    )

    @Example
    fun emptyListYieldsAllZero() {
        val counts = HomeCounts.of(emptyList())
        assertEquals(0, counts.total,    "total must be 0 for empty catalog")
        assertEquals(0, counts.reading,  "reading must be 0 for empty catalog")
        assertEquals(0, counts.finished, "finished must be 0 for empty catalog")
        assertEquals(0, counts.frequent, "frequent must be 0 for empty catalog")
    }

    @Example
    fun singleReadingEntryWithOpenCount() {
        val catalog = listOf(entry(1L, ReadStatus.READING, openCount = 3))
        val counts = HomeCounts.of(catalog)

        assertEquals(1, counts.total)
        assertEquals(1, counts.reading)
        assertEquals(0, counts.finished)
        assertEquals(1, counts.frequent)
    }

    @Example
    fun unreadZeroOpenCountNotCounted() {
        val catalog = listOf(entry(1L, ReadStatus.UNREAD, openCount = 0))
        val counts = HomeCounts.of(catalog)

        assertEquals(1, counts.total)
        assertEquals(0, counts.reading)
        assertEquals(0, counts.finished)
        assertEquals(0, counts.frequent, "openCount=0 must not be counted as frequent")
    }

    @Example
    fun mixedCatalogCountsCorrectly() {
        val catalog = listOf(
            entry(1L, ReadStatus.UNREAD,   openCount = 0),
            entry(2L, ReadStatus.READING,  openCount = 1),
            entry(3L, ReadStatus.FINISHED, openCount = 5),
            entry(4L, ReadStatus.FINISHED, openCount = 0),
            entry(5L, ReadStatus.UNREAD,   openCount = 2),
            entry(6L, ReadStatus.READING,  openCount = 3),
        )
        val counts = HomeCounts.of(catalog)

        assertEquals(6, counts.total)
        assertEquals(2, counts.reading,  "reading: entries 2 and 6")
        assertEquals(2, counts.finished, "finished: entries 3 and 4")
        assertEquals(4, counts.frequent, "frequent (openCount>=1): entries 2,3,5,6 — no cap")
    }

    @Example
    fun frequentCountExceeds5() {
        // Explicit smoke test: 7 entries with openCount >= 1 must all be counted.
        val catalog = (1..7).map { i -> entry(i.toLong(), ReadStatus.UNREAD, openCount = i) }
        val counts = HomeCounts.of(catalog)

        assertEquals(7, counts.total)
        assertEquals(7, counts.frequent, "all 7 entries have openCount >= 1; cap must not apply")
    }
}
