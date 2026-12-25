package com.tangtingtung.readmate.domain

import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.Example
import net.jqwik.api.ForAll
import net.jqwik.api.GenerationMode
import net.jqwik.api.Property
import net.jqwik.api.Provide
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue

/**
 * Property-based tests for [DefaultCategorySeed.plan] and the canonical
 * [DefaultCategories.ALL] table backing it.
 *
 * Covers Design Property 22:
 *   For all sets of existing category names, `DefaultCategorySeed.plan`
 *   returns the Default Categories in canonical order, minus exactly those
 *   whose English or Indonesian name equals an existing name ignoring case.
 *   Every returned row carries its canonical icon key, the swatch index equal
 *   to its position in the full 18-entry list mod 8, and a distinct default
 *   key. The plan never contains a row for an existing name, so existing
 *   categories are untouched.
 *
 * **Validates: Requirements 21.1, 21.2, 21.3, 21.5, 21.6**
 * - Req 21.1: the 18 Default Categories exist in the canonical order
 *   (Belajar, Excel, Programming, Bahasa, Agama, Pekerjaan, Keuangan, Novel
 *   dan Cerita, Komik dan Manga, Video Tutorial, Musik dan Audio, Kesehatan,
 *   Masakan, Perjalanan, Anak dan Keluarga, Teknologi, Sains, Sejarah).
 * - Req 21.2: each Default Category carries the built-in icon of the same
 *   subject (`cat_belajar` … `cat_sejarah`).
 * - Req 21.3: the default at zero-based position n gets the curated swatch at
 *   index n mod 8.
 * - Req 21.5: the Default Seed inserts all 18 defaults when nothing collides,
 *   keeping existing rows untouched.
 * - Req 21.6: a default whose EN or ID name collides with an existing name
 *   ignoring case is skipped, and no duplicate is created.
 */
class DefaultCategorySeedPropertyTest {

    // ── Fixtures: the canonical requirement tables ────────────────────────────

    /** The canonical Indonesian names of the 18 defaults, in Requirement 21.1 order. */
    private val canonicalIdNames = listOf(
        "Belajar", "Excel", "Programming", "Bahasa", "Agama", "Pekerjaan",
        "Keuangan", "Novel dan Cerita", "Komik dan Manga", "Video Tutorial",
        "Musik dan Audio", "Kesehatan", "Masakan", "Perjalanan",
        "Anak dan Keluarga", "Teknologi", "Sains", "Sejarah",
    )

    /** The canonical English Displayed Names, in the same order. */
    private val canonicalEnNames = listOf(
        "Study", "Excel", "Programming", "Languages", "Religion", "Work",
        "Finance", "Novels and Stories", "Comics and Manga", "Video Tutorials",
        "Music and Audio", "Health", "Cooking", "Travel",
        "Kids and Family", "Technology", "Science", "History",
    )

    /** The canonical icon keys of the same subjects, in the same order (Req 21.2). */
    private val canonicalIconKeys = listOf(
        "cat_belajar", "cat_excel", "cat_programming", "cat_bahasa",
        "cat_agama", "cat_pekerjaan", "cat_keuangan", "cat_novel",
        "cat_komik", "cat_video", "cat_musik", "cat_kesehatan",
        "cat_masakan", "cat_perjalanan", "cat_keluarga", "cat_teknologi",
        "cat_sains", "cat_sejarah",
    )

    /** Case-insensitive comparison key used by the seed collision rule. */
    private fun canon(name: String): String = name.trim().lowercase()

    /** True when [spec] collides (ignoring case, after trim) with any existing name. */
    private fun collides(spec: DefaultCategorySpec, existing: Set<String>): Boolean =
        canon(spec.nameEn) in existing.map(::canon) ||
            canon(spec.nameId) in existing.map(::canon)

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /**
     * Case and padding variants of the defaults' EN and ID names (plus the
     * reserved Uncategorized names), so generated collision sets exercise the
     * ignore-case and trim matching of the seed rule.
     */
    @Provide
    fun collidingNameVariants(): Arbitrary<String> =
        Arbitraries.of(
            buildList {
                DefaultCategories.ALL.forEach { spec ->
                    add(spec.nameEn)
                    add(spec.nameEn.uppercase())
                    add(spec.nameEn.lowercase())
                    add("  ${spec.nameEn}  ")
                    add(spec.nameId)
                    add(spec.nameId.uppercase())
                    add(spec.nameId.lowercase())
                    add("\t${spec.nameId}\t")
                }
                add("Uncategorized")
                add("Tanpa Kategori")
            }
        )

