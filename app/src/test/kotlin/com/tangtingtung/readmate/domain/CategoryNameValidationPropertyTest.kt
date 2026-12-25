package com.tangtingtung.readmate.domain

import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.Assume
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
 * Property-based tests for [CategoryRules.isAcceptable].
 *
 * Covers Design Property 12:
 *   For all proposed names and existing name lists, acceptance holds exactly
 *   when the trimmed name is non-blank and no existing name matches it
 *   case-insensitively; a rejected submission leaves state unchanged.
 *
 * **Validates: Requirements 7.4, 7.5**
 * - Req 7.4: IF the user submits a Category name that is empty, THE app SHALL
 *   reject the submission and keep the Category unchanged.
 * - Req 7.5: IF the user submits a Category name that duplicates an existing
 *   Category name ignoring case, THE app SHALL reject the submission and keep
 *   the Category unchanged.
 */
class CategoryNameValidationPropertyTest {

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /**
     * Generates non-blank category names composed of printable ASCII characters.
     * Names may contain interior spaces and mixed case; they are always non-empty.
     */
    @Provide
    fun categoryNames(): Arbitrary<String> =
        Arbitraries.strings()
            .withCharRange(' ', '~')     // printable ASCII, includes spaces and letters
            .ofMinLength(1).ofMaxLength(32)
            .filter { it.trim().isNotBlank() }   // must be non-blank after trim

    /**
     * Generates a list of 0–10 existing category names (non-blank after trim).
     */
    @Provide
    fun existingNameLists(): Arbitrary<List<String>> =
        categoryNames().list().ofMinSize(0).ofMaxSize(10)

    /**
     * Generates whitespace-only strings (spaces and/or tabs).
     */
    @Provide
    fun blankNames(): Arbitrary<String> =
        Arbitraries.strings()
            .withChars(' ', '\t', '\r', '\n')
            .ofMinLength(0).ofMaxLength(16)

    // ── Property 12A: blank/whitespace-only names are always rejected ─────────

