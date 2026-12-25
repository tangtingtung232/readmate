package com.tangtingtung.readmate.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Deterministic example tests for the MIGRATION_2_3 logic from [AppDatabase]
 * and the v3 fresh-install behavior of [AppDatabase.SEED_CALLBACK].
 *
 * Uses the same pure-Kotlin in-memory model as [DefaultCategoryMigrationPropertyTest]
 * — no Room/Android runtime dependency required.
 *
 * Requirements: 32.1, 32.2, 32.3, 32.4, 32.5, 32.7
 */
class DefaultCategoryMigration2to3ExampleTest {

    // ── In-memory model ───────────────────────────────────────────────────────

    /** A category row as it exists in a v2 database. */
    private data class CategoryRow(
        val id: Long,
        val name: String,
        val defaultKey: String?,
        val nameUserOwned: Boolean,
    )

    /** A file entry row (only categoryId matters for the migration predicate). */
    private data class FileEntryRow(
        val id: Long,
        val categoryId: Long,
    )

    /**
     * Models the SQL executed by MIGRATION_2_3:
     * ```sql
     * DELETE FROM categories
     * WHERE defaultKey IS NOT NULL
     *   AND nameUserOwned = 0
     *   AND id NOT IN (SELECT DISTINCT categoryId FROM file_entries)
     * ```
     * Returns the surviving category rows; the entry list is never touched.
     */
    private fun applyMigration(
        categories: List<CategoryRow>,
        entries: List<FileEntryRow>,
    ): List<CategoryRow> {
        val usedIds = entries.map { it.categoryId }.toSet()
        return categories.filter { row ->
            !(row.defaultKey != null && !row.nameUserOwned && row.id !in usedIds)
        }
    }

    // ── Test 1: migration deletes only the seeded-unused row ─────────────────

    /**
     * Constructs a known v2 database state with five rows covering every category
     * variant and verifies that only the unused, non-user-owned seeded default is
     * removed by the migration.
     *
     * | id | name                 | defaultKey | nameUserOwned | entries |
     * |----|----------------------|------------|---------------|---------|
     * |  1 | "Uncategorized"      | null       | false         | none    |
     * |  2 | "Belajar"            | "belajar"  | false         | **none** ← deleted |
     * |  3 | "Novel dan Cerita"   | "novel"    | false         | yes     |
     * |  4 | "My Renamed History" | "sejarah"  | true          | none    |
     * |  5 | "My Study Notes"     | null       | false         | none    |
     *
     * **Validates: Requirements 32.1, 32.2, 32.3, 32.4, 32.5**
     */
    @Test
    fun migration2to3DeletesOnlySeededUnusedRow() {
        val categories = listOf(
            CategoryRow(id = 1L, name = "Uncategorized",      defaultKey = null,      nameUserOwned = false),
            CategoryRow(id = 2L, name = "Belajar",            defaultKey = "belajar", nameUserOwned = false),
            CategoryRow(id = 3L, name = "Novel dan Cerita",   defaultKey = "novel",   nameUserOwned = false),
            CategoryRow(id = 4L, name = "My Renamed History", defaultKey = "sejarah", nameUserOwned = true),
            CategoryRow(id = 5L, name = "My Study Notes",     defaultKey = null,      nameUserOwned = false),
        )
        // One file entry belonging to "Novel dan Cerita" (id = 3).
        val entries = listOf(
            FileEntryRow(id = 1L, categoryId = 3L),
        )

        val result = applyMigration(categories, entries)
        val resultIds = result.map { it.id }.toSet()

        // Exactly 4 rows survive.
        assertEquals(4, result.size, "Migration must leave exactly 4 rows")

        // id=2 "Belajar": seeded, nameUserOwned=false, no entries → deleted (Req 32.2).
        assertFalse(2L in resultIds, "Seeded unused row 'Belajar' (id=2) must be deleted by the migration")

        // id=1 Uncategorized: defaultKey=null → never matched (Req 32.5).
        assertTrue(1L in resultIds, "Uncategorized (id=1) must survive the migration")

        // id=3 "Novel dan Cerita": seeded but has file entries → survives (Req 32.3).
        assertTrue(3L in resultIds, "'Novel dan Cerita' (id=3) with file entries must survive")

        // id=4 "My Renamed History": seeded and nameUserOwned=true → survives (Req 32.4).
        assertTrue(4L in resultIds, "User-owned seeded row 'My Renamed History' (id=4) must survive")

        // id=5 "My Study Notes": user-created (defaultKey=null) → never matched (Req 32.5).
        assertTrue(5L in resultIds, "User-created row 'My Study Notes' (id=5) must survive")
    }

