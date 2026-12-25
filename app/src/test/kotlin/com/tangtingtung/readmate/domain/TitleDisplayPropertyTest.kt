package com.tangtingtung.readmate.domain

import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.ForAll
import net.jqwik.api.GenerationMode
import net.jqwik.api.Property
import net.jqwik.api.Provide
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue

/**
 * Property-based tests for [TitleDisplay.titleForCard].
 *
 * Covers Design Property 31:
 *   For all title strings, [TitleDisplay.titleForCard] inserts U+200B after every
 *   plain hyphen and leaves all other characters unchanged.
 *
 * Validates: Requirements 33.1, 33.2, 33.3
 */
class TitleDisplayPropertyTest {

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /**
     * Generates arbitrary title strings that may contain hyphens, alphanumerics,
     * spaces, Unicode letters, and other printable characters — but never U+200B
     * itself, so the round-trip assertion is unambiguous.
     */
    @Provide
    fun titles(): Arbitrary<String> =
        Arbitraries.strings()
            .withCharRange('\u0020', '\u007E')   // printable ASCII (includes '-')
            .withChars('à', 'é', 'ñ', 'ü', '中', '한')  // a handful of non-ASCII chars
            .ofMinLength(0)
            .ofMaxLength(80)
            .filter { '\u200B' !in it }          // exclude any pre-existing ZWSPs

    // ── Property 31A: round-trip ───────────────────────────────────────────────

    /**
     * Property 31A — Stripping every U+200B from the output equals the original input.
     *
     * Validates: Requirements 33.1
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun strippingZeroWidthSpacesRecoversOriginalInput(
        @ForAll("titles") title: String,
    ) {
        val result = TitleDisplay.titleForCard(title)
        val stripped = result.replace("\u200B", "")

        assertEquals(
            title,
            stripped,
            "Stripping U+200B from titleForCard(\"$title\") must yield the original string",
        )
    }

    // ── Property 31B: every hyphen is immediately followed by U+200B ──────────

    /**
     * Property 31B — Every plain hyphen ('-') in the input is immediately followed
     * by U+200B in the output.
     *
     * Validates: Requirements 33.2
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun everyHyphenIsImmediatelyFollowedByZeroWidthSpace(
        @ForAll("titles") title: String,
    ) {
        val result = TitleDisplay.titleForCard(title)

        result.forEachIndexed { index, ch ->
            if (ch == '-') {
                assertTrue(
                    index + 1 < result.length && result[index + 1] == '\u200B',
                    "Hyphen at index $index in output must be followed by U+200B " +
                        "(title=\"$title\", output=\"$result\")",
                )
            }
        }
    }

    // ── Property 31C: no character other than U+200B is inserted or removed ───

    /**
     * Property 31C — The output contains no U+200B except immediately after each
     * hyphen; in other words the number of U+200B characters in the output equals
     * the number of hyphens in the input.
     *
     * Validates: Requirements 33.3
     */
    @Property(tries = 500, generation = GenerationMode.RANDOMIZED)
    fun zeroWidthSpaceCountEqualsHyphenCount(
        @ForAll("titles") title: String,
    ) {
        val result = TitleDisplay.titleForCard(title)

        val hyphenCount = title.count { it == '-' }
        val zwspCount = result.count { it == '\u200B' }

        assertEquals(
            hyphenCount,
            zwspCount,
            "Number of U+200B in output ($zwspCount) must equal number of hyphens " +
                "in input ($hyphenCount) for title=\"$title\"",
        )
    }

    // ── Edge-case examples ────────────────────────────────────────────────────

    @net.jqwik.api.Example
    fun emptyStringRemainsEmpty() {
        assertEquals("", TitleDisplay.titleForCard(""))
    }

    @net.jqwik.api.Example
    fun noHyphensLeavesStringUnchanged() {
        val title = "ReadMate is great"
        assertEquals(title, TitleDisplay.titleForCard(title))
    }

    @net.jqwik.api.Example
    fun singleHyphenGetsZwspInserted() {
        assertEquals("-\u200B", TitleDisplay.titleForCard("-"))
    }

    @net.jqwik.api.Example
    fun multipleHyphensEachGetZwsp() {
        val input = "1-e-book-fundamental-excel"
        val expected = "1-\u200Be-\u200Bbook-\u200Bfundamental-\u200Bexcel"
        assertEquals(expected, TitleDisplay.titleForCard(input))
    }

    @net.jqwik.api.Example
    fun consecutiveHyphensEachGetZwsp() {
        // "--" becomes "-\u200B-\u200B"
        val input = "--"
        val expected = "-\u200B-\u200B"
        assertEquals(expected, TitleDisplay.titleForCard(input))
    }

    @net.jqwik.api.Example
    fun trailingHyphenGetsZwsp() {
        val input = "title-"
        val expected = "title-\u200B"
        assertEquals(expected, TitleDisplay.titleForCard(input))
    }

    @net.jqwik.api.Example
    fun leadingHyphenGetsZwsp() {
        val input = "-title"
        val expected = "-\u200Btitle"
        assertEquals(expected, TitleDisplay.titleForCard(input))
    }
}
