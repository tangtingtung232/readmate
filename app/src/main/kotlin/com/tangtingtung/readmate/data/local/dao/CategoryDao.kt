package com.tangtingtung.readmate.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.tangtingtung.readmate.data.local.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO for the `categories` table.
 *
 * [getFileCounts] supports the per-category file count displayed in the UI (R7.3).
 * Deletion is propagated to [com.tangtingtung.readmate.data.local.entity.FileEntryEntity]
 * via the SET DEFAULT foreign-key action, relocating entries to Uncategorized (R7.7).
 */
@Dao
interface CategoryDao {

    @Query("SELECT * FROM categories ORDER BY name ASC")
    fun getAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(category: CategoryEntity): Long

    @Update
    suspend fun update(category: CategoryEntity)

    @Delete
    suspend fun delete(category: CategoryEntity)

    /**
     * Returns one row per category that has at least one entry, with the entry count.
     * Categories with zero entries are absent from this result; callers should treat
     * a missing category as having count = 0.
     *
     * Requirements: 7.3
     */
    @Query("SELECT categoryId, COUNT(*) as count FROM file_entries GROUP BY categoryId")
    fun getFileCounts(): Flow<List<CategoryFileCount>>

    @Query("SELECT COUNT(*) FROM file_entries WHERE categoryId = :categoryId")
    suspend fun getFileCount(categoryId: Long): Int
}

/** Projection returned by [CategoryDao.getFileCounts]. */
data class CategoryFileCount(val categoryId: Long, val count: Int)
