package com.tangtingtung.readmate.domain

import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.Example
import net.jqwik.api.ForAll
import net.jqwik.api.GenerationMode
import net.jqwik.api.Property
import net.jqwik.api.Provide
import net.jqwik.kotlin.api.combine
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue

/**
 * Property-based tests for the Default Seed's database-lifetime behaviour,
 * modelled with [SeedPolicy.seedsOn] and [DefaultCategorySeed.plan].
 *
 * Covers Design Property 23:
 *   For all event sequences that start with CREATE or UPGRADE_FROM_V1 (with
 *   arbitrary existing user names) and continue with arbitrary OPEN events,
 *   Default Category deletions, and renames, modelled with
 *   `SeedPolicy.seedsOn` and `DefaultCategorySeed.plan`: seeding happens only
 *   on the first event, each default key appears in at most one row at every
 *   step, and a deleted default key never appears again.
 *
 * **Validates: Requirements 21.4, 21.7, 21.8**
 * - Req 21.4: WHEN the Catalog database is created on a new installation, THE
 *   app SHALL run the Default Seed, inserting the Uncategorized category and
 *   all 18 Default Categories (and, on a version 1.0 upgrade, run the seed
 *   once while keeping every existing Category unchanged).
 * - Req 21.7: WHEN THE app opens a Catalog database on which the Default Seed
 *   has already run, THE app SHALL NOT insert any Default Category.
 * - Req 21.8: WHEN the user deletes a Default Category, THE app SHALL never
 *   recreate that Default Category.
 */
class DefaultSeedLifetimePropertyTest {

    // ── Model of one database lifetime ────────────────────────────────────────

    /** The reserved names always present before the Default Seed runs. */
    private val reservedNames = listOf("Uncategorized", "Tanpa Kategori")

    /** One category row in the simulated catalog. */
    private data class Row(
        var name: String,
        val defaultKey: String?,
        var nameUserOwned: Boolean,
    )

    /** One operation applied after the seeding event of a database lifetime. */
    sealed interface Op {
        data object Reopen : Op
        data class DeleteDefault(val position: Int) : Op
        data class RenameDefault(val position: Int, val newName: String) : Op
    }

    /** A full database lifetime: the seeding event plus later operations. */
    data class Script(
        val first: DbLifecycleEvent,
        val existingUserNames: List<String>,
        val ops: List<Op>,
    )

    /** Case-insensitive comparison key used by the seed collision rule. */
    private fun canon(name: String): String = name.trim().lowercase()

    /**
     * Simulates one database lifetime and returns the final catalog rows,
     * the rows the seed ever inserted, and the deleted default keys.
     */
    private class LifetimeResult(
        val rows: List<Row>,
        val insertedBySeed: List<DefaultCategorySeed.SeedRow>,
        val deletedKeys: Set<String>,
        val seedExecutions: Int,
        val createUserNames: List<String>,
    )

    private fun simulate(script: Script): LifetimeResult {
        // The pre-seed catalog: the reserved Uncategorized row plus the
        // arbitrary user categories of a version 1.0 install. A fresh CREATE
        // install has no user rows; its only pre-existing name is reserved.
        val rows = mutableListOf(Row("Uncategorized", null, nameUserOwned = false))
        val userRows = script.existingUserNames.map { Row(it, null, true) }
        rows += userRows

        // The seeding event itself. By construction it is the only event whose
        // SeedPolicy answer is true, so the seed runs exactly once here.
        var seedExecutions = 0
        val insertedBySeed = mutableListOf<DefaultCategorySeed.SeedRow>()
        if (SeedPolicy.seedsOn(script.first)) {
            seedExecutions++
            val existing = if (script.first == DbLifecycleEvent.CREATE) {
                reservedNames
            } else {
                reservedNames + script.existingUserNames
            }
            DefaultCategorySeed.plan(existing).forEach { seedRow ->
                insertedBySeed += seedRow
                rows += Row(seedRow.name, seedRow.defaultKey, nameUserOwned = false)
            }
        }

        // The rest of the lifetime: reopens, deletions, and renames. None of
        // these may run the seed or insert any Default Category row.
        val deletedKeys = mutableSetOf<String>()
        for (op in script.ops) {
            when (op) {
                is Op.Reopen -> {
                    // An OPEN event never seeds (Requirement 21.7).
                    assertFalse(
                        SeedPolicy.seedsOn(DbLifecycleEvent.OPEN),
                        "OPEN must never trigger the Default Seed",
                    )
                }

                is Op.DeleteDefault -> {
                    val key = DefaultCategories.ALL[op.position].key
                    deletedKeys += key
                    rows.removeAll { it.defaultKey == key }
                }

                is Op.RenameDefault -> {
                    val key = DefaultCategories.ALL[op.position].key
                    val target = rows.firstOrNull { it.defaultKey == key }
                    if (target != null) {
                        val others = rows.filter { it !== target }.map { it.name }
                        if (CategoryRules.isAcceptable(op.newName, others)) {
                            target.name = op.newName
                            target.nameUserOwned = true
                        }
                    }
                }
            }

            // Per-step invariants: no default key occupies more than one row,
            // and a deleted default key never reappears.
            checkStepInvariants(rows, deletedKeys)
        }

        return LifetimeResult(
            rows = rows,
            insertedBySeed = insertedBySeed,
            deletedKeys = deletedKeys,
            seedExecutions = seedExecutions,
            createUserNames = script.existingUserNames,
        )
    }

