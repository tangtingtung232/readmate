package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.AddFiles
import net.jqwik.api.Example
import org.junit.jupiter.api.Assertions.assertEquals

/**
 * Example-based tests for [AddFiles.titleFromFileName] with hyphenated and underscored names.
 *
 * Verifies that every character — including hyphens, underscores, and intermediate dots —
 * is preserved, and that only the single final extension is stripped.
 *
 * Validates: Requirements 26.3
 */
class AddFilesTitleExampleTest {

    @Example
    fun `hyphenated name strips only pdf extension`() {
        assertEquals(
            "laporan-keuangan-2025-final",
            AddFiles.titleFromFileName("laporan-keuangan-2025-final.pdf"),
        )
    }

    @Example
    fun `underscored name strips only docx extension`() {
        assertEquals(
            "my_file_name",
            AddFiles.titleFromFileName("my_file_name.docx"),
        )
    }

    @Example
    fun `name with multiple dots strips only final extension`() {
        assertEquals(
            "report.2025.01",
            AddFiles.titleFromFileName("report.2025.01.pdf"),
        )
    }

    @Example
    fun `name with hyphens and underscores and intermediate dot strips only xlsx extension`() {
        assertEquals(
            "file-with-hyphens.and_underscores",
            AddFiles.titleFromFileName("file-with-hyphens.and_underscores.xlsx"),
        )
    }

    @Example
    fun `simple name strips only txt extension`() {
        assertEquals(
            "simple",
            AddFiles.titleFromFileName("simple.txt"),
        )
    }

    @Example
    fun `name with no extension is kept as-is`() {
        assertEquals(
            "no_extension",
            AddFiles.titleFromFileName("no_extension"),
        )
    }

    @Example
    fun `compound extension strips only final gz leaving tar`() {
        assertEquals(
            "archive.tar",
            AddFiles.titleFromFileName("archive.tar.gz"),
        )
    }

    @Example
    fun `mixed hyphen and underscore name strips only mp4 extension`() {
        assertEquals(
            "video-tutorial_01",
            AddFiles.titleFromFileName("video-tutorial_01.mp4"),
        )
    }
}