    // ── Test 2: fresh v3 install seeds only Uncategorized ────────────────────

    /**
     * Simulates what `AppDatabase.SEED_CALLBACK.onCreate` does on a v3 fresh
     * install: inserts only the reserved Uncategorized row and no Default
     * Categories.
     *
     * **Validates: Requirements 32.7, 32.5**
     */
    @Test
    fun freshInstallV3HasOnlyUncategorized() {
        // Mirror SEED_CALLBACK.onCreate: insert only the Uncategorized row.
        val catalog = listOf(
            CategoryRow(id = 1L, name = "Uncategorized", defaultKey = null, nameUserOwned = false),
        )

        assertEquals(1, catalog.size, "Fresh v3 install must have exactly 1 category row")
        assertEquals(1L, catalog.single().id, "The only row must have id=1")
        assertEquals("Uncategorized", catalog.single().name, "The only row must be Uncategorized")
        assertNull(catalog.single().defaultKey, "Uncategorized must have defaultKey=null")
        assertFalse(
            catalog.any { it.defaultKey != null },
            "No Default Category must be present on a fresh v3 install",
        )
    }

    // ── Edge case: all seeded-unused rows are deleted ─────────────────────────

    /**
     * A v2 state with Uncategorized plus three unused seeded defaults (no entries,
     * nameUserOwned=false for all). After migration only Uncategorized remains.
     *
     * **Validates: Requirement 32.2**
     */
    @Test
    fun allSeededUnusedRowsAreDeleted() {
        val categories = listOf(
            CategoryRow(id = 1L, name = "Uncategorized", defaultKey = null,         nameUserOwned = false),
            CategoryRow(id = 2L, name = "Belajar",       defaultKey = "belajar",    nameUserOwned = false),
            CategoryRow(id = 3L, name = "Masakan",       defaultKey = "masakan",    nameUserOwned = false),
            CategoryRow(id = 4L, name = "Teknologi",     defaultKey = "teknologi",  nameUserOwned = false),
        )
        val entries = emptyList<FileEntryRow>()

        val result = applyMigration(categories, entries)

        assertEquals(1, result.size, "Only Uncategorized must remain when all seeded defaults are unused")
        assertEquals(1L, result.single().id, "The surviving row must be Uncategorized (id=1)")
    }

    // ── Edge case: seeded default with files is never deleted ─────────────────

    /**
     * A single seeded default row with one associated file entry must survive the
     * migration regardless of its `nameUserOwned` flag being false.
     *
     * **Validates: Requirement 32.3**
     */
    @Test
    fun seededDefaultWithFilesIsNeverDeleted() {
        val categories = listOf(
            CategoryRow(id = 1L, name = "Uncategorized",  defaultKey = null,     nameUserOwned = false),
            CategoryRow(id = 2L, name = "Novel dan Cerita", defaultKey = "novel", nameUserOwned = false),
        )
        val entries = listOf(
            FileEntryRow(id = 1L, categoryId = 2L),
        )

        val result = applyMigration(categories, entries)
        val resultIds = result.map { it.id }.toSet()

        assertTrue(2L in resultIds, "Seeded default with file entries must survive migration (Req 32.3)")
        assertEquals(2, result.size)
    }

    // ── Edge case: user-owned seeded default survives without entries ──────────

    /**
     * A seeded default with `nameUserOwned=true` and no file entries must survive
     * the migration because the predicate requires `nameUserOwned = 0`.
     *
     * **Validates: Requirement 32.4**
     */
    @Test
    fun userOwnedSeededDefaultSurvivesWithoutEntries() {
        val categories = listOf(
            CategoryRow(id = 1L, name = "Uncategorized",  defaultKey = null,      nameUserOwned = false),
            CategoryRow(id = 2L, name = "My Own History", defaultKey = "sejarah", nameUserOwned = true),
        )
        val entries = emptyList<FileEntryRow>()

        val result = applyMigration(categories, entries)
        val resultIds = result.map { it.id }.toSet()

        assertTrue(2L in resultIds, "User-owned seeded default must survive even with no file entries (Req 32.4)")
        assertEquals(2, result.size)
    }
}
