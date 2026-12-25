package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.AppLanguage
import com.tangtingtung.readmate.domain.model.Category
import net.jqwik.api.Arbitraries
import net.jqwik.api.Arbitrary
import net.jqwik.api.Example
import net.jqwik.api.ForAll
import net.jqwik.api.GenerationMode
import net.jqwik.api.Property
import net.jqwik.api.Provide
import net.jqwik.kotlin.api.combine
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import java.util.Locale

/**
 * Property-based tests for Displayed-Name resolution in [CategoryNaming].
 *
 * Covers Design Property 24:
 *   For all categories, languages, and Uncategorized names: Uncategorized
 *   displays the given localized reserved name. A row with a known
 *   `defaultKey` and `nameUserOwned = false` displays
 *   `DefaultCategories.byKey(defaultKey).nameFor(language)`. Every other row
 *   displays its stored name, identical in both languages.
 *   `sortedByDisplayName` returns a permutation ordered by these Displayed
 *   Names.
 *
 * **Validates: Requirements 21.9, 21.11, 21.16, 5.6**
 * - Req 21.9: a Default Category displays its localized name from the single
 *   domain table (EN or ID per the Language Preference) until renamed.
 * - Req 21.11: renaming a Default Category makes the name User-owned, and the
 *   User-owned Name then displays unchanged.
 * - Req 21.16: category lists are ordered by Displayed Name in the current
 *   language.
 * - Req 5.6: changing the app language never alters a User-owned Name (nor
 *   any user-created category name); only Default Categories localize.
 */
class CategoryNamingPropertyTest {

    // ── Model of one generated category row ───────────────────────────────────

    /** The Displayed-Name rule a generated row exercises. */
    enum class Kind { UNCATEGORIZED, USER, DEFAULT, DEFAULT_OWNED, CORRUPT_KEY }

    /** One generated category plus the rule its Displayed Name must follow. */
    data class GenCategory(
        val category: Category,
        val kind: Kind,
        val position: Int?, // canonical position for DEFAULT kinds, else null
    )

    /** The expected Displayed Name of [gen] in [language]. */
    private fun expectedDisplayName(
        gen: GenCategory,
        language: AppLanguage,
        uncategorizedName: String,
    ): String = when (gen.kind) {
        Kind.UNCATEGORIZED -> uncategorizedName
        Kind.DEFAULT -> DefaultCategories.ALL[gen.position!!].nameFor(language)
        Kind.USER, Kind.DEFAULT_OWNED, Kind.CORRUPT_KEY -> gen.category.name
    }

    /** Convenience wrapper over [CategoryNaming.displayName]. */
    private fun displayed(
        gen: GenCategory,
        language: AppLanguage,
        uncategorizedName: String,
    ): String = CategoryNaming.displayName(gen.category, language, uncategorizedName)

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /** Both selectable app languages. */
    @Provide
    fun languages(): Arbitrary<AppLanguage> =
        Arbitraries.of(AppLanguage.ENGLISH, AppLanguage.INDONESIAN)

    /** The localized reserved Uncategorized names, plus arbitrary variants. */
    @Provide
    fun uncategorizedNames(): Arbitrary<String> =
        Arbitraries.oneOf(
            Arbitraries.of("Uncategorized", "Tanpa Kategori"),
            Arbitraries.strings().withCharRange(' ', '~').ofMinLength(1).ofMaxLength(20),
        )

    /** All 18 canonical default positions. */
    @Provide
    fun positions(): Arbitrary<Int> = Arbitraries.integers().between(0, 17)

    /** Ordinary (non-reserved) category ids: any id at least 2, never 1. */
    @Provide
    fun ordinaryIds(): Arbitrary<Long> =
        Arbitraries.integers().between(2, 999).map { id -> id.toLong() }

