package com.tangtingtung.readmate.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room entity for a File Entry in the catalog.
 *
 * [categoryId] defaults to 1 (Uncategorized) so that SET DEFAULT on the foreign key
 * correctly relocates entries when their category is deleted (R7.7).
 *
 * [fileType] and [readStatus] are stored as Strings via [com.tangtingtung.readmate.data.local.Converters].
 *
 * Requirements: 7.7, 10.7
 */
@Entity(
    tableName = "file_entries",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_DEFAULT,
        )
    ],
    indices = [Index("categoryId"), Index("uri")],
)
data class FileEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val originalFileName: String,
    val uri: String,
    val mimeType: String,
    /** Stored as String via Converters. */
    val fileType: String,
    val sizeBytes: Long? = null,
    /** Defaults to 1 (Uncategorized) so SET DEFAULT works on category deletion. */
    @ColumnInfo(defaultValue = "1") val categoryId: Long = 1L,
    val isFavorite: Boolean = false,
    val isPinned: Boolean = false,
    /** Stored as String via Converters. */
    val readStatus: String = "UNREAD",
    val note: String = "",
    val dateAdded: Long,
    val lastOpened: Long? = null,
    val openCount: Int = 0,
    val thumbnailPath: String? = null,
    val broken: Boolean = false,
)
