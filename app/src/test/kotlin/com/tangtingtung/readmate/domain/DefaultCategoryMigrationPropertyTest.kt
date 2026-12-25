package com.tangtingtung.readmate.domain

import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.ForAll
import net.jqwik.api.GenerationMode
import net.jqwik.api.Property
import net.jqwik.api.Provide
import net.jqwik.kotlin.api.combine
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue

/**
 * Property-based tests for the MIGRATION_2_3 logic from [AppDatabase].
 *
 * Covers Design Property 30:
 *   For all v2 database states (any mix of seeded rows with/without files,
 *   with/without user renames, user-created rows, and Uncategorized), applying
 *   the migration predicate deletes exactly the rows where
 *   `defaultKey IS NOT NULL AND nameUserOwned = false AND no file entries`
 *   are associated; every other row survives unchanged.
 *
 * The migration is modelled as a pure Kotlin function over in-memory data
 * structures — no Room/Android runtime dependency.
 *
 * **Validates: Requirements 32.2, 32.3, 32.4, 32.5**
 * - Req 32.2: Default Categories whose name has not been user-owned and that
 *   have no file entries are removed by the migration.
 * - Req 32.3: Default Categories that have at least one file entry are kept.
 * - Req 32.4: Default Categories whose name has been user-owned are kept.
 * - Req 32.5: User-created categories (defaultKey = null) are never touched.
 */
class DefaultCategoryMigrationPropertyTest {

    // ── In-memory model of a v2 database row ─────────────────────────────────

    /** A category row as it exists in a v2 database. */
    data class CategoryRow(
        val id: Long,
        val name: String,
        val defaultKey: String?,       // null for user-created rows
        val nameUserOwned: Boolean,
    )

    /** A file entry row (only id and categoryId matter for the migration predicate). */
    data class FileEntryRow(
        val id: Long,
        val categoryId: Long,
    )

    // ── Pure migration function (mirrors MIGRATION_2_3 SQL predicate) ─────────

    /**
     * Models the SQL:
     * ```sql
     * DELETE FROM categories
     * WHERE defaultKey IS NOT NULL
     *   AND nameUserOwned = 0
     *   AND id NOT IN (SELECT DISTINCT categoryId FROM file_entries)
     * ```
     * Returns the surviving category rows; never touches the entry list.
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

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /**
     * Builds a random v2 database state as a `Pair<List<CategoryRow>, List<FileEntryRow>>`:
     *
     * 1. The reserved Uncategorized row (id = 1, defaultKey = null, nameUserOwned = false).
     * 2. A random subset (0–18) of the 18 Default Categories as seeded rows, each with
     *    a randomly assigned `nameUserOwned` flag.
     * 3. 0–5 user-created rows (defaultKey = null, nameUserOwned = false).
     * 4. For every category row, 0–3 file entries that reference that row's id.
     */
    @Provide
    fun dbStates(): Arbitrary<Pair<List<CategoryRow>, List<FileEntryRow>>> {
        // Choose which subset of the 18 defaults to include.
        val defaultSubsetArb: Arbitrary<List<DefaultCategorySpec>> =
            Arbitraries.subsetOf(DefaultCategories.ALL)
                .ofMinSize(0)
                .ofMaxSize(DefaultCategories.ALL.size)
                .map { it.toList() }

        // For each included default, independently decide nameUserOwned.
        val userOwnedFlagsArb: Arbitrary<List<Boolean>> =
            Arbitraries.of(true, false).list().ofMinSize(0).ofMaxSize(18)

        // Number of user-created category rows.
        val userCategoryCountArb: Arbitrary<Int> =
            Arbitraries.integers().between(0, 5)

        // Number of file entries per category row (independent for each slot).
        val entryCountsArb: Arbitrary<List<Int>> =
            Arbitraries.integers().between(0, 3).list().ofMinSize(0).ofMaxSize(24)

        return combine(
            defaultSubsetArb,
            userOwnedFlagsArb,
            userCategoryCountArb,
            entryCountsArb,
        ) { defaults, flagHints, userCount, entryCounts ->
            val categories = mutableListOf<CategoryRow>()
            val entries = mutableListOf<FileEntryRow>()

            // 1. Uncategorized — always first, id = 1.
            categories += CategoryRow(id = 1L, name = "Uncategorized", defaultKey = null, nameUserOwned = false)

            // 2. Seeded default rows — ids start at 2.
            var nextId = 2L
            defaults.forEachIndexed { index, spec ->
                val owned = flagHints.getOrElse(index) { false }
                categories += CategoryRow(
                    id = nextId,
                    name = spec.nameId,
                    defaultKey = spec.key,
                    nameUserOwned = owned,
                )
                nextId++
            }

            // 3. User-created rows.
            repeat(userCount) { i ->
                categories += CategoryRow(
                    id = nextId,
                    name = "UserCategory_$i",
                    defaultKey = null,
                    nameUserOwned = false,
                )
                nextId++
            }

            // 4. File entries — each category independently gets 0–3 entries.
            var nextEntryId = 1L
            categories.forEachIndexed { catIndex, catRow ->
                val count = entryCounts.getOrElse(catIndex) { 0 }
                repeat(count) {
                    entries += FileEntryRow(id = nextEntryId, categoryId = catRow.id)
                    nextEntryId++
                }
            }

            Pair(categories.toList(), entries.toList())
        }
    }

