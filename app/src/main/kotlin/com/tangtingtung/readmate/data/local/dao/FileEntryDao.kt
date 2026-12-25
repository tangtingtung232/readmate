package com.tangtingtung.readmate.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.tangtingtung.readmate.data.local.entity.FileEntryEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO for the `file_entries` table.
 *
 * Requirements addressed here:
 * - R10.7: all FileEntry fields are stored and retrievable.
 * - R3.3/R3.4: [getAllUris] is used to perform URI reference-count checks before
 *   releasing a Persistable URI Permission.
 * - R7.7: category deletion relocates entries via SET DEFAULT (enforced at the
 *   entity/FK level); [moveAllToCategory] is available for explicit relocation if
 *   needed by the repository.
 */
@Dao
interface FileEntryDao {

    @Query("SELECT * FROM file_entries ORDER BY dateAdded DESC")
    fun getAll(): Flow<List<FileEntryEntity>>

    @Query("SELECT * FROM file_entries WHERE categoryId = :categoryId ORDER BY dateAdded DESC")
    fun getByCategory(categoryId: Long): Flow<List<FileEntryEntity>>

    @Query("SELECT * FROM file_entries WHERE id = :id")
    suspend fun getById(id: Long): FileEntryEntity?

    @Query("SELECT * FROM file_entries WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): FileEntryEntity?

    /** Returns every URI currently held in the catalog (for reference-count checks). */
    @Query("SELECT uri FROM file_entries")
    suspend fun getAllUris(): List<String>

    @Query("SELECT * FROM file_entries WHERE isFavorite = 1 ORDER BY dateAdded DESC")
    fun getFavorites(): Flow<List<FileEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entry: FileEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entries: List<FileEntryEntity>): List<Long>

    @Update
    suspend fun update(entry: FileEntryEntity)

    @Delete
    suspend fun delete(entry: FileEntryEntity)

    /**
     * Bulk-relocates all entries from [oldCategoryId] to [newCategoryId].
     * Used when a category is explicitly deleted by the repository before
     * the row is removed (complementing the SET DEFAULT FK action).
     *
     * Requirements: 7.7
     */
    @Query("UPDATE file_entries SET categoryId = :newCategoryId WHERE categoryId = :oldCategoryId")
    suspend fun moveAllToCategory(oldCategoryId: Long, newCategoryId: Long)

    @Query(
        "SELECT * FROM file_entries WHERE lastOpened IS NOT NULL ORDER BY lastOpened DESC LIMIT :limit"
    )
    fun getRecentlyOpened(limit: Int): Flow<List<FileEntryEntity>>

    @Query("SELECT * FROM file_entries ORDER BY openCount DESC LIMIT :limit")
    fun getMostOpened(limit: Int): Flow<List<FileEntryEntity>>
}
