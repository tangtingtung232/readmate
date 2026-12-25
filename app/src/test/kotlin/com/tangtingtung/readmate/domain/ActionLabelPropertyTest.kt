package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.FileType
import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.Example
import net.jqwik.api.ForAll
import net.jqwik.api.GenerationMode
import net.jqwik.api.Property
import net.jqwik.api.Provide
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull

/**
 * Property-based tests for [ActionLabel.forFileType].
 *
 * Covers Design Property 6:
 *   For all [FileType] values, the label function returns exactly one label:
 *   "Read" for PDF/EPUB/document types, "Watch" for VIDEO, "Listen" for AUDIO,
 *   and "Open" otherwise. It is defined for every [FileType] value (totality).
 *
 * Validates: Requirements 2.5
 */
class ActionLabelPropertyTest {

    // ── Arbitrary providers ───────────────────────────────────────────────────

    @Provide
    fun fileTypes(): Arbitrary<FileType> = Arbitraries.of(*FileType.values())

    @Provide
    fun readTypes(): Arbitrary<FileType> =
        Arbitraries.of(FileType.PDF, FileType.EPUB, FileType.WORD, FileType.EXCEL, FileType.POWERPOINT, FileType.TEXT)

    // ── Property A: totality — every FileType produces a non-null, non-blank label ─

    /**
     * Property 6A — The label function is total: for every [FileType] value it returns
     * a non-null, non-blank string.
     *
     * Validates: Requirements 2.5
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun labelIsDefinedForAllFileTypes(@ForAll("fileTypes") type: FileType) {
        val label = ActionLabel.forFileType(type)

        assertNotNull(label, "label must not be null for type $type")
        assertFalse(label.isBlank(), "label must not be blank for type $type")
    }

    /**
     * Property 6B — The label is always one of the four known values, never an
     * unexpected string.
     *
     * Validates: Requirements 2.5
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun labelIsOneOfTheKnownValues(@ForAll("fileTypes") type: FileType) {
        val label = ActionLabel.forFileType(type)
        val knownLabels = setOf(
            ActionLabel.LABEL_READ,
            ActionLabel.LABEL_WATCH,
            ActionLabel.LABEL_LISTEN,
            ActionLabel.LABEL_OPEN,
        )

        assert(label in knownLabels) {
            "label '$label' for type $type is not one of the known labels $knownLabels"
        }
    }

    /**
     * Property 6C — Document types (PDF, EPUB, WORD, EXCEL, POWERPOINT, TEXT) all map
     * to "Read".
     *
     * Validates: Requirements 2.5
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun documentTypesMapToRead(@ForAll("readTypes") type: FileType) {
        assertEquals(
            ActionLabel.LABEL_READ,
            ActionLabel.forFileType(type),
            "type $type must map to '${ActionLabel.LABEL_READ}'",
        )
    }

    // ── Example tests: exact label per FileType ───────────────────────────────

    @Example
    fun pdfMapsToRead() =
        assertEquals(ActionLabel.LABEL_READ, ActionLabel.forFileType(FileType.PDF))

    @Example
    fun epubMapsToRead() =
        assertEquals(ActionLabel.LABEL_READ, ActionLabel.forFileType(FileType.EPUB))

    @Example
    fun wordMapsToRead() =
        assertEquals(ActionLabel.LABEL_READ, ActionLabel.forFileType(FileType.WORD))

    @Example
    fun excelMapsToRead() =
        assertEquals(ActionLabel.LABEL_READ, ActionLabel.forFileType(FileType.EXCEL))

    @Example
    fun powerpointMapsToRead() =
        assertEquals(ActionLabel.LABEL_READ, ActionLabel.forFileType(FileType.POWERPOINT))

    @Example
    fun textMapsToRead() =
        assertEquals(ActionLabel.LABEL_READ, ActionLabel.forFileType(FileType.TEXT))

    @Example
    fun videoMapsToWatch() =
        assertEquals(ActionLabel.LABEL_WATCH, ActionLabel.forFileType(FileType.VIDEO))

    @Example
    fun audioMapsToListen() =
        assertEquals(ActionLabel.LABEL_LISTEN, ActionLabel.forFileType(FileType.AUDIO))

    /**
     * Exhaustive check: every FileType enum constant is covered and maps to the
     * expected label. This complements the property tests with a deterministic
     * full-coverage assertion.
     *
     * Validates: Requirements 2.5
     */
    @Example
    fun allFileTypesExhaustiveCheck() {
        val expected = mapOf(
            FileType.PDF        to ActionLabel.LABEL_READ,
            FileType.WORD       to ActionLabel.LABEL_READ,
            FileType.EXCEL      to ActionLabel.LABEL_READ,
            FileType.POWERPOINT to ActionLabel.LABEL_READ,
            FileType.EPUB       to ActionLabel.LABEL_READ,
            FileType.TEXT       to ActionLabel.LABEL_READ,
            FileType.VIDEO      to ActionLabel.LABEL_WATCH,
            FileType.AUDIO      to ActionLabel.LABEL_LISTEN,
        )

        // Verify total coverage: every FileType has an expectation
        val covered = expected.keys
        val declared = FileType.values().toSet()
        assertEquals(declared, covered,
            "The exhaustive map must cover every declared FileType")

        // Verify each mapping
        for ((type, expectedLabel) in expected) {
            assertEquals(
                expectedLabel,
                ActionLabel.forFileType(type),
                "type $type must map to '$expectedLabel'",
            )
        }
    }
}
