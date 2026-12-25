package com.tangtingtung.readmate.ui.screen

import com.tangtingtung.readmate.R
import com.tangtingtung.readmate.domain.model.FileType
import com.tangtingtung.readmate.domain.model.ReadStatus
import net.jqwik.api.Example
import org.junit.jupiter.api.Assertions.assertEquals

/**
 * Unit tests for the detail screen's label resource mappings.
 *
 * Validates: Requirements 2.5, 16.1, 16.2
 */
class FileDetailLabelsTest {

    @Example
    fun primaryActionLabelMatchesFileType() {
        val expected = mapOf(
            FileType.PDF to R.string.action_read,
            FileType.EPUB to R.string.action_read,
            FileType.WORD to R.string.action_read,
            FileType.EXCEL to R.string.action_read,
            FileType.POWERPOINT to R.string.action_read,
            FileType.TEXT to R.string.action_read,
            FileType.VIDEO to R.string.action_watch,
            FileType.AUDIO to R.string.action_listen,
        )
        assertEquals(FileType.entries.toSet(), expected.keys)
        for ((type, res) in expected) {
            assertEquals(res, primaryActionLabelRes(type), "primary label for $type")
        }
    }

    @Example
    fun everyFileTypeHasDistinctTypeLabel() {
        val labels = FileType.entries.map { fileTypeLabelRes(it) }
        assertEquals(labels.size, labels.toSet().size)
    }

    @Example
    fun everyReadStatusHasDistinctLabel() {
        assertEquals(R.string.status_unread, readStatusLabelRes(ReadStatus.UNREAD))
        assertEquals(R.string.status_reading, readStatusLabelRes(ReadStatus.READING))
        assertEquals(R.string.status_finished, readStatusLabelRes(ReadStatus.FINISHED))
    }
}
