package com.tangtingtung.readmate.data.local

import androidx.room.TypeConverter
import com.tangtingtung.readmate.domain.model.FileType
import com.tangtingtung.readmate.domain.model.ReadStatus

/**
 * Room TypeConverters for enum fields that are persisted as Strings.
 *
 * Both converters are null-safe: a null or unrecognised String falls back to
 * the enum's default ([FileType.PDF] / [ReadStatus.UNREAD]) so the database
 * never yields a null for a non-nullable domain field.
 */
class Converters {

    // ── FileType ──────────────────────────────────────────────────────────────

    @TypeConverter
    fun fileTypeToString(value: FileType): String = value.name

    @TypeConverter
    fun stringToFileType(value: String): FileType =
        FileType.entries.firstOrNull { it.name == value } ?: FileType.PDF

    // ── ReadStatus ────────────────────────────────────────────────────────────

    @TypeConverter
    fun readStatusToString(value: ReadStatus): String = value.name

    @TypeConverter
    fun stringToReadStatus(value: String): ReadStatus =
        ReadStatus.entries.firstOrNull { it.name == value } ?: ReadStatus.UNREAD
}