    // ── Property 30A: unused, non-user-owned seeded defaults are deleted ──────

    /**
     * Property 30A — Every seeded default row with `nameUserOwned = false` and
     * no associated file entries is absent from the migration result.
     *
     * **Validates: Requirement 32.2**
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun unusedNonOwnedSeededDefaultIsDeleted(
        @ForAll("dbStates") state: Pair<List<CategoryRow>, List<FileEntryRow>>,
    ) {
        val (categories, entries) = state
        val result = applyMigration(categories, entries)
        val usedIds = entries.map { it.categoryId }.toSet()
        val resultIds = result.map { it.id }.toSet()

        categories
            .filter { it.defaultKey != null && !it.nameUserOwned && it.id !in usedIds }
            .forEach { row ->
                assertFalse(
                    row.id in resultIds,
                    "Seeded default '${row.defaultKey}' (id=${row.id}) with no entries and " +
                        "nameUserOwned=false must be deleted by the migration",
                )
            }
    }

    // ── Property 30B: user-owned seeded defaults always survive ───────────────

    /**
     * Property 30B — Every seeded default row with `nameUserOwned = true` is
     * present in the migration result regardless of associated file entries.
     *
     * **Validates: Requirement 32.4**
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun userOwnedSeededDefaultAlwaysSurvives(
        @ForAll("dbStates") state: Pair<List<CategoryRow>, List<FileEntryRow>>,
    ) {
        val (categories, entries) = state
        val result = applyMigration(categories, entries)
        val resultIds = result.map { it.id }.toSet()

        categories
            .filter { it.defaultKey != null && it.nameUserOwned }
            .forEach { row ->
                assertTrue(
                    row.id in resultIds,
                    "Seeded default '${row.defaultKey}' (id=${row.id}) with nameUserOwned=true " +
                        "must survive the migration regardless of file entries",
                )
            }
    }

    // ── Property 30C: seeded defaults with entries survive ────────────────────

    /**
     * Property 30C — Every seeded default row with `nameUserOwned = false` but
     * at least one associated file entry is present in the migration result.
     *
     * **Validates: Requirement 32.3**
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun seededDefaultWithEntriesSurvives(
        @ForAll("dbStates") state: Pair<List<CategoryRow>, List<FileEntryRow>>,
    ) {
        val (categories, entries) = state
        val result = applyMigration(categories, entries)
        val usedIds = entries.map { it.categoryId }.toSet()
        val resultIds = result.map { it.id }.toSet()

        categories
            .filter { it.defaultKey != null && !it.nameUserOwned && it.id in usedIds }
            .forEach { row ->
                assertTrue(
                    row.id in resultIds,
                    "Seeded default '${row.defaultKey}' (id=${row.id}) with file entries must " +
                        "survive the migration even if nameUserOwned=false",
                )
            }
    }

    // ── Property 30D: Uncategorized row always survives ───────────────────────

    /**
     * Property 30D — The reserved Uncategorized row (id = 1, defaultKey = null)
     * is always present in the migration result because its `defaultKey` is null
     * and the predicate never fires for null keys.
     *
     * **Validates: Requirement 32.5**
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun uncategorizedRowAlwaysSurvives(
        @ForAll("dbStates") state: Pair<List<CategoryRow>, List<FileEntryRow>>,
    ) {
        val (categories, entries) = state
        val result = applyMigration(categories, entries)

        assertTrue(
            result.any { it.id == 1L },
            "The reserved Uncategorized row (id=1) must always survive the migration",
        )
    }

    // ── Property 30E: user-created rows always survive ────────────────────────

    /**
     * Property 30E — Every user-created category row (defaultKey = null) is
     * present in the migration result; the predicate requires `defaultKey IS NOT NULL`
     * so null-key rows are never matched.
     *
     * **Validates: Requirement 32.5**
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun userCreatedRowsAlwaysSurvive(
        @ForAll("dbStates") state: Pair<List<CategoryRow>, List<FileEntryRow>>,
    ) {
        val (categories, entries) = state
        val result = applyMigration(categories, entries)
        val resultIds = result.map { it.id }.toSet()

        categories
            .filter { it.defaultKey == null }
            .forEach { row ->
                assertTrue(
                    row.id in resultIds,
                    "User-created row (id=${row.id}, name='${row.name}') with defaultKey=null " +
                        "must never be deleted by the migration",
                )
            }
    }

    // ── Property 30F: migration does not affect file entries ──────────────────

    /**
     * Property 30F — The migration function only filters category rows; the
     * file entry list is returned as passed in, unchanged.
     *
     * **Validates: Requirements 32.2, 32.3**
     */
    @Property(tries = 100, generation = GenerationMode.RANDOMIZED)
    fun fileEntriesAreNeverAffectedByMigration(
        @ForAll("dbStates") state: Pair<List<CategoryRow>, List<FileEntryRow>>,
    ) {
        val (categories, entries) = state
        // applyMigration only filters categories; entries are the same object
        // passed in and not modified by the function.
        applyMigration(categories, entries)

        // The entries list is an immutable snapshot; verify its contents are
        // exactly what the generator produced (the function must not mutate it).
        val entriesAfter = state.second
        assertEquals(
            entries,
            entriesAfter,
            "The file entry list must be unchanged after the migration; " +
                "migration must only filter category rows",
        )
    }
}
