package com.tangtingtung.readmate.data

import android.content.Context
import android.net.Uri
import com.tangtingtung.readmate.data.framework.AndroidFacade
import com.tangtingtung.readmate.data.local.AppDatabase
import com.tangtingtung.readmate.data.local.dao.CategoryDao
import com.tangtingtung.readmate.data.local.dao.FileEntryDao
import com.tangtingtung.readmate.data.local.entity.CategoryEntity
import com.tangtingtung.readmate.data.local.entity.FileEntryEntity
import com.tangtingtung.readmate.data.preferences.PreferencesStore
import com.tangtingtung.readmate.domain.EntryRelink
import com.tangtingtung.readmate.domain.EntryToggles
import com.tangtingtung.readmate.domain.OpenCount
import com.tangtingtung.readmate.domain.model.AddFiles
import com.tangtingtung.readmate.domain.model.AppLanguage
import com.tangtingtung.readmate.domain.model.AppTheme
import com.tangtingtung.readmate.domain.model.Category
import com.tangtingtung.readmate.domain.model.FileEntry
import com.tangtingtung.readmate.domain.model.FileType
import com.tangtingtung.readmate.domain.model.ReadStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Single source of truth that wires together the Room DAOs, [PreferencesStore],
 * and [AndroidFacade].
 *
 * All database and file-system operations run on [Dispatchers.IO]. The [appContext]
 * is the application context held only for facade calls that need it.
 *
 * Requirements: 2.3, 3.1, 3.2, 3.3, 4.2, 7.1, 9.3, 9.4, 10.3, 14.1, 15.2, 15.4, 15.5
 */