    /** Arbitrary non-blank stored names for user rows and renamed defaults. */
    @Provide
    fun storedNames(): Arbitrary<String> =
        Arbitraries.strings()
            .withCharRange(' ', '~')
            .ofMinLength(1)
            .ofMaxLength(24)
            .filter { it.trim().isNotBlank() }

    /** Curated swatch indices. */
    @Provide
    fun swatches(): Arbitrary<Int> = Arbitraries.integers().between(0, 7)

    /** Default-key strings that resolve to no canonical spec (corrupt rows). */
    @Provide
    fun unknownDefaultKeys(): Arbitrary<String> =
        Arbitraries.strings()
            .withCharRange('a', 'z')
            .ofMinLength(1)
            .ofMaxLength(12)
            .filter { key -> DefaultCategories.byKey(key) == null }
            .map { "ghost_$it" }

    /**
     * One generated category row of every Displayed-Name kind: the reserved
     * Uncategorized row, a user-created row, a seeded default (not renamed),
     * a renamed default carrying a User-owned Name, and a corrupt row whose
     * `defaultKey` resolves to no spec.
     */
    @Provide
    fun genCategories(): Arbitrary<GenCategory> {
        val uncategorized: Arbitrary<GenCategory> = combine(
            storedNames(),
            swatches(),
        ) { name, swatch ->
            GenCategory(
                category = Category(
                    id = Category.UNCATEGORIZED_ID,
                    name = name,
                    colorSwatch = swatch,
                    iconKey = CategoryIconKeys.UNCATEGORIZED,
                ),
                kind = Kind.UNCATEGORIZED,
                position = null,
            )
        }
        val user: Arbitrary<GenCategory> = combine(
            ordinaryIds(),
            storedNames(),
            swatches(),
            Arbitraries.of(CategoryIconKeys.ALL),
        ) { id, name, swatch, icon ->
            GenCategory(
                category = Category(id = id, name = name, colorSwatch = swatch, iconKey = icon),
                kind = Kind.USER,
                position = null,
            )
        }
        val seededDefault: Arbitrary<GenCategory> = combine(
            positions(),
            storedNames(), // stored seed name; the Displayed Name must ignore it
            Arbitraries.integers().between(2, 999),
        ) { position, storedName, id ->
            val spec = DefaultCategories.ALL[position]
            GenCategory(
                category = Category(
                    id = id.toLong(),
                    name = storedName,
                    colorSwatch = spec.swatchIndex,
                    iconKey = spec.iconKey,
                    defaultKey = spec.key,
                    nameUserOwned = false,
                ),
                kind = Kind.DEFAULT,
                position = position,
            )
        }
        val ownedDefault: Arbitrary<GenCategory> = combine(
            positions(),
            storedNames(),
            Arbitraries.integers().between(2, 999),
        ) { position, ownedName, id ->
            val spec = DefaultCategories.ALL[position]
            GenCategory(
                category = Category(
                    id = id.toLong(),
                    name = ownedName,
                    colorSwatch = spec.swatchIndex,
                    iconKey = spec.iconKey,
                    defaultKey = spec.key,
                    nameUserOwned = true,
                ),
                kind = Kind.DEFAULT_OWNED,
                position = position,
            )
        }
        val corrupt: Arbitrary<GenCategory> = combine(
            unknownDefaultKeys(),
            storedNames(),
            swatches(),
            Arbitraries.of(CategoryIconKeys.ALL),
            Arbitraries.integers().between(2, 999),
        ) { key, name, swatch, icon, id ->
            GenCategory(
                category = Category(
                    id = id.toLong(),
                    name = name,
                    colorSwatch = swatch,
                    iconKey = icon,
                    defaultKey = key,
                    nameUserOwned = false,
                ),
                kind = Kind.CORRUPT_KEY,
                position = null,
            )
        }
        return Arbitraries.oneOf(uncategorized, user, seededDefault, ownedDefault, corrupt)
    }