    /** Asserts the invariants that must hold after every lifetime step. */
    private fun checkStepInvariants(rows: List<Row>, deletedKeys: Set<String>) {
        DefaultCategories.ALL.forEach { spec ->
            val rowCount = rows.count { it.defaultKey == spec.key }
            assertTrue(
                rowCount <= 1,
                "Default key '${spec.key}' must appear in at most one row, found $rowCount",
            )
            assertFalse(
                spec.key in deletedKeys && rowCount > 0,
                "Deleted default key '${spec.key}' must never appear again",
            )
        }
    }

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /** All database lifecycle events, for the totality of SeedPolicy. */
    @Provide
    fun lifecycleEvents(): Arbitrary<DbLifecycleEvent> =
        Arbitraries.of(*DbLifecycleEvent.values())

    /** Only the two events a database lifetime can start with. */
    @Provide
    fun firstEvents(): Arbitrary<DbLifecycleEvent> =
        Arbitraries.of(DbLifecycleEvent.CREATE, DbLifecycleEvent.UPGRADE_FROM_V1)

    /**
     * Case and padding variants of the defaults' EN and ID names (plus the
     * reserved Uncategorized names), so generated upgrade catalogs exercise the
     * ignore-case collision skipping of the seed plan.
     */
    @Provide
    fun collidingNameVariants(): Arbitrary<String> =
        Arbitraries.of(
            buildList {
                DefaultCategories.ALL.forEach { spec ->
                    add(spec.nameEn)
                    add(spec.nameEn.uppercase())
                    add(spec.nameId)
                    add("  ${spec.nameId}  ")
                }
                add("Uncategorized")
                add("Tanpa Kategori")
            }
        )

    /**
     * Arbitrary non-blank names guaranteed never to collide (ignoring case)
     * with any default EN/ID name, representing version 1.0 user categories.
     */
    @Provide
    fun userCategoryNames(): Arbitrary<String> =
        Arbitraries.strings()
            .withCharRange(' ', '~')
            .ofMinLength(1).ofMaxLength(24)
            .filter { name ->
                name.trim().isNotBlank() &&
                    DefaultCategories.ALL.none { spec ->
                        canon(spec.nameEn) == canon(name) || canon(spec.nameId) == canon(name)
                    }
            }

    /** Mixed sets of existing category names for the upgrade path. */
    @Provide
    fun existingNameSets(): Arbitrary<Set<String>> =
        Arbitraries.oneOf(collidingNameVariants(), userCategoryNames())
            .set()
            .ofMinSize(0)
            .ofMaxSize(15)

    /** Arbitrary non-blank submitted names for default renames. */
    @Provide
    fun renameNames(): Arbitrary<String> =
        Arbitraries.strings()
            .withCharRange(' ', '~')
            .ofMinLength(1).ofMaxLength(24)
            .filter { it.trim().isNotBlank() }

    /** One post-seed operation: a reopen, a default deletion, or a default rename. */
    @Provide
    fun ops(): Arbitrary<Op> {
        val reopen: Arbitrary<Op> = Arbitraries.just(Op.Reopen)
        val delete: Arbitrary<Op> = Arbitraries.integers().between(0, 17)
            .map { position -> Op.DeleteDefault(position) as Op }
        val rename: Arbitrary<Op> = combine(
            Arbitraries.integers().between(0, 17),
            renameNames(),
        ) { position, newName -> Op.RenameDefault(position, newName) as Op }
        return Arbitraries.oneOf(reopen, delete, rename)
    }