class Repository(
    private val appContext: Context,
    private val categoryDao: CategoryDao,
    private val fileEntryDao: FileEntryDao,
    private val preferencesStore: PreferencesStore,
    private val facade: AndroidFacade,
    /** External scope for fire-and-forget background work (e.g. thumbnail generation). */
    private val backgroundScope: CoroutineScope = CoroutineScope(Dispatchers.IO),
) {

    // -------------------------------------------------------------------------
    // FileEntry queries
    // -------------------------------------------------------------------------

    /**
     * Returns all file entries ordered by date added descending, mapped to domain
     * [FileEntry] objects.
     */
    fun getAllEntries(): Flow<List<FileEntry>> =
        fileEntryDao.getAll().map { list -> list.map { it.toDomain() } }

    /**
     * Returns entries belonging to [categoryId], mapped to domain [FileEntry] objects.
     */
    fun getEntriesForCategory(categoryId: Long): Flow<List<FileEntry>> =
        fileEntryDao.getByCategory(categoryId).map { list -> list.map { it.toDomain() } }

    /**
     * Returns entries marked as favorites, mapped to domain [FileEntry] objects.
     */
    fun getFavoriteEntries(): Flow<List<FileEntry>> =
        fileEntryDao.getFavorites().map { list -> list.map { it.toDomain() } }

    // -------------------------------------------------------------------------
    // Category queries
    // -------------------------------------------------------------------------

    /**
     * Returns all categories ordered by name, mapped to domain [Category] objects.
     */
    fun getAllCategories(): Flow<List<Category>> =
        categoryDao.getAll().map { list -> list.map { it.toDomain() } }

    /**
     * Returns the category with [id], or null when it does not exist.
     */
    suspend fun getCategoryById(id: Long): Category? = withContext(Dispatchers.IO) {
        categoryDao.getById(id)?.toDomain()
    }

    // -------------------------------------------------------------------------
    // Add files (Requirements: 10.1, 10.3, 10.5, 10.6)
    // -------------------------------------------------------------------------

    /**
     * Plans and inserts new file entries from [candidates] into [categoryId].
     *
     * - Deduplicates against existing URIs via [AddFiles.plan].
     * - Inserts the new entries into Room (without thumbnail paths yet).
     * - Takes a persistable URI permission for each new URI via the facade.
     * - Fires background thumbnail generation for each inserted entry.
     * - Returns the [AddFiles.AddResult] with counts for the UI summary.
     *
     * Requirements: 10.3, 10.5, 10.6
     */
    suspend fun addEntries(
        candidates: List<AddFiles.Candidate>,
        categoryId: Long,
    ): AddFiles.AddResult = withContext(Dispatchers.IO) {
        val existingUris = fileEntryDao.getAllUris().toSet()
        val result = AddFiles.plan(candidates, existingUris, categoryId)

        for (newEntry in result.toInsert) {
            // Take persistable permission before inserting (R1.3).
            facade.takePersistablePermission(newEntry.uri)

            val entity = FileEntryEntity(
                title = newEntry.title,
                originalFileName = newEntry.originalFileName,
                uri = newEntry.uri,
                mimeType = newEntry.mimeType,
                fileType = newEntry.fileType.name,
                sizeBytes = newEntry.sizeBytes,
                categoryId = newEntry.categoryId,
                isFavorite = newEntry.isFavorite,
                isPinned = newEntry.isPinned,
                readStatus = newEntry.readStatus.name,
                note = newEntry.note,
                dateAdded = newEntry.dateAdded,
                lastOpened = newEntry.lastOpened,
                openCount = newEntry.openCount,
                thumbnailPath = null,
                broken = false,
            )
            val insertedId = fileEntryDao.insert(entity)

            // Trigger background thumbnail generation; failures must not block entry creation (R11.3).
            if (insertedId > 0 && (newEntry.fileType == FileType.PDF || newEntry.fileType == FileType.VIDEO)) {
                val entryId = insertedId
                val uri = newEntry.uri
                val fileType = newEntry.fileType
                backgroundScope.launch {
                    val path = facade.generateThumbnail(
                        appContext,
                        entryId,
                        Uri.parse(uri),
                        fileType,
                    )
                    if (path != null) {
                        val current = fileEntryDao.getById(entryId) ?: return@launch
                        fileEntryDao.update(current.copy(thumbnailPath = path))
                    }
                }
            }
        }
        result
    }

    // -------------------------------------------------------------------------
    // Remove entry (Requirements: 3.1, 3.2, 3.3)
    // -------------------------------------------------------------------------

    /**
     * Removes the file entry identified by [entryId] from the catalog:
     * 1. Deletes the cached thumbnail from internal storage.
     * 2. Loads the remaining entries to perform a URI reference count check.
     * 3. Releases the persistable URI permission when no other entry uses the URI.
     * 4. Deletes the Room record.
     *
     * Requirements: 3.2, 3.3
     */
    suspend fun removeEntry(entryId: Long) = withContext(Dispatchers.IO) {
        val entity = fileEntryDao.getById(entryId) ?: return@withContext

        // Delete cached thumbnail (R3.2).
        facade.deleteThumbnail(appContext, entryId)

        // Check URI reference count before deleting the record (R3.3, R3.4).
        // Drop exactly one occurrence (the removed entry) so other entries that share
        // the same URI still count as references (R3.4).
        val remainingUris = fileEntryDao.getAllUris().toMutableList().apply { remove(entity.uri) }
        // Minimal FileEntry stubs: UriRefCount only compares URIs.
        val remainingEntries = remainingUris.map { uri ->
            FileEntry(
                id = 0L,
                title = "",
                originalFileName = "",
                uri = uri,
                mimeType = "",
                fileType = FileType.PDF,
                categoryId = 0L,
                dateAdded = 0L,
            )
        }

        // Delete the catalog record; the original file is never touched (R3.2).
        fileEntryDao.delete(entity)
        facade.releasePersistablePermission(entity.uri, remainingEntries)
    }

    // -------------------------------------------------------------------------
    // Relink entry (Requirements: 4.2, 4.3, 4.4)
    // -------------------------------------------------------------------------

    /**
     * Relinks a broken entry identified by [entryId] to a [newUri].
     *
     * - Preserves title, categoryId, isFavorite, readStatus, and note.
     * - Updates the URI and clears the broken flag.
     * - Takes a persistable permission on the new URI.
     * - Triggers background thumbnail regeneration for supported file types.
     *
     * Requirements: 4.3, 4.4
     */
    suspend fun relinkEntry(
        entryId: Long,
        newUri: String,
        displayName: String,
    ) = withContext(Dispatchers.IO) {
        val entity = fileEntryDao.getById(entryId) ?: return@withContext
        val entry = entity.toDomain()

        val relinked = EntryRelink.relink(entry, newUri)
        facade.takePersistablePermission(newUri)

        // Delete old thumbnail so it is regenerated from the replacement file (R4.5).
        facade.deleteThumbnail(appContext, entryId)

        fileEntryDao.update(relinked.toEntity())

        // Re-generate thumbnail for the replacement file where supported (R4.5).
        if (relinked.fileType == FileType.PDF || relinked.fileType == FileType.VIDEO) {
            backgroundScope.launch {
                val path = facade.generateThumbnail(
                    appContext,
                    entryId,
                    Uri.parse(newUri),
                    relinked.fileType,
                )
                if (path != null) {
                    val current = fileEntryDao.getById(entryId) ?: return@launch
                    fileEntryDao.update(current.copy(thumbnailPath = path))
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Per-entry field updates
    // -------------------------------------------------------------------------

    /** Updates the title of the entry identified by [entryId]. */
    suspend fun updateEntryTitle(entryId: Long, title: String) = withContext(Dispatchers.IO) {
        val entity = fileEntryDao.getById(entryId) ?: return@withContext
        fileEntryDao.update(entity.copy(title = title))
    }

    /** Updates the note of the entry identified by [entryId]. */
    suspend fun updateEntryNote(entryId: Long, note: String) = withContext(Dispatchers.IO) {
        val entity = fileEntryDao.getById(entryId) ?: return@withContext
        fileEntryDao.update(entity.copy(note = note))
    }

    /**
     * Updates the read status of the entry identified by [entryId].
     *
     * Requirements: 15.2
     */
    suspend fun updateReadStatus(entryId: Long, status: ReadStatus) = withContext(Dispatchers.IO) {
        val entity = fileEntryDao.getById(entryId) ?: return@withContext
        fileEntryDao.update(entity.copy(readStatus = status.name))
    }

    /**
     * Toggles the favorite flag of the entry, leaving pin flag unchanged.
     *
     * Requirements: 15.5
     */
    suspend fun toggleFavorite(entryId: Long) = withContext(Dispatchers.IO) {
        val entity = fileEntryDao.getById(entryId) ?: return@withContext
        val updated = EntryToggles.toggleFavorite(entity.toDomain())
        fileEntryDao.update(updated.toEntity())
    }

    /**
     * Toggles the pin flag of the entry, leaving favorite flag unchanged.
     *
     * Requirements: 15.5
     */
    suspend fun togglePin(entryId: Long) = withContext(Dispatchers.IO) {
        val entity = fileEntryDao.getById(entryId) ?: return@withContext
        val updated = EntryToggles.togglePin(entity.toDomain())
        fileEntryDao.update(updated.toEntity())
    }

    /**
     * Moves the entry to a different category.
     *
     * Requirements: 15.4
     */
    suspend fun moveCategory(entryId: Long, categoryId: Long) = withContext(Dispatchers.IO) {
        val entity = fileEntryDao.getById(entryId) ?: return@withContext
        fileEntryDao.update(entity.copy(categoryId = categoryId))
    }

    /**
     * Records the result of opening a file:
     * - On success: increments open count and sets last-opened timestamp via [OpenCount].
     * - On failure: leaves the entry unchanged.
     *
     * Requirements: 2.3, 2.4
     */
    suspend fun recordOpen(entryId: Long, success: Boolean) = withContext(Dispatchers.IO) {
        val entity = fileEntryDao.getById(entryId) ?: return@withContext
        val updated = OpenCount.onDispatch(entity.toDomain(), success, System.currentTimeMillis())
        if (success) {
            fileEntryDao.update(updated.toEntity())
        }
    }

    /**
     * Dispatches an `ACTION_VIEW` Intent for [entry] via the facade and records the
     * open (last opened + open count) only when the dispatch succeeded.
     *
     * [activityContext] must be able to start activities (an Activity context).
     *
     * Requirements: 2.1, 2.2, 2.3, 2.4
     */
    suspend fun openEntry(activityContext: Context, entry: FileEntry): Boolean {
        val success = facade.openFile(activityContext, entry)
        recordOpen(entry.id, success)
        return success
    }

    /**
     * Shares [entry] via an `ACTION_SEND` Intent with a read URI grant.
     *
     * Requirements: 16.3
     */
    fun shareEntry(activityContext: Context, entry: FileEntry) {
        facade.shareFile(activityContext, entry)
    }

    // -------------------------------------------------------------------------
    // Category CRUD (Requirements: 7.1)
    // -------------------------------------------------------------------------

    /**
     * Creates a new category with the given attributes.
     *
     * Validation (empty name, duplicate name) must be performed by the caller
     * via [com.tangtingtung.readmate.domain.CategoryRules.isAcceptable] before
     * invoking this method.
     *
     * @return The auto-generated id of the new category row.
     */
    suspend fun createCategory(name: String, colorSwatch: Int, iconKey: String): Long =
        withContext(Dispatchers.IO) {
            categoryDao.insert(
                CategoryEntity(
                    name = name,
                    colorSwatch = colorSwatch,
                    iconKey = iconKey,
                )
            )
        }

    /**
     * Inserts a category described by a domain [Category], carrying the v1.1
     * ownership fields ([Category.defaultKey], [Category.nameUserOwned]) into the
     * new row. User-created categories pass null/false.
     *
     * Requirements: 21.9, 21.10
     */
    suspend fun createCategory(category: Category): Long = withContext(Dispatchers.IO) {
        categoryDao.insert(category.toEntity())
    }

    /**
     * Persists an edited category row, including the v1.1 ownership fields
     * ([Category.defaultKey] and [Category.nameUserOwned]), so a rename produced
     * by `CategoryNaming.applyEdit` keeps its User-owned Name state.
     *
     * Requirements: 21.10, 21.12
     */
    suspend fun updateCategory(category: Category) = withContext(Dispatchers.IO) {
        categoryDao.update(category.toEntity())
    }

    /**
     * Updates the name, color swatch, and icon key of an existing category while
     * keeping the row's Default Category key and User-owned Name state unchanged.
     *
     * Callers that must persist a rename's ownership transition (v1.1 rename of a
     * Default Category) use [updateCategory] with the result of
     * `CategoryNaming.applyEdit` instead.
     *
     * Requirements: 7.1, 21.10, 21.12
     */
    suspend fun renameCategory(
        id: Long,
        name: String,
        colorSwatch: Int,
        iconKey: String,
    ) = withContext(Dispatchers.IO) {
        val entity = categoryDao.getById(id) ?: return@withContext
        categoryDao.update(entity.copy(name = name, colorSwatch = colorSwatch, iconKey = iconKey))
    }

    /**
     * Deletes a category:
     * 1. Explicitly moves all entries in this category to Uncategorized.
     * 2. Deletes the category's custom cover file from internal storage.
     * 3. Deletes the category row.
     *
     * The SET DEFAULT foreign key would handle step 1 automatically, but the
     * explicit bulk update ensures the relocation happens transactionally from
     * the app's perspective before the row is gone.
     *
     * Requirements: 7.7
     */
    suspend fun deleteCategory(id: Long) = withContext(Dispatchers.IO) {
        fileEntryDao.moveAllToCategory(id, AppDatabase.UNCATEGORIZED_ID)
        facade.deleteCoverImage(appContext, id)
        categoryDao.getById(id)?.let { categoryDao.delete(it) }
    }

    /**
     * Sets a custom cover image for [categoryId] by copying [imageUri] to internal
     * storage via the facade.
     *
     * Requirements: 9.3
     */
    suspend fun setCategoryCustomCover(categoryId: Long, imageUri: String) =
        withContext(Dispatchers.IO) {
            val path = facade.saveCoverImage(appContext, categoryId, Uri.parse(imageUri))
            if (path != null) {
                val entity = categoryDao.getById(categoryId) ?: return@withContext
                categoryDao.update(entity.copy(customCoverPath = path))
            }
        }

    /**
     * Reverts a category to its automatic cover by clearing the custom cover path.
     *
     * Requirements: 9.4
     */
    suspend fun resetCategoryToAutoCover(categoryId: Long) = withContext(Dispatchers.IO) {
        val entity = categoryDao.getById(categoryId) ?: return@withContext
        facade.deleteCoverImage(appContext, categoryId)
        categoryDao.update(entity.copy(customCoverPath = null))
    }

    // -------------------------------------------------------------------------
    // Preferences (Requirements: 5.2, 6.2, 14.1, 35.2, 35.3)
    // -------------------------------------------------------------------------

    /** Emits the current language preference. */
    val language: Flow<AppLanguage> = preferencesStore.language

    /** Emits the current theme preference. */
    val theme: Flow<AppTheme> = preferencesStore.theme

    /** Emits the current Collection grid/list toggle value. */
    val isGridView: Flow<Boolean> = preferencesStore.isGridView

    /**
     * Emits the current Home grid/list toggle value (separate from Collection).
     *
     * Requirements: 35.2, 35.3
     */
    val homeViewIsGrid: Flow<Boolean> = preferencesStore.homeViewIsGrid

    /** Persists the confirmed language preference. */
    suspend fun setLanguage(lang: AppLanguage) {
        preferencesStore.setLanguage(lang)
    }

    /** Persists the confirmed theme preference. */
    suspend fun setTheme(theme: AppTheme) {
        preferencesStore.setTheme(theme)
    }

    /** Persists the Collection grid/list toggle. */
    suspend fun setGridListToggle(isGrid: Boolean) {
        preferencesStore.setGridView(isGrid)
    }

    /**
     * Persists the Home grid/list toggle.
     *
     * Requirements: 35.2
     */
    suspend fun setHomeGridView(isGrid: Boolean) {
        preferencesStore.setHomeGridView(isGrid)
    }

    // -------------------------------------------------------------------------
    // Broken link probing (Requirement: 4.1)
    // -------------------------------------------------------------------------

    /**
     * Probes every entry in the catalog for readability and updates the [FileEntry.broken]
     * flag accordingly.
     *
     * This is an expensive operation (one ContentResolver call per entry) and should only
     * be called when the app resumes or the user explicitly triggers a refresh.
     *
     * Requirements: 4.1
     */
    suspend fun checkBrokenLinks() = withContext(Dispatchers.IO) {
        val allEntities = fileEntryDao.getAll().let {
            // One-shot snapshot via a manual query approach: iterate the table once.
            buildList {
                // We use getAllUris to get URIs, then getById for each — this is intentional
                // to avoid exposing a List<> query on the DAO that returns a snapshot Flow.
                // A better approach is to add a suspend getAllAsList() DAO method.
                // For now we query each URI:
                fileEntryDao.getAllUris().forEach { uri ->
                    val entity = fileEntryDao.getByUri(uri)
                    if (entity != null) add(entity)
                }
            }
        }
        for (entity in allEntities) {
            val readable = facade.isUriReadable(appContext, Uri.parse(entity.uri))
            val shouldBeBroken = !readable
            if (entity.broken != shouldBeBroken) {
                fileEntryDao.update(entity.copy(broken = shouldBeBroken))
            }
        }
    }

    // -------------------------------------------------------------------------
    // Mapping helpers
    // -------------------------------------------------------------------------

    private fun FileEntryEntity.toDomain(): FileEntry = FileEntry(
        id = id,
        title = title,
        originalFileName = originalFileName,
        uri = uri,
        mimeType = mimeType,
        fileType = FileType.entries.firstOrNull { it.name == fileType } ?: FileType.PDF,
        sizeBytes = sizeBytes,
        categoryId = categoryId,
        isFavorite = isFavorite,
        isPinned = isPinned,
        readStatus = ReadStatus.entries.firstOrNull { it.name == readStatus } ?: ReadStatus.UNREAD,
        note = note,
        dateAdded = dateAdded,
        lastOpened = lastOpened,
        openCount = openCount,
        thumbnailPath = thumbnailPath,
        broken = broken,
    )

    private fun FileEntry.toEntity(): FileEntryEntity = FileEntryEntity(
        id = id,
        title = title,
        originalFileName = originalFileName,
        uri = uri,
        mimeType = mimeType,
        fileType = fileType.name,
        sizeBytes = sizeBytes,
        categoryId = categoryId,
        isFavorite = isFavorite,
        isPinned = isPinned,
        readStatus = readStatus.name,
        note = note,
        dateAdded = dateAdded,
        lastOpened = lastOpened,
        openCount = openCount,
        thumbnailPath = thumbnailPath,
        broken = broken,
    )

    /** Entity-to-domain mapping carrying the v1.1 ownership fields through (R21.9, R21.10). */
    private fun CategoryEntity.toDomain(): Category = Category(
        id = id,
        name = name,
        colorSwatch = colorSwatch,
        iconKey = iconKey,
        customCoverPath = customCoverPath,
        defaultKey = defaultKey,
        nameUserOwned = nameUserOwned,
    )

    /** Domain-to-entity mapping carrying the v1.1 ownership fields through (R21.10, R21.12). */
    private fun Category.toEntity(): CategoryEntity = CategoryEntity(
        id = id,
        name = name,
        colorSwatch = colorSwatch,
        iconKey = iconKey,
        customCoverPath = customCoverPath,
        defaultKey = defaultKey,
        nameUserOwned = nameUserOwned,
    )

    // -------------------------------------------------------------------------
    // Factory
    // -------------------------------------------------------------------------

    companion object {
        /**
         * Creates a [Repository] instance from an [AppDatabase] and a
         * [PreferencesStore]. Pass an application context.
         */
        fun create(context: Context): Repository {
            val db = AppDatabase.getInstance(context)
            return Repository(
                appContext = context.applicationContext,
                categoryDao = db.categoryDao(),
                fileEntryDao = db.fileEntryDao(),
                preferencesStore = PreferencesStore(context.applicationContext),
                facade = AndroidFacade(context.applicationContext.contentResolver),
            )
        }
    }
}
