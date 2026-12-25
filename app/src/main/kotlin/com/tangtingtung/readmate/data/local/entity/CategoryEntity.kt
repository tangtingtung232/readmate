package com.tangtingtung.readmate.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity for a Category row.
 *
 * The reserved Uncategorized row (id = 1) is seeded via [AppDatabase.SEED_CALLBACK]
 * on first database creation, followed by the 18 Default Categories (v1.1,
 * Requirement 21.4). All entries whose category is deleted are relocated to this
 * row via [FileEntryEntity.categoryId] SET DEFAULT.
 *
 * v1.1 fields (Requirement 21):
 *  - [defaultKey]: the stable key from
 *    `com.tangtingtung.readmate.domain.DefaultCategories` for a seeded Default
 *    Category row; null for user-created rows and Uncategorized.
 *  - [nameUserOwned]: true once the user renames a Default Category to a
 *    User-owned Name; the stored `name` then displays unchanged in every language.
 *
 * The `nameUserOwned` default value matches the `MIGRATION_1_2` ALTER statement
 * and Room's expected schema exactly.
 *
 * Requirements: 7.3, 7.7, 21.4, 21.5, 21.6
 */
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorSwatch: Int,
    val iconKey: String,
    val customCoverPath: String? = null,
    val defaultKey: String? = null,
    @ColumnInfo(defaultValue = "0") val nameUserOwned: Boolean = false,
)
