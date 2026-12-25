package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.domain.model.FileType
import com.tangtingtung.readmate.domain.model.ReadStatus
import net.jqwik.api.Example
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse

/**
 * Example-based tests for [TitleDisplay.titleForCard].
 *
 * Verifies the four concrete guarantees required by task 37.3:
 *  1. Every hyphen in a hyphenated title is immediately followed by U+200B, no
 *     non-breaking hyphens (U+2011) appear, and stripping U+200B recovers the
 *     original title exactly.
 *  2. A title with no hyphens is returned unchanged.
 *  3. A blank title is returned unchanged.
 *  4. Calling titleForCard does not mutate entry.title in the data model.
 *
 * Validates: Requirements 33.1, 33.2, 33.3, 33.6
 */
class TitleForCardTest {

    // ── 1. Hyphenated title: U+200B after every hyphen, no U+2011, round-trip ──

    @Example
    fun `titleForCard inserts U+200B after every hyphen in a hyphenated title`() {
        val input = "1-e-book-fundamental-excel"
        val expected = "1-\u200Be-\u200Bbook-\u200Bfundamental-\u200Bexcel"

        val result = TitleDisplay.titleForCard(input)

        assertEquals(
            expected,
            result,
            "Every hyphen must be immediately followed by U+200B",
        )
    }

    @Example
    fun `titleForCard result for hyphenated title contains no non-breaking hyphens`() {
        val input = "1-e-book-fundamental-excel"

        val result = TitleDisplay.titleForCard(input)

        assertFalse(
            '\u2011' in result,
            "titleForCard must never insert a non-breaking hyphen (U+2011); found one in \"$result\"",
        )
    }

    @Example
    fun `stripping U+200B from hyphenated title result recovers the original`() {
        val input = "1-e-book-fundamental-excel"

        val result = TitleDisplay.titleForCard(input)
        val stripped = result.replace("\u200B", "")

        assertEquals(
            input,
            stripped,
            "Stripping every U+200B from titleForCard output must yield the original input",
        )
    }

    // ── 2. No hyphens: title is returned unchanged ─────────────────────────────

    @Example
    fun `titleForCard returns a title with no hyphens unchanged`() {
        val input = "Buku Pelajaran Matematika"

        assertEquals(
            input,
            TitleDisplay.titleForCard(input),
            "A title without hyphens must pass through titleForCard unchanged",
        )
    }

    @Example
    fun `titleForCard returns an alphanumeric title with no hyphens unchanged`() {
        val input = "ReportQ4Final"

        assertEquals(
            input,
            TitleDisplay.titleForCard(input),
            "An alphanumeric title without hyphens must pass through titleForCard unchanged",
        )
    }

    // ── 3. Blank title: returned unchanged ────────────────────────────────────

    @Example
    fun `titleForCard returns a blank string unchanged`() {
        assertEquals(
            "",
            TitleDisplay.titleForCard(""),
            "A blank title must be returned as-is by titleForCard",
        )
    }

    @Example
    fun `titleForCard returns a whitespace-only title unchanged`() {
        val input = "   "

        assertEquals(
            input,
            TitleDisplay.titleForCard(input),
            "A whitespace-only title (no hyphens) must be returned unchanged by titleForCard",
        )
    }

    // ── 4. FileEntry.title is never mutated by calling titleForCard ───────────

    @Example
    fun `calling titleForCard does not mutate entry title in the data model`() {
        val originalTitle = "1-e-book-fundamental-excel"
        val entry = FileEntry(
            id = 1L,
            title = originalTitle,
            originalFileName = "1-e-book-fundamental-excel.pdf",
            uri = "content://com.example/document/42",
            mimeType = "application/pdf",
            fileType = FileType.PDF,
            categoryId = 1L,
            readStatus = ReadStatus.UNREAD,
            dateAdded = 0L,
        )

        // Call titleForCard using entry.title as the source (as card composables do)
        val displayTitle = TitleDisplay.titleForCard(entry.title)

        // The display string must have been transformed
        assertEquals(
            "1-\u200Be-\u200Bbook-\u200Bfundamental-\u200Bexcel",
            displayTitle,
            "titleForCard must return the transformed display string",
        )

        // The FileEntry's stored title must be completely untouched
        assertEquals(
            originalTitle,
            entry.title,
            "entry.title must remain unmodified after calling titleForCard",
        )
        assertFalse(
            '\u200B' in entry.title,
            "entry.title must not contain U+200B after calling titleForCard",
        )
        assertFalse(
            '\u2011' in entry.title,
            "entry.title must not contain U+2011 after calling titleForCard",
        )
    }

    @Example
    fun `titleForCard returns a new string and the entry title object is unchanged`() {
        val originalTitle = "laporan-keuangan-2025-final"
        val entry = FileEntry(
            id = 2L,
            title = originalTitle,
            originalFileName = "laporan-keuangan-2025-final.xlsx",
            uri = "content://com.example/document/99",
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            fileType = FileType.EXCEL,
            categoryId = 2L,
            readStatus = ReadStatus.UNREAD,
            dateAdded = 0L,
        )

        TitleDisplay.titleForCard(entry.title)

        // Kotlin data class with val properties guarantees immutability;
        // confirm the stored value has not changed.
        assertEquals(
            originalTitle,
            entry.title,
            "entry.title must equal the value it was constructed with after titleForCard is called",
        )
    }
}