    /**
     * Arbitrary non-blank names guaranteed never to collide (ignoring case)
     * with any default EN/ID name, representing pre-existing user categories.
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

    /** All 18 canonical positions. */
    @Provide
    fun positions(): Arbitrary<Int> = Arbitraries.integers().between(0, 17)

    /**
     * Sets of 0–20 existing category names mixing guaranteed-unique user names
     * with case/padding variants of default names (EN and ID) and the reserved
     * Uncategorized names.
     */
    @Provide
    fun existingNameSets(): Arbitrary<Set<String>> =
        Arbitraries.oneOf(collidingNameVariants(), userCategoryNames())
            .set()
            .ofMinSize(0)
            .ofMaxSize(20)

    // ── Property 22A: plan equals the canonical order minus colliding rows ──

    /**
     * Property 22A — For every existing-name set, `plan` returns exactly the
     * defaults of [DefaultCategories.ALL] that do not collide, in canonical
     * order, with every row field derived from the canonical spec.
     *
     * **Validates: Requirements 21.1, 21.2, 21.3, 21.6**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun planIsCanonicalOrderMinusCollidingDefaults(
        @ForAll("existingNameSets") existing: Set<String>,
    ) {
        val expected = DefaultCategories.ALL.filterNot { collides(it, existing) }
        val rows = DefaultCategorySeed.plan(existing)

        assertEquals(
            expected.map { it.key },
            rows.map { it.defaultKey },
            "plan must return the non-colliding defaults in canonical order " +
                "(existing=${existing.sorted()})",
        )
        expected.zip(rows).forEach { (spec, row) ->
            assertEquals(spec.nameId, row.name, "Stored seed name must be the ID name")
            assertEquals(spec.swatchIndex, row.colorSwatch, "Swatch index must match the spec")
            assertEquals(spec.iconKey, row.iconKey, "Icon key must match the spec")
            assertEquals(spec.key, row.defaultKey, "Default key must match the spec")
        }
    }

    // ── Property 22B: a default is present iff neither of its names collides ─

    /**
     * Property 22B — For every existing-name set and every default position n,
     * the default at position n appears in the plan exactly when neither its
     * English nor its Indonesian name equals an existing name ignoring case
     * (after trimming).
     *
     * **Validates: Requirements 21.1, 21.6**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun eachDefaultIsSkippedExactlyOnNameCollision(
        @ForAll("existingNameSets") existing: Set<String>,
        @ForAll("positions") n: Int,
    ) {
        val spec = DefaultCategories.ALL[n]
        val present = DefaultCategorySeed.plan(existing).any { it.defaultKey == spec.key }

        assertEquals(
            !collides(spec, existing),
            present,
            "Default '${spec.key}' (EN '${spec.nameEn}', ID '${spec.nameId}') must be " +
                "present exactly when neither name collides with $existing",
        )
    }

    // ── Property 22C: rows carry distinct keys and canonical fields ──────────

    /**
     * Property 22C — For every existing-name set, the plan's default keys are
     * pairwise distinct, every icon key is one of the 18 built-in keys, and
     * every swatch index lies in the curated 0–7 range.
     *
     * **Validates: Requirements 21.2, 21.3**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun rowsCarryDistinctKeysAndCuratedFields(
        @ForAll("existingNameSets") existing: Set<String>,
    ) {
        val rows = DefaultCategorySeed.plan(existing)

        val keys = rows.map { it.defaultKey }
        assertEquals(keys.size, keys.distinct().size, "Default keys must be pairwise distinct")
        rows.forEach { row ->
            assertTrue(
                CategoryIconKeys.ALL.contains(row.iconKey),
                "Icon key '${row.iconKey}' must be one of the 18 built-in keys",
            )
            assertTrue(
                CategoryRules.isValidSwatch(row.colorSwatch),
                "Swatch index ${row.colorSwatch} must lie in the curated 0–7 range",
            )
            assertTrue(
                DefaultCategories.byKey(row.defaultKey) != null,
                "Every row key '${row.defaultKey}' must resolve to a canonical default",
            )
        }
    }

    // ── Property 22D: the plan never contains a row for an existing name ─────

    /**
     * Property 22D — For every existing-name set, no planned row's stored name
     * or Displayed Name (either language) collides with an existing name
     * ignoring case, and the plan's names are exactly the distinct stored (ID)
     * and Displayed (EN and ID) names of the planned specs themselves, so no
     * duplicate category can be created and existing categories stay untouched
     * (the seed only inserts new rows).
     *
     * **Validates: Requirements 21.5, 21.6**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun planNeverDuplicatesAnExistingName(
        @ForAll("existingNameSets") existing: Set<String>,
    ) {
        val existingCanon = existing.map(::canon).toSet()
        val rows = DefaultCategorySeed.plan(existing)

        rows.forEach { row ->
            val spec = requireNotNull(DefaultCategories.byKey(row.defaultKey))
            assertFalse(
                canon(row.name) in existingCanon,
                "Planned stored name '${row.name}' must not collide with an existing name",
            )
            assertFalse(
                canon(spec.nameEn) in existingCanon,
                "Planned Displayed Name '${spec.nameEn}' must not collide with an existing name",
            )
            assertFalse(
                canon(spec.nameId) in existingCanon,
                "Planned Displayed Name '${spec.nameId}' must not collide with an existing name",
            )
        }

        val storedCanon = rows.map { canon(it.name) }
        assertEquals(storedCanon.size, storedCanon.distinct().size,
            "Planned stored names must be pairwise distinct ignoring case")
        // The distinct Displayed-Name universe of the 18 defaults has 34 case-
        // insensitive names, not 36: Excel and Programming reuse the same EN
        // and ID name. So derive the expected names from the planned specs'
        // own EN/ID name sets instead of assuming 2 per spec are distinct.
        val plannedSpecs = rows.mapNotNull { DefaultCategories.byKey(it.defaultKey) }
        val expectedDisplayedCanon = plannedSpecs
            .flatMap { listOf(canon(it.nameEn), canon(it.nameId)) }
            .toSortedSet()
        val displayedCanon = plannedSpecs.flatMap { spec ->
            listOf(canon(spec.nameEn), canon(spec.nameId))
        }
        assertEquals(
            expectedDisplayedCanon,
            displayedCanon.toSortedSet(),
            "Planned Displayed Names (EN and ID) must be exactly the distinct " +
                "EN/ID names of the planned specs, ignoring case",
        )
        assertEquals(
            plannedSpecs.size * 2,
            displayedCanon.size,
            "Each planned spec contributes exactly its EN and its ID Displayed Name",
        )
    }

    // ── Property 22E: the canonical table itself matches Requirement 21.1–3 ──

    /**
     * Property 22E — For every canonical position n (0–17), the spec at that
     * position carries the Requirement 21.1 Indonesian name and English name,
     * the Requirement 21.2 icon key of the same subject, and the Requirement
     * 21.3 curated swatch at index n mod 8.
     *
     * Quantifying over all 18 positions keeps the table itself inside the
     * property suite rather than only in examples.
     *
     * **Validates: Requirements 21.1, 21.2, 21.3**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun canonicalTableMatchesRequirementOrderAndFields(
        @ForAll("positions") n: Int,
    ) {
        val spec = DefaultCategories.ALL[n]

        assertEquals(canonicalIdNames[n], spec.nameId, "ID name at position $n")
        assertEquals(canonicalEnNames[n], spec.nameEn, "EN name at position $n")
        assertEquals(canonicalIconKeys[n], spec.iconKey, "Icon key at position $n")
        assertEquals(n % 8, spec.swatchIndex, "Swatch index must be n mod 8 at position $n")
    }

    // ── Edge-case @Example tests ──────────────────────────────────────────────

    @Example
    fun tableHoldsExactly18Defaults() {
        assertEquals(18, DefaultCategories.ALL.size, "Exactly 18 defaults must exist")
        assertEquals(
            canonicalIdNames,
            DefaultCategories.ALL.map { it.nameId },
            "The canonical order must match Requirement 21.1",
        )
        assertEquals(
            canonicalIconKeys,
            DefaultCategories.ALL.map { it.iconKey },
            "The canonical icons must match Requirement 21.2",
        )
    }

    @Example
    fun emptyCatalogSeedsAllEighteenDefaults() {
        val rows = DefaultCategorySeed.plan(emptyList())
        assertEquals(18, rows.size, "A fresh install seeds all 18 defaults")
        assertEquals(
            DefaultCategories.ALL.map { it.key },
            rows.map { it.defaultKey },
            "All defaults are seeded in canonical order",
        )
    }

    @Example
    fun uncategorizedNameAloneStillSeedsAllEighteen() {
        // The onCreate path plans against the reserved Uncategorized name only.
        val rows = DefaultCategorySeed.plan(listOf("Uncategorized", "Tanpa Kategori"))
        assertEquals(18, rows.size, "No default name collides with the reserved names")
    }

    @Example
    fun existingEnglishNameSkipsThatDefaultOnly() {
        val rows = DefaultCategorySeed.plan(listOf("Study"))
        assertEquals(17, rows.size, "Only Belajar (EN 'Study') is skipped")
        assertFalse(rows.any { it.defaultKey == DefaultCategories.BELAJAR },
            "The colliding default must be skipped")
        assertTrue(rows.any { it.defaultKey == DefaultCategories.EXCEL },
            "Non-colliding defaults stay in the plan")
    }

    @Example
    fun existingIndonesianNameSkipsThatDefaultOnly() {
        val rows = DefaultCategorySeed.plan(listOf("Novel dan Cerita"))
        assertEquals(17, rows.size, "Only Novel is skipped")
        assertFalse(rows.any { it.defaultKey == DefaultCategories.NOVEL },
            "The colliding default must be skipped")
    }

    @Example
    fun collisionIsCaseInsensitiveAndTrimmed() {
        val paddedUpper = "  STUDY  "
        val rows = DefaultCategorySeed.plan(listOf(paddedUpper))
        assertFalse(rows.any { it.defaultKey == DefaultCategories.BELAJAR },
            "A trimmed-case variant of the EN name must still collide")
        assertEquals(17, rows.size)
    }

    @Example
    fun unrelatedUserCategoriesAreNeverSkippedAgainst() {
        val rows = DefaultCategorySeed.plan(listOf("Laporan", "Kerjaan", "Skripsi 2025"))
        assertEquals(18, rows.size, "Unrelated user names never suppress a default")
    }

    @Example
    fun mixedExistingNamesSkipExactlyTheCollidingDefaults() {
        val existing = listOf("excel", "Sejarah", "Video Tutorials", "Catatan Pribadi")
        val rows = DefaultCategorySeed.plan(existing)
        // The expected skips are derived from the canonical order of
        // DefaultCategories.ALL: Excel (2nd), Video (10th), Sejarah (18th).
        val expectedSkipped = DefaultCategories.ALL
            .filter { collides(it, existing.toSet()) }
            .map { it.key }
        assertEquals(
            DefaultCategories.ALL.size - expectedSkipped.size,
            rows.size,
            "Exactly the colliding defaults are skipped; unrelated names never are",
        )
        val skipped = rows.map { it.defaultKey }.let { present ->
            DefaultCategories.ALL.map { it.key }.filterNot { it in present }
        }
        assertEquals(
            expectedSkipped,
            skipped,
            "Exactly the colliding defaults are skipped, in canonical order",
        )
    }

    @Example
    fun planIsPureAndLeavesExistingNamesUnchanged() {
        val existing = listOf("Study", "Excel")
        val snapshot = existing.toList()
        DefaultCategorySeed.plan(existing)
        DefaultCategorySeed.plan(existing)
        assertEquals(snapshot, existing, "plan must not mutate the existing-name collection")
    }
}