    /**
     * Property 12A — A blank or whitespace-only name must always be rejected
     * regardless of the existing name list.
     *
     * Covers the empty-string and whitespace sub-cases of Design Property 12.
     *
     * **Validates: Requirements 7.4**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun blankNameIsAlwaysRejected(
        @ForAll("blankNames") name: String,
        @ForAll("existingNameLists") others: List<String>,
    ) {
        assertFalse(
            CategoryRules.isAcceptable(name, others),
            "Blank/whitespace-only name '$name' must always be rejected " +
                "(others=${others.size})",
        )
    }

    // ── Property 12B: case-insensitive duplicate names are always rejected ────

    /**
     * Property 12B — When the proposed name matches any existing name
     * case-insensitively (after trimming both), [CategoryRules.isAcceptable]
     * must return false.
     *
     * We pick one element from [others] and vary its case to produce the
     * duplicate, covering exact-match, all-uppercase, and all-lowercase variants.
     *
     * **Validates: Requirements 7.5**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun caseInsensitiveDuplicateIsRejected(
        @ForAll("existingNameLists") others: List<String>,
        @ForAll("categoryNames") extra: String,
    ) {
        // We need at least one name to duplicate; skip if list is empty.
        Assume.that(others.isNotEmpty())

        val duplicateBase = others.first().trim()

        // Exact case duplicate
        assertFalse(
            CategoryRules.isAcceptable(duplicateBase, others),
            "Exact-case duplicate '$duplicateBase' must be rejected",
        )

        // All-uppercase variant
        assertFalse(
            CategoryRules.isAcceptable(duplicateBase.uppercase(), others),
            "Uppercase duplicate '${duplicateBase.uppercase()}' must be rejected",
        )

        // All-lowercase variant
        assertFalse(
            CategoryRules.isAcceptable(duplicateBase.lowercase(), others),
            "Lowercase duplicate '${duplicateBase.lowercase()}' must be rejected",
        )
    }

    // ── Property 12C: trimmed non-blank name with no match is accepted ────────

    /**
     * Property 12C — A non-blank name that has no case-insensitive match in
     * [others] must always be accepted.
     *
     * We generate a fresh name and an [others] list that is guaranteed not to
     * contain any case-insensitive match, confirming the positive acceptance path.
     *
     * **Validates: Requirements 7.4, 7.5**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun uniqueNonBlankNameIsAccepted(
        @ForAll("categoryNames") name: String,
        @ForAll("existingNameLists") others: List<String>,
    ) {
        val trimmedName = name.trim()
        // Skip when others already contains a case-insensitive match.
        Assume.that(others.none { it.trim().lowercase() == trimmedName.lowercase() })

        assertTrue(
            CategoryRules.isAcceptable(name, others),
            "Non-blank name '$name' absent from others must be accepted " +
                "(others=${others.size})",
        )
    }

    // ── Property 12D: state immutability — pure function idempotency ──────────

    /**
     * Property 12D — [CategoryRules.isAcceptable] is a pure function: calling it
     * twice with the same arguments always returns the same result.  This confirms
     * that the [others] list (representing existing category state) is not mutated
     * by the call; "rejected submission leaves state unchanged".
     *
     * **Validates: Requirements 7.4, 7.5**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun isAcceptableIsPureAndIdempotent(
        @ForAll("categoryNames") name: String,
        @ForAll("existingNameLists") others: List<String>,
    ) {
        val snapshotBefore = others.toList()

        val firstCall = CategoryRules.isAcceptable(name, others)
        val secondCall = CategoryRules.isAcceptable(name, others)

        assertEquals(firstCall, secondCall,
            "isAcceptable must return the same result on repeated calls with identical inputs")

        assertEquals(
            snapshotBefore,
            others,
            "isAcceptable must not mutate the 'others' list",
        )
    }

    // ── Property 12E: trimming whitespace from the proposed name ─────────────

    /**
     * Property 12E — A name surrounded by leading/trailing whitespace is treated
     * the same as its trimmed version: if the trimmed name is a duplicate it is
     * rejected; if the trimmed name is unique and non-blank it is accepted.
     *
     * **Validates: Requirements 7.4, 7.5**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun leadingTrailingWhitespaceIsTrimmedBeforeValidation(
        @ForAll("categoryNames") name: String,
        @ForAll("existingNameLists") others: List<String>,
    ) {
        val paddedName = "   $name   "
        val trimmedName = name.trim()

        // The result for the padded name must equal the result for the trimmed name.
        assertEquals(
            CategoryRules.isAcceptable(trimmedName, others),
            CategoryRules.isAcceptable(paddedName, others),
            "Padded name '$paddedName' must behave identically to trimmed '$trimmedName'",
        )
    }

    // ── Edge-case @Example tests ──────────────────────────────────────────────

    @Example
    fun emptyStringIsRejected() {
        assertFalse(CategoryRules.isAcceptable("", emptyList()),
            "Empty string must be rejected")
    }

    @Example
    fun singleSpaceIsRejected() {
        assertFalse(CategoryRules.isAcceptable(" ", emptyList()),
            "Single space must be rejected")
    }

    @Example
    fun tabsAndSpacesOnlyIsRejected() {
        assertFalse(CategoryRules.isAcceptable("  \t\t  ", emptyList()),
            "Whitespace-only name must be rejected")
    }

    @Example
    fun uniqueNameWithEmptyOthersIsAccepted() {
        assertTrue(CategoryRules.isAcceptable("Novel", emptyList()),
            "Non-blank unique name with no others must be accepted")
    }

    @Example
    fun exactCaseDuplicateIsRejected() {
        assertFalse(CategoryRules.isAcceptable("Novel", listOf("Novel")),
            "Exact-case duplicate must be rejected")
    }

    @Example
    fun uppercaseDuplicateIsRejected() {
        assertFalse(CategoryRules.isAcceptable("NOVEL", listOf("Novel")),
            "Uppercase duplicate must be rejected")
    }

    @Example
    fun lowercaseDuplicateIsRejected() {
        assertFalse(CategoryRules.isAcceptable("novel", listOf("Novel")),
            "Lowercase duplicate must be rejected")
    }

    @Example
    fun mixedCaseDuplicateIsRejected() {
        assertFalse(CategoryRules.isAcceptable("nOvEl", listOf("Novel")),
            "Mixed-case duplicate must be rejected")
    }

    @Example
    fun nameMatchingSecondOtherIsRejected() {
        assertFalse(
            CategoryRules.isAcceptable("Comics", listOf("Novel", "Comics", "Science")),
            "Name matching the second other must be rejected",
        )
    }

    @Example
    fun nameNotMatchingAnyOtherIsAccepted() {
        assertTrue(
            CategoryRules.isAcceptable("History", listOf("Novel", "Comics", "Science")),
            "Name absent from others must be accepted",
        )
    }

    @Example
    fun paddedNameMatchingOtherIsRejected() {
        assertFalse(
            CategoryRules.isAcceptable("  Novel  ", listOf("Novel")),
            "Padded name matching an existing name (after trim) must be rejected",
        )
    }

    @Example
    fun paddedUniqueNameIsAccepted() {
        assertTrue(
            CategoryRules.isAcceptable("  History  ", listOf("Novel", "Comics")),
            "Padded unique name must be accepted",
        )
    }
}
