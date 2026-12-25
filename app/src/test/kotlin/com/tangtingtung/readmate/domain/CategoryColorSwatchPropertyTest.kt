package com.tangtingtung.readmate.domain

import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.Example
import net.jqwik.api.ForAll
import net.jqwik.api.GenerationMode
import net.jqwik.api.Property
import net.jqwik.api.Provide
import net.jqwik.api.constraints.IntRange
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue

/**
 * Property-based tests for [CategoryRules.isValidSwatch].
 *
 * Covers Design Property 20:
 *   For all proposed category colors, a color is accepted exactly when it is
 *   one of the 8 curated swatch values (indices 0–7).
 *
 * **Validates: Requirements 18.5**
 * - Req 18.5: THE app SHALL let the user pick a category color only from the
 *   8 curated swatches, not from a free color picker.
 */
class CategoryColorSwatchPropertyTest {

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /**
     * Generates integers strictly outside the valid swatch range (< 0 or > 7).
     */
    @Provide
    fun outOfRangeIndices(): Arbitrary<Int> =
        Arbitraries.integers()
            .filter { it < 0 || it > 7 }

    // ── Property 20A: every valid swatch index is accepted ───────────────────

    /**
     * Property 20A — For any index in 0..7 (the 8 curated swatches),
     * [CategoryRules.isValidSwatch] must return true.
     *
     * `@IntRange` pins the generated integers to [0, 7] so every draw is a
     * valid swatch index.
     *
     * **Validates: Requirements 18.5**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun validSwatchIndexIsAccepted(
        @ForAll @IntRange(min = 0, max = 7) colorIndex: Int,
    ) {
        assertTrue(
            CategoryRules.isValidSwatch(colorIndex),
            "Swatch index $colorIndex (in 0..7) must be accepted",
        )
    }

    // ── Property 20B: every index outside 0..7 is rejected ───────────────────

    /**
     * Property 20B — For any integer outside [0, 7],
     * [CategoryRules.isValidSwatch] must return false.
     *
     * This confirms that the validator does not silently wrap, clamp, or
     * accept arbitrary integers.
     *
     * **Validates: Requirements 18.5**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun outOfRangeIndexIsRejected(
        @ForAll("outOfRangeIndices") colorIndex: Int,
    ) {
        assertFalse(
            CategoryRules.isValidSwatch(colorIndex),
            "Swatch index $colorIndex (outside 0..7) must be rejected",
        )
    }

    // ── Property 20C: boundary exactness ─────────────────────────────────────

    /**
     * Property 20C — Indices just outside the valid boundary (−1 and 8) are
     * always rejected, confirming the range is exactly [0, 7] and not [−1, 8]
     * or any other interval.
     *
     * **Validates: Requirements 18.5**
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun boundaryIndicesAreRejected(
        @ForAll @IntRange(min = 0, max = 7) validIndex: Int,
    ) {
        // The two boundary neighbors must both be invalid.
        assertFalse(
            CategoryRules.isValidSwatch(-1),
            "Index -1 (just below the lower bound) must be rejected",
        )
        assertFalse(
            CategoryRules.isValidSwatch(8),
            "Index 8 (just above the upper bound) must be rejected",
        )
        // And the original valid index must still be accepted.
        assertTrue(
            CategoryRules.isValidSwatch(validIndex),
            "Valid index $validIndex must remain accepted",
        )
    }

    // ── Property 20D: isValidSwatch is pure (idempotent) ─────────────────────

    /**
     * Property 20D — [CategoryRules.isValidSwatch] is a pure function: calling
     * it twice with the same index always yields the same result.
     *
     * **Validates: Requirements 18.5**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun isValidSwatchIsPure(
        @ForAll @IntRange(min = -100, max = 107) colorIndex: Int,
    ) {
        val first = CategoryRules.isValidSwatch(colorIndex)
        val second = CategoryRules.isValidSwatch(colorIndex)
        assert(first == second) {
            "isValidSwatch($colorIndex) returned $first then $second — must be deterministic"
        }
    }

    // ── Edge-case @Example tests ──────────────────────────────────────────────

    @Example fun index0IsAccepted()  = assertTrue(CategoryRules.isValidSwatch(0),  "Index 0 must be accepted")
    @Example fun index7IsAccepted()  = assertTrue(CategoryRules.isValidSwatch(7),  "Index 7 must be accepted")
    @Example fun index3IsAccepted()  = assertTrue(CategoryRules.isValidSwatch(3),  "Index 3 must be accepted")
    @Example fun indexNeg1IsRejected() = assertFalse(CategoryRules.isValidSwatch(-1), "Index -1 must be rejected")
    @Example fun index8IsRejected()  = assertFalse(CategoryRules.isValidSwatch(8),  "Index 8 must be rejected")
    @Example fun index100IsRejected() = assertFalse(CategoryRules.isValidSwatch(100), "Index 100 must be rejected")
    @Example fun intMinIsRejected()  = assertFalse(CategoryRules.isValidSwatch(Int.MIN_VALUE), "Int.MIN_VALUE must be rejected")
    @Example fun intMaxIsRejected()  = assertFalse(CategoryRules.isValidSwatch(Int.MAX_VALUE), "Int.MAX_VALUE must be rejected")
}