    /** Catalogs mixing every kind of row, with unique non-reserved ids. */
    @Provide
    fun catalogs(): Arbitrary<List<GenCategory>> =
        genCategories().list().ofMinSize(0).ofMaxSize(14).map { rows ->
            // Give every row a unique ordinary id (the reserved Uncategorized
            // row keeps id 1) so permutation checks are exact.
            var next = 2L
            rows.map { row ->
                if (row.kind == Kind.UNCATEGORIZED) {
                    row
                } else {
                    val id = next++
                    row.copy(category = row.category.copy(id = id))
                }
            }
        }

    /** Locales matching the two app languages. */
    private fun localeFor(language: AppLanguage): Locale =
        if (language == AppLanguage.ENGLISH) Locale.ENGLISH else Locale.forLanguageTag("id")

    // ── Property 24A: the Displayed Name follows ownership and language ──────

    /**
     * Property 24A — For every category row (reserved, user-created, seeded
     * default, renamed default, or corrupt default key), language, and
     * localized reserved name, `CategoryNaming.displayName` returns exactly
     * the localized default name for an unrenamed default, the reserved name
     * for Uncategorized, and the stored name in every other case.
     *
     * **Validates: Requirements 21.9, 21.11, 5.6**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun displayedNameFollowsOwnershipAndLanguage(
        @ForAll("genCategories") gen: GenCategory,
        @ForAll("languages") language: AppLanguage,
        @ForAll("uncategorizedNames") uncategorizedName: String,
    ) {
        assertEquals(
            expectedDisplayName(gen, language, uncategorizedName),
            displayed(gen, language, uncategorizedName),
            "Displayed Name mismatch for kind=${gen.kind}, language=$language, " +
                "row=${gen.category}",
        )
    }

    // ── Property 24B: only unrenamed defaults localize; user names never do ──

    /**
     * Property 24B — For every category row whose name is user content (a
     * user-created category, a renamed default, or a corrupt default key) and
     * every pair of languages and reserved names, the Displayed Name is the
     * stored name in both languages, so a language switch never translates or
     * alters a User-owned Name (Requirement 5.6).
     *
     * **Validates: Requirements 21.11, 5.6**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun userOwnedNamesAreIdenticalInBothLanguages(
        @ForAll("genCategories") gen: GenCategory,
        @ForAll("uncategorizedNames") reservedEn: String,
        @ForAll("uncategorizedNames") reservedId: String,
    ) {
        val en = displayed(gen, AppLanguage.ENGLISH, reservedEn)
        val id = displayed(gen, AppLanguage.INDONESIAN, reservedId)

        if (gen.kind == Kind.USER || gen.kind == Kind.DEFAULT_OWNED || gen.kind == Kind.CORRUPT_KEY) {
            assertEquals(
                gen.category.name,
                en,
                "A user-content name must display unchanged in English",
            )
            assertEquals(
                gen.category.name,
                id,
                "A user-content name must display unchanged in Indonesian",
            )
        }
    }

    // ── Property 24C: unrenamed defaults localize from the domain table ───────

    /**
     * Property 24C — For every canonical default position and language, a
     * seeded default row displays `DefaultCategories.byKey(key).nameFor(language)`
     * regardless of its stored row name, and when the EN and ID canonical
     * names differ the two Displayed Names differ, so localization is real
     * rather than a pass-through of the stored name.
     *
     * **Validates: Requirements 21.9, 21.11**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun unrenamedDefaultsLocalizeFromTheDomainTable(
        @ForAll("positions") position: Int,
        @ForAll("languages") language: AppLanguage,
        @ForAll("storedNames") storedName: String,
        @ForAll("uncategorizedNames") uncategorizedName: String,
    ) {
        val spec = DefaultCategories.ALL[position]
        val row = GenCategory(
            category = Category(
                id = 42L,
                name = storedName,
                colorSwatch = spec.swatchIndex,
                iconKey = spec.iconKey,
                defaultKey = spec.key,
                nameUserOwned = false,
            ),
            kind = Kind.DEFAULT,
            position = position,
        )

        assertEquals(
            spec.nameFor(language),
            displayed(row, language, uncategorizedName),
            "An unrenamed default must display its localized table name",
        )

        val en = displayed(row, AppLanguage.ENGLISH, uncategorizedName)
        val id = displayed(row, AppLanguage.INDONESIAN, uncategorizedName)
        if (spec.nameEn != spec.nameId) {
            assertNotEquals(
                en,
                id,
                "Defaults whose EN and ID names differ must localize between languages",
            )
        }
    }

    // ── Property 24D: sortedByDisplayName is a permutation ordered by name ───

    /**
     * Property 24D — For every catalog, language, reserved name, and matching
     * locale, `CategoryNaming.sortedByDisplayName` returns a permutation of the
     * input (same rows, only reordered) whose Displayed Names are
     * non-decreasing under the locale-aware primary-strength comparison.
     *
     * **Validates: Requirement 21.16**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun sortedByDisplayNameIsAnOrderedPermutation(
        @ForAll("catalogs") catalog: List<GenCategory>,
        @ForAll("languages") language: AppLanguage,
        @ForAll("uncategorizedNames") uncategorizedName: String,
    ) {
        val categories = catalog.map { it.category }
        val sorted = CategoryNaming.sortedByDisplayName(
            categories,
            language,
            uncategorizedName,
            localeFor(language),
        )

        // Permutation: the same multiset of rows comes back.
        assertEquals(
            categories.map { it.toString() }.sorted(),
            sorted.map { it.toString() }.sorted(),
            "sortedByDisplayName must return a permutation of the input rows",
        )
        assertEquals(categories.size, sorted.size, "No row may be dropped or duplicated")

        // Ordering: Displayed Names are non-decreasing under the collator.
        val displayedSorted = sorted.map { displayedOf(it, language, uncategorizedName) }
        val collator = java.text.Collator.getInstance(localeFor(language))
            .apply { strength = java.text.Collator.PRIMARY }
        displayedSorted.zipWithNext().forEach { (earlier, later) ->
            assertTrue(
                collator.compare(earlier, later) <= 0,
                "Displayed Names must be non-decreasing ('$earlier' then '$later')",
            )
        }
    }

    private fun displayedOf(
        category: Category,
        language: AppLanguage,
        uncategorizedName: String,
    ): String = CategoryNaming.displayName(category, language, uncategorizedName)

    // ── Edge-case @Example tests ──────────────────────────────────────────────

    @Example
    fun renamedDefaultShowsTheUserOwnedNameInBothLanguages() {
        val spec = DefaultCategories.ALL.first { it.key == DefaultCategories.SEJARAH }
        val row = Category(
            id = 7L,
            name = "Histori Dunia",
            colorSwatch = spec.swatchIndex,
            iconKey = spec.iconKey,
            defaultKey = spec.key,
            nameUserOwned = true,
        )

        assertEquals(
            "Histori Dunia",
            CategoryNaming.displayName(row, AppLanguage.ENGLISH, "Uncategorized"),
        )
        assertEquals(
            "Histori Dunia",
            CategoryNaming.displayName(row, AppLanguage.INDONESIAN, "Tanpa Kategori"),
        )
    }

    @Example
    fun userCategoryShowsItsStoredNameInBothLanguages() {
        val row = Category(id = 9L, name = "Skripsi 2025", colorSwatch = 3, iconKey = CategoryIconKeys.SAINS)

        assertEquals("Skripsi 2025", CategoryNaming.displayName(row, AppLanguage.ENGLISH, "Uncategorized"))
        assertEquals("Skripsi 2025", CategoryNaming.displayName(row, AppLanguage.INDONESIAN, "Tanpa Kategori"))
    }

    @Example
    fun unrenamedDefaultSwitchesWithTheLanguage() {
        val spec = DefaultCategories.ALL.first { it.key == DefaultCategories.BELAJAR }
        val row = Category(
            id = 4L,
            name = spec.nameId,
            colorSwatch = spec.swatchIndex,
            iconKey = spec.iconKey,
            defaultKey = spec.key,
            nameUserOwned = false,
        )

        assertEquals("Study", CategoryNaming.displayName(row, AppLanguage.ENGLISH, "Uncategorized"))
        assertEquals("Belajar", CategoryNaming.displayName(row, AppLanguage.INDONESIAN, "Tanpa Kategori"))
    }

    @Example
    fun uncategorizedShowsTheLocalizedReservedName() {
        val row = Category(
            id = Category.UNCATEGORIZED_ID,
            name = "reserved",
            colorSwatch = 0,
            iconKey = CategoryIconKeys.UNCATEGORIZED,
        )

        assertEquals("Uncategorized", CategoryNaming.displayName(row, AppLanguage.ENGLISH, "Uncategorized"))
        assertEquals("Tanpa Kategori", CategoryNaming.displayName(row, AppLanguage.INDONESIAN, "Tanpa Kategori"))
    }

    @Example
    fun unknownDefaultKeyFallsBackToTheStoredName() {
        val row = Category(
            id = 12L,
            name = "Koleksi Lama",
            colorSwatch = 2,
            iconKey = CategoryIconKeys.NOVEL,
            defaultKey = "ghost_missing",
            nameUserOwned = false,
        )

        assertEquals("Koleksi Lama", CategoryNaming.displayName(row, AppLanguage.ENGLISH, "Uncategorized"))
        assertEquals("Koleksi Lama", CategoryNaming.displayName(row, AppLanguage.INDONESIAN, "Tanpa Kategori"))
    }

    @Example
    fun sortedByDisplayNameOrdersByDisplayedNames() {
        val belajar = DefaultCategories.ALL.first { it.key == DefaultCategories.BELAJAR }
        val sejarah = DefaultCategories.ALL.first { it.key == DefaultCategories.SEJARAH }
        val rows = listOf(
            Category(id = 9L, name = "Riset Kampus", colorSwatch = 0, iconKey = CategoryIconKeys.SAINS),
            Category(
                id = 3L, name = belajar.nameId, colorSwatch = belajar.swatchIndex,
                iconKey = belajar.iconKey, defaultKey = belajar.key, nameUserOwned = false,
            ),
            Category(
                id = 5L, name = "Arsip Lama", colorSwatch = sejarah.swatchIndex,
                iconKey = sejarah.iconKey, defaultKey = sejarah.key, nameUserOwned = true,
            ),
            Category(
                id = Category.UNCATEGORIZED_ID, name = "reserved", colorSwatch = 0,
                iconKey = CategoryIconKeys.UNCATEGORIZED,
            ),
        )

        // EN displayed names: "Arsip Lama", "Riset Kampus", "Study", "Uncategorized".
        val sortedEn = CategoryNaming.sortedByDisplayName(rows, AppLanguage.ENGLISH, "Uncategorized", Locale.ENGLISH)
        assertEquals(
            listOf(5L, 9L, 3L, 1L),
            sortedEn.map { it.id },
            "English order: Arsip Lama, Riset Kampus, Study (Belajar), Uncategorized",
        )

        // ID displayed names: "Arsip Lama", "Belajar", "Riset Kampus", "Tanpa Kategori".
        val sortedId = CategoryNaming.sortedByDisplayName(rows, AppLanguage.INDONESIAN, "Tanpa Kategori", Locale.forLanguageTag("id"))
        assertEquals(
            listOf(5L, 3L, 9L, 1L),
            sortedId.map { it.id },
            "Indonesian order: Arsip Lama, Belajar, Riset Kampus, Tanpa Kategori — the " +
                "default localizes, the user-owned names never do",
        )
    }
}