    /** Sequences of 0–12 post-seed operations. */
    @Provide
    fun opLists(): Arbitrary<List<Op>> =
        ops().list().ofMinSize(0).ofMaxSize(12)

    /** A full database lifetime: seeding event, existing names, later operations. */
    @Provide
    fun scripts(): Arbitrary<Script> =
        combine(
            firstEvents(),
            existingNameSets(),
            opLists(),
        ) { first, existing, ops ->
            Script(first, existing.toList(), ops)
        }

    // ── Property 23A: seeding happens only on the first event ────────────────

    /**
     * Property 23A — For every database lifetime, the seed executes exactly
     * once, on the first event (CREATE or UPGRADE_FROM_V1); every later OPEN,
     * deletion, and rename leaves the number of seed executions and of
     * seed-inserted rows unchanged, so reopening a seeded database inserts no
     * Default Category.
     *
     * **Validates: Requirements 21.4, 21.7**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun seedingHappensOnlyOnTheFirstEvent(
        @ForAll("scripts") script: Script,
    ) {
        val result = simulate(script)

        assertEquals(
            1,
            result.seedExecutions,
            "The Default Seed must run exactly once per database lifetime",
        )
        // The rows inserted by that single run are never added to again.
        val seedKeys = result.insertedBySeed.map { it.defaultKey }
        assertEquals(
            seedKeys.size,
            seedKeys.distinct().size,
            "The single seed run must insert each default key at most once",
        )
    }

    // ── Property 23B: each default key appears in at most one row at every step

    /**
     * Property 23B — For every database lifetime, at the end of every step the
     * catalog holds at most one row per default key, so deletions and renames
     * never create duplicates even after the Displayed Names change.
     *
     * **Validates: Requirements 21.4, 21.8**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun eachDefaultKeyAppearsInAtMostOneRow(
        @ForAll("scripts") script: Script,
    ) {
        val result = simulate(script)

        checkStepInvariants(result.rows, result.deletedKeys)
        DefaultCategories.ALL.forEach { spec ->
            assertTrue(
                result.rows.count { it.defaultKey == spec.key } <= 1,
                "Default key '${spec.key}' must appear in at most one final row",
            )
        }
    }

    // ── Property 23C: a deleted default key never appears again ───────────────

    /**
     * Property 23C — For every database lifetime and every default position n,
     * if the default at position n was deleted at any step, it holds no row at
     * the end of the lifetime even after arbitrary reopens and renames.
     *
     * **Validates: Requirement 21.8**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun deletedDefaultKeyNeverReappears(
        @ForAll("scripts") script: Script,
        @ForAll("positions") n: Int,
    ) {
        val result = simulate(script)
        val spec = DefaultCategories.ALL[n]

        if (spec.key in result.deletedKeys) {
            assertEquals(
                0,
                result.rows.count { it.defaultKey == spec.key },
                "Deleted default '${spec.key}' must never be recreated by a later open, " +
                    "deletion, or rename",
            )
        }
    }

    /** All 18 canonical positions. */
    @Provide
    fun positions(): Arbitrary<Int> = Arbitraries.integers().between(0, 17)

    // ── Property 23D: the seed never touches existing user rows ───────────────

