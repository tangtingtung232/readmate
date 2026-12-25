package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.AddFiles
import net.jqwik.api.Example
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull

/**
 * The size reported by the document provider must reach the stored entry,
 * so Detail shows the real size instead of unknown. Unknown or negative
 * sizes stay null, keeping the placeholder honest.
 */
class FileSizePropagationTest {

    @Example
    fun `provider size is stored on the new entry`() {
        val result = AddFiles.plan(
            selected = listOf(
                AddFiles.Candidate(
                    uri = "content://fake/buku.pdf",
                    displayName = "buku.pdf",
                    mime = "application/pdf",
                    sizeBytes = 1_572_864L,
                ),
            ),
            existingUris = emptySet(),
            categoryId = 1L,
            now = 1_700_000_000_000L,
        )
        assertEquals(1_572_864L, result.toInsert.single().sizeBytes)
    }

    @Example
    fun `unknown size stays null`() {
        val result = AddFiles.plan(
            selected = listOf(
                AddFiles.Candidate(
                    uri = "content://fake/buku.pdf",
                    displayName = "buku.pdf",
                    mime = "application/pdf",
                ),
            ),
            existingUris = emptySet(),
            categoryId = 1L,
            now = 1_700_000_000_000L,
        )
        assertNull(result.toInsert.single().sizeBytes)
    }

    @Example
    fun `negative size is treated as unknown`() {
        val result = AddFiles.plan(
            selected = listOf(
                AddFiles.Candidate(
                    uri = "content://fake/buku.pdf",
                    displayName = "buku.pdf",
                    mime = "application/pdf",
                    sizeBytes = -1L,
                ),
            ),
            existingUris = emptySet(),
            categoryId = 1L,
            now = 1_700_000_000_000L,
        )
        assertNull(result.toInsert.single().sizeBytes)
    }
}