    /**
     * Property 23D — For every upgraded database lifetime with arbitrary
     * existing user names, the user rows keep their stored names through the
     * seed and every later operation, and the reserved Uncategorized row
     * survives the whole lifetime.
     *
     * **Validates: Requirements 21.4, 21.7**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun existingUserRowsSurviveTheWholeLifetime(
        @ForAll("scripts") script: Script,
    ) {
        val result = simulate(script)

        assertEquals(
            script.existingUserNames.map(::canon).toSet(),
            result.rows.filter { it.defaultKey == null && !isReserved(it) }
                .map { canon(it.name) }.toSet(),
            "User-created category rows must keep their stored names through the " +
                "seed, reopens, deletions, and renames",
        )
        assertTrue(
            result.rows.any { isReserved(it) },
            "The reserved Uncategorized row must survive the whole lifetime",
        )
    }

    private fun isReserved(row: Row): Boolean =
        row.defaultKey == null && !row.nameUserOwned && row.name == "Uncategorized"

    // ── Property 23E: SeedPolicy is total and exact over the lifecycle events ─

    /**
     * Property 23E — For every database lifecycle event, `SeedPolicy.seedsOn`
     * is true exactly for CREATE and UPGRADE_FROM_V1, so the only repeatable
     * event (OPEN) never seeds.
     *
     * **Validates: Requirements 21.4, 21.7**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun seedPolicySeedsExactlyOnCreateAndUpgrade(
        @ForAll("lifecycleEvents") event: DbLifecycleEvent,
    ) {
        assertEquals(
            event != DbLifecycleEvent.OPEN,
            SeedPolicy.seedsOn(event),
            "seedsOn must be true only for CREATE and UPGRADE_FROM_V1, " +
                "false for every other lifecycle event (got $event)",
        )
    }

    // ── Edge-case @Example tests ──────────────────────────────────────────────

    @Example
    fun freshCreateSeedsUncategorizedAndAllEighteenDefaults() {
        val result = simulate(
            Script(DbLifecycleEvent.CREATE, existingUserNames = emptyList(), ops = emptyList()),
        )

        assertEquals(1, result.seedExecutions, "A fresh install seeds exactly once")
        assertEquals(
            DefaultCategories.ALL.map { it.key },
            result.insertedBySeed.map { it.defaultKey },
            "The onCreate path must insert all 18 defaults in canonical order",
        )
        assertTrue(
            result.rows.any { isReserved(it) },
            "The reserved Uncategorized row must be present",
        )
    }

    @Example
    fun upgradeSeedsOnceAndKeepsExistingUserRows() {
        val existing = listOf("Excel", "Laporan Keuangan")
        val result = simulate(
            Script(DbLifecycleEvent.UPGRADE_FROM_V1, existing, ops = emptyList()),
        )

        assertEquals(1, result.seedExecutions, "The upgrade path seeds exactly once")
        assertEquals(
            17,
            result.insertedBySeed.size,
            "The default colliding with the existing 'Excel' row is skipped",
        )
        assertFalse(
            result.insertedBySeed.any { it.defaultKey == DefaultCategories.EXCEL },
            "The colliding default must not be inserted",
        )
        assertEquals(
            existing.map(::canon).toSet(),
            result.rows.filter { it.defaultKey == null && !isReserved(it) }
                .map { canon(it.name) }.toSet(),
            "Existing user categories must be unchanged by the upgrade seed",
        )
    }

    @Example
    fun deletedDefaultStaysGoneAcrossReopens() {
        val ops = List(6) { Op.Reopen as Op } +
            listOf(Op.DeleteDefault(17) as Op) + // Sejarah
            List(6) { Op.Reopen as Op }
        val result = simulate(
            Script(DbLifecycleEvent.CREATE, existingUserNames = emptyList(), ops = ops),
        )

        assertEquals(
            0,
            result.rows.count { it.defaultKey == DefaultCategories.SEJARAH },
            "A deleted default must never be recreated on any later open",
        )
        assertEquals(
            18,
            result.insertedBySeed.size,
            "No additional seed rows may appear after deletions and reopens",
        )
    }

    @Example
    fun renamedDefaultKeepsExactlyOneRowAcrossReopens() {
        val ops = listOf(
            Op.RenameDefault(17, "Histori Dunia") as Op,
            Op.Reopen as Op,
        )
        val result = simulate(
            Script(DbLifecycleEvent.CREATE, existingUserNames = emptyList(), ops = ops),
        )

        val renamed = result.rows.filter { it.defaultKey == DefaultCategories.SEJARAH }
        assertEquals(1, renamed.size, "A renamed default must keep exactly one row")
        assertEquals(
            "Histori Dunia",
            renamed.single().name,
            "The rename must persist as the stored name",
        )
    }

    @Example
    fun planAgainstAFullySeededCatalogInsertsNothing() {
        // Defense in depth for Requirement 21.7: even if a later open bypassed
        // the policy gate and replanned against the seeded catalog's names, no
        // default row could be produced.
        val seededNames = DefaultCategories.ALL.flatMap { listOf(it.nameEn, it.nameId) } +
            reservedNames
        assertTrue(
            DefaultCategorySeed.plan(seededNames).isEmpty(),
            "Planning against every seeded EN/ID name must yield no insertable rows",
        )
    }
}
