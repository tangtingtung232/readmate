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
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue

/**
 * Property-based tests for the Displayed-Name duplicate check exposed by
 * [CategoryNaming.isAcceptableSubmittedName] over [CategoryRules.isAcceptable].
 *
 * Covers Design Property 26:
 *   For all catalogs mixing Default, user-created, and Uncategorized rows, all
 *   languages, and all proposed names, a proposal for a new or renamed
 *   category is accepted exactly when its trimmed form is non-blank and no
 *   other category's Displayed Name in that language matches it ignoring case.
 *
 * **Validates: Requirement 21.15**
 * - Req 21.15: WHEN THE app checks a submitted Category name for duplicates,
 *   THE app SHALL compare it ignoring case against the Displayed Names of all
 *   other categories in the current Language Preference.
 */
class CategoryDuplicateDisplayedNamePropertyTest {

    // ── Model of one generated category row ───────────────────────────────────

    /** The Displayed-Name rule a generated row exercises. */
    enum class Kind { UNCATEGORIZED, USER, DEFAULT, DEFAULT_OWNED, CORRUPT_KEY }

    /** One generated category plus the rule its Displayed Name must follow. */
    data class GenCategory(
        val category: Category,
        val kind: Kind,
        val position: Int?, // canonical position for DEFAULT kinds, else null
    )

    /** The expected Displayed Name of [gen] in [language] (independent model). */
    private fun expectedDisplayName(
        gen: GenCategory,
        language: AppLanguage,
        uncategorizedName: String,
    ): String = when (gen.kind) {
        Kind.UNCATEGORIZED -> uncategorizedName
        Kind.DEFAULT -> DefaultCategories.ALL[gen.position!!].nameFor(language)
        Kind.USER, Kind.DEFAULT_OWNED, Kind.CORRUPT_KEY -> gen.category.name
    }

    /**
     * The expected acceptance of [proposed] (Requirement 21.15 and the blank
     * rule of Requirement 7.4): accepted exactly when the trimmed form is
     * non-blank and no category *other than* the edited one (null when
     * creating) displays a name that equals it ignoring case after trimming.
     */
    private fun expectedAcceptance(
        catalog: List<GenCategory>,
        edited: GenCategory?,
        language: AppLanguage,
        uncategorizedName: String,
        proposed: String,
    ): Boolean {
        val trimmed = proposed.trim()
        if (trimmed.isBlank()) return false
        val others = catalog
            .filter { it.category.id != edited?.category?.id }
            .map { expectedDisplayName(it, language, uncategorizedName) }
        val lowerTrimmed = trimmed.lowercase()
        return others.none { it.trim().lowercase() == lowerTrimmed }
    }

    /** The acceptance result under test. */
    private fun accepted(
        catalog: List<GenCategory>,
        edited: GenCategory?,
        language: AppLanguage,
        uncategorizedName: String,
        proposed: String,
    ): Boolean = CategoryNaming.isAcceptableSubmittedName(
        proposed,
        edited?.category,
        catalog.map { it.category },
        language,
        uncategorizedName,
    )

    // ── Arbitrary providers ───────────────────────────────────────────────────

    /** Both selectable app languages. */
    @Provide
    fun languages(): Arbitrary<AppLanguage> =
        Arbitraries.of(AppLanguage.ENGLISH, AppLanguage.INDONESIAN)

    /**
     * Localized reserved Uncategorized names: the canonical EN and ID
     * constants plus arbitrary non-blank trim-stable variants.
     */
    @Provide
    fun uncategorizedNames(): Arbitrary<String> =
        Arbitraries.oneOf(
            Arbitraries.of("Uncategorized", "Tanpa Kategori"),
            Arbitraries.strings()
                .withCharRange(' ', '~')
                .ofMinLength(1)
                .ofMaxLength(20)
                .map { name -> name.trim() }
                .filter { name -> name.isNotBlank() },
        )

    /** All 18 canonical default positions. */
    @Provide
    fun positions(): Arbitrary<Int> = Arbitraries.integers().between(0, 17)

    /** Ordinary (non-reserved) category ids: any id at least 2, never 1. */
    @Provide
    fun ordinaryIds(): Arbitrary<Long> =
        Arbitraries.integers().between(2, 999).map { id -> id.toLong() }

    /** Arbitrary non-blank trim-stable stored names for user content rows. */
    @Provide
    fun storedNames(): Arbitrary<String> =
        Arbitraries.strings()
            .withCharRange(' ', '~')
            .ofMinLength(1)
            .ofMaxLength(24)
            .map { name -> name.trim() }
            .filter { name -> name.isNotBlank() }

    /**
     * Fully arbitrary raw proposals, including empty, blank, and
     * whitespace-only strings, so the blank-rejection side of the property is
     * exercised too.
     */
    @Provide
    fun rawNames(): Arbitrary<String> =
        Arbitraries.strings()
            .withCharRange(' ', '~')
            .ofMinLength(0)
            .ofMaxLength(20)

    /** Curated swatch indices. */
    @Provide
    fun swatches(): Arbitrary<Int> = Arbitraries.integers().between(0, 7)

    /** The 18 picker icon keys; the reserved neutral icon is never submitted. */
    @Provide
    fun iconKeys(): Arbitrary<String> = Arbitraries.of(CategoryIconKeys.ALL)

    /** Case toggles for collision variants that must still be rejected. */
    @Provide
    fun upperToggles(): Arbitrary<Boolean> = Arbitraries.of(true, false)

    /** Whitespace padding of length 0 to 4 for submitted names. */
    @Provide
    fun paddings(): Arbitrary<String> =
        Arbitraries.strings().withChars(' ', '\t', '\n', '\r')
            .ofMinLength(0)
            .ofMaxLength(4)

    /** Default-key strings that resolve to no canonical spec (corrupt rows). */
    @Provide
    fun unknownDefaultKeys(): Arbitrary<String> =
        Arbitraries.strings()
            .withCharRange('a', 'z')
            .ofMinLength(1)
            .ofMaxLength(12)
            .filter { key -> DefaultCategories.byKey(key) == null }
            .map { "ghost_$it" }

    /** The canonical Displayed-Name pool: default table names and the reserved names. */
    @Provide
    fun canonicalDisplayedNames(): Arbitrary<String> =
        Arbitraries.oneOf(
            Arbitraries.of(DefaultCategories.ALL.flatMap { listOf(it.nameEn, it.nameId) }),
            Arbitraries.of("Uncategorized", "Tanpa Kategori"),
        )

    /**
     * Directed proposals that collide with real Displayed-Name space: canonical
     * default and reserved names, plus their case variants, wrapped in
     * arbitrary whitespace.
     */
    @Provide
    fun collidingNames(): Arbitrary<String> =
        combine(paddings(), paddings(), upperToggles(), canonicalDisplayedNames()) { l, r, upper, name ->
            val core = if (upper) name.uppercase() else name.lowercase()
            l + core + r
        }

    /** Every proposal shape the duplicate check must handle. */
    @Provide
    fun proposedNames(): Arbitrary<String> =
        Arbitraries.oneOf(
            rawNames(),
            storedNames(),
            collidingNames(),
        )

    /**
     * One generated category row of every Displayed-Name kind: the reserved
     * Uncategorized row, a user-created row, a seeded default (not renamed), a
     * renamed default carrying a User-owned Name, and a corrupt row whose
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
            iconKeys(),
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
            iconKeys(),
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

    /**
     * Catalogs mixing Default, user-created, renamed-default, corrupt, and
     * Uncategorized rows, with the reserved row kept unique and every ordinary
     * row given a unique id, so duplicate comparisons are id-exact.
     */
    @Provide
    fun catalogs(): Arbitrary<List<GenCategory>> =
        genCategories().list().ofMinSize(0).ofMaxSize(14).map { rows ->
            val result = mutableListOf<GenCategory>()
            var next = 2L
            for (row in rows) {
                if (row.kind == Kind.UNCATEGORIZED && result.any { it.kind == Kind.UNCATEGORIZED }) {
                    continue // a real database holds exactly one reserved row
                }
                val id = if (row.kind == Kind.UNCATEGORIZED) Category.UNCATEGORIZED_ID else next++
                result.add(row.copy(category = row.category.copy(id = id)))
            }
            result
        }

    /** Pickers for the edited row of a generated catalog. */
    @Provide
    fun editPickers(): Arbitrary<Int> = Arbitraries.integers().between(0, 13)

    /** Toggles between a create proposal (no edited row) and a rename proposal. */
    @Provide
    fun renameToggles(): Arbitrary<Boolean> = Arbitraries.of(true, false)

    /** Index pickers used to draw one row out of a generated catalog. */
    @Provide
    fun rowPickers(): Arbitrary<Int> = Arbitraries.integers().between(0, 13)

    // ── Property 26A: acceptance is the trimmed, Displayed-Name biconditional ──

    /**
     * Property 26A — For every catalog mixing Default, user-created, renamed,
     * corrupt, and Uncategorized rows, every language, every localized
     * reserved name, every proposal shape (blank, arbitrary, whitespace-padded
     * case variants of canonical Displayed Names), and both the create path
     * (no edited row) and the rename path (an edited row drawn from the
     * catalog), the proposal is accepted exactly when its trimmed form is
     * non-blank and no category other than the edited one displays a name that
     * equals it ignoring case.
     *
     * **Validates: Requirement 21.15**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun acceptanceIsTheTrimmedDisplayedNameBiconditional(
        @ForAll("catalogs") catalog: List<GenCategory>,
        @ForAll("languages") language: AppLanguage,
        @ForAll("uncategorizedNames") uncategorizedName: String,
        @ForAll("proposedNames") proposed: String,
        @ForAll("editPickers") editPicker: Int,
        @ForAll("renameToggles") isRename: Boolean,
    ) {
        val edited: GenCategory? =
            if (isRename && catalog.isNotEmpty()) catalog[editPicker % catalog.size] else null

        assertEquals(
            expectedAcceptance(catalog, edited, language, uncategorizedName, proposed),
            accepted(catalog, edited, language, uncategorizedName, proposed),
            "Acceptance mismatch for catalog kinds=${catalog.map { it.kind }}, " +
                "edited=${edited?.kind}, language=$language, proposed='$proposed'",
        )
    }

    // ── Property 26B: the edited row itself never blocks its own rename ───────

    /**
     * Property 26B — For every catalog, every row of it chosen as the edited
     * row, every language, and every padding and case toggle, submitting a
     * whitespace-padded case variant of the edited row's own Displayed Name is
     * accepted exactly when no *other* row displays that Displayed Name
     * ignoring case: the duplicate check compares against the Displayed Names
     * of all other categories only, never the edited one.
     *
     * **Validates: Requirement 21.15**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun theEditedRowNeverBlocksItsOwnDisplayedName(
        @ForAll("catalogs") catalog: List<GenCategory>,
        @ForAll("languages") language: AppLanguage,
        @ForAll("uncategorizedNames") uncategorizedName: String,
        @ForAll("editPickers") editPicker: Int,
        @ForAll("paddings") padLeft: String,
        @ForAll("paddings") padRight: String,
        @ForAll("upperToggles") toUpper: Boolean,
    ) {
        if (catalog.isEmpty()) return // nothing to rename; the create path is 26A

        val edited = catalog[editPicker % catalog.size]
        val ownDisplayed = expectedDisplayName(edited, language, uncategorizedName)
        val variant = if (toUpper) ownDisplayed.uppercase() else ownDisplayed.lowercase()
        val proposed = "$padLeft$variant$padRight"

        assertEquals(
            expectedAcceptance(catalog, edited, language, uncategorizedName, proposed),
            accepted(catalog, edited, language, uncategorizedName, proposed),
            "A case variant of the edited row's own Displayed Name must collide only with " +
                "the Displayed Names of the other rows (edited=${edited.kind}, " +
                "proposed='$proposed')",
        )
    }

    // ── Property 26C: directed rejection against every other Displayed Name ──

    /**
     * Property 26C — For every catalog with at least two rows, every pair of
     * distinct rows, every language, and every padding and case toggle,
     * submitting a whitespace-padded case variant of the second row's Displayed
     * Name while the first row is the edited one is always rejected, because
     * that Displayed Name belongs to another category.
     *
     * **Validates: Requirement 21.15**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun anotherRowsDisplayedNameIsAlwaysRejected(
        @ForAll("catalogs") catalog: List<GenCategory>,
        @ForAll("languages") language: AppLanguage,
        @ForAll("uncategorizedNames") uncategorizedName: String,
        @ForAll("rowPickers") editedPicker: Int,
        @ForAll("rowPickers") blockerPicker: Int,
        @ForAll("paddings") padLeft: String,
        @ForAll("paddings") padRight: String,
        @ForAll("upperToggles") toUpper: Boolean,
    ) {
        if (catalog.size < 2) return

        val edited = catalog[editedPicker % catalog.size]
        val blocker = catalog[blockerPicker % catalog.size]
        if (blocker.category.id == edited.category.id) return

        val blockerDisplayed = expectedDisplayName(blocker, language, uncategorizedName)
        val variant = if (toUpper) blockerDisplayed.uppercase() else blockerDisplayed.lowercase()
        val proposed = "$padLeft$variant$padRight"

        assertFalse(
            accepted(catalog, edited, language, uncategorizedName, proposed),
            "A proposal matching the Displayed Name of another row ('$blockerDisplayed') " +
                "ignoring case must be rejected (language=$language, proposed='$proposed')",
        )
    }

    // ── Property 26D: directed acceptance of a guaranteed-fresh name ───────────

    /**
     * Property 26D — For every catalog, language, reserved name, and seed
     * string, a proposal built by extending the seed until it differs ignoring
     * case from every Displayed Name in the catalog (the edited row included)
     * is always accepted, and the create path accepts it for the empty catalog
     * too.
     *
     * **Validates: Requirement 21.15**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun aNameFreshAgainstEveryDisplayedNameIsAlwaysAccepted(
        @ForAll("catalogs") catalog: List<GenCategory>,
        @ForAll("languages") language: AppLanguage,
        @ForAll("uncategorizedNames") uncategorizedName: String,
        @ForAll("storedNames") seed: String,
        @ForAll("editPickers") editPicker: Int,
        @ForAll("renameToggles") isRename: Boolean,
    ) {
        val displayedNames = catalog
            .map { expectedDisplayName(it, language, uncategorizedName).trim().lowercase() }
            .toSet()

        // Extend the seed until it collides with no Displayed Name. The set of
        // Displayed Names is finite, so this loop terminates.
        var proposed = "fresh $seed"
        var guard = 0
        while (proposed.trim().lowercase() in displayedNames && guard < 64) {
            proposed += "!${'a' + guard % 26}"
            guard++
        }

        val edited: GenCategory? =
            if (isRename && catalog.isNotEmpty()) catalog[editPicker % catalog.size] else null

        assertTrue(
            accepted(catalog, edited, language, uncategorizedName, proposed),
            "A name differing from every Displayed Name must be accepted " +
                "(language=$language, proposed='$proposed')",
        )
    }

    // ── Property 26E: acceptance follows the language, not the stored names ────

    /**
     * Property 26E — For every catalog, every unrenamed default row of it, and
     * the default's two localized table names, submitting that name padded is
     * rejected in the language where it is the row's Displayed Name, while a
     * stored-name comparison would reject it in both languages. The check
     * therefore runs on Displayed Names localized per the Language Preference,
     * not on stored names.
     *
     * **Validates: Requirement 21.15**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun duplicateDetectionIsLocalizedPerLanguage(
        @ForAll("catalogs") catalog: List<GenCategory>,
        @ForAll("languages") language: AppLanguage,
        @ForAll("uncategorizedNames") uncategorizedName: String,
        @ForAll("positions") position: Int,
        @ForAll("paddings") padLeft: String,
        @ForAll("paddings") padRight: String,
    ) {
        val default = catalog.firstOrNull { it.kind == Kind.DEFAULT && it.position == position }
            ?: return // this try's catalog holds no seeded default at that position

        val spec = DefaultCategories.ALL[position]
        val collidingLanguageName = spec.nameFor(language)
        val otherLanguageName =
            spec.nameFor(if (language == AppLanguage.ENGLISH) AppLanguage.INDONESIAN else AppLanguage.ENGLISH)
        val proposed = "$padLeft$collidingLanguageName$padRight"

        // The localized name of the seeded default blocks the proposal.
        assertFalse(
            accepted(catalog, null, language, uncategorizedName, proposed),
            "The seeded default's Displayed Name ('$collidingLanguageName') must block the " +
                "same-name proposal in language=$language",
        )

        // The other language's table name matches no Displayed Name of this
        // default in the current language, but it *is* the default's stored
        // row name content family, so a stored-name check would over-reject.
        // Freshness is asserted only when it truly holds for every row.
        val displayedNames = catalog
            .map { expectedDisplayName(it, language, uncategorizedName).trim().lowercase() }
            .toSet()
        if (otherLanguageName.trim().lowercase() !in displayedNames) {
            assertTrue(
                accepted(catalog, null, language, uncategorizedName, otherLanguageName),
                "The other language's table name ('$otherLanguageName') must be accepted when " +
                    "no row displays it in language=$language",
            )
        }
    }

    // ── Edge-case @Example tests ──────────────────────────────────────────────

    /** A catalog holding the reserved row plus every seeded default row. */
    private fun seededCatalog(): List<Category> =
        listOf(
            Category(
                id = Category.UNCATEGORIZED_ID,
                name = "reserved",
                colorSwatch = 0,
                iconKey = CategoryIconKeys.UNCATEGORIZED,
            ),
        ) + DefaultCategories.ALL.mapIndexed { index, spec ->
            Category(
                id = 2L + index,
                name = spec.nameId,
                colorSwatch = spec.swatchIndex,
                iconKey = spec.iconKey,
                defaultKey = spec.key,
                nameUserOwned = false,
            )
        }

    private fun seededCatalogGens(): List<GenCategory> =
        seededCatalog().mapIndexed { index, category ->
            if (index == 0) {
                GenCategory(category, Kind.UNCATEGORIZED, null)
            } else {
                GenCategory(category, Kind.DEFAULT, index - 1)
            }
        }

    @Example
    fun creatingTheLocalizedDefaultDisplayedNameIsRejectedInBothLanguages() {
        val catalog = seededCatalog()

        // English displays the Belajar default as "Study".
        assertFalse(
            CategoryNaming.isAcceptableSubmittedName(
                "study", null, catalog, AppLanguage.ENGLISH, "Uncategorized",
            ),
            "'study' must collide with the Belajar default's English Displayed Name",
        )
        assertFalse(
            CategoryNaming.isAcceptableSubmittedName(
                " STUDY ", null, catalog, AppLanguage.ENGLISH, "Uncategorized",
            ),
            "A padded case variant must still collide ignoring case",
        )
        // Indonesian displays the same row as "Belajar".
        assertFalse(
            CategoryNaming.isAcceptableSubmittedName(
                "  Belajar", null, catalog, AppLanguage.INDONESIAN, "Tanpa Kategori",
            ),
            "'Belajar' must collide with the Belajar default's Indonesian Displayed Name",
        )
    }

    @Example
    fun theOtherLanguagesStoredDefaultNameIsAcceptedWhenNotDisplayed() {
        val catalog = seededCatalog()

        // The Sejarah default stores the Indonesian table name but displays
        // "History" in English, so proposing "Sejarah" in English must be
        // accepted: the duplicate check runs on Displayed Names, not stored names.
        assertTrue(
            CategoryNaming.isAcceptableSubmittedName(
                " Sejarah ", null, catalog, AppLanguage.ENGLISH, "Uncategorized",
            ),
            "A stored-name comparison would wrongly reject 'Sejarah' in English",
        )
        // And the mirror image: "History" is fine in Indonesian.
        assertTrue(
            CategoryNaming.isAcceptableSubmittedName(
                "history", null, catalog, AppLanguage.INDONESIAN, "Tanpa Kategori",
            ),
            "A stored-name comparison would wrongly reject 'history' in Indonesian",
        )
    }

    @Example
    fun theLocalizedReservedUncategorizedNameIsRejected() {
        val catalog = seededCatalog()

        assertFalse(
            CategoryNaming.isAcceptableSubmittedName(
                "uncategorized", null, catalog, AppLanguage.ENGLISH, "Uncategorized",
            ),
            "The reserved Uncategorized Displayed Name must block duplicates in English",
        )
        assertFalse(
            CategoryNaming.isAcceptableSubmittedName(
                "TANPA KATEGORI", null, catalog, AppLanguage.INDONESIAN, "Tanpa Kategori",
            ),
            "The reserved Uncategorized Displayed Name must block duplicates in Indonesian",
        )
    }

    @Example
    fun aUserOwnedNameCollidingWithAnyDisplayedNameIsRejected() {
        // The Keuangan default displays "Finance" in English and "Keuangan" in
        // Indonesian until renamed; a proposal equal to either blocks.
        val catalog = seededCatalog()

        assertFalse(
            CategoryNaming.isAcceptableSubmittedName(
                "FINANCE", null, catalog, AppLanguage.ENGLISH, "Uncategorized",
            ),
        )
        assertFalse(
            CategoryNaming.isAcceptableSubmittedName(
                " Keuangan ", null, catalog, AppLanguage.INDONESIAN, "Tanpa Kategori",
            ),
        )
    }

    @Example
    fun renamingARowToItsOwnDisplayedNameVariantIsAccepted() {
        val gens = seededCatalogGens()
        val catalog = gens.map { it.category }
        val belajar = gens.first { it.kind == Kind.DEFAULT && it.position == 0 }

        // Renaming the Belajar default to a padded case variant of its own
        // Displayed Name must be accepted: the edited row is excluded.
        assertTrue(
            CategoryNaming.isAcceptableSubmittedName(
                " sTuDy ", belajar.category, catalog, AppLanguage.ENGLISH, "Uncategorized",
            ),
            "The edited row's own Displayed Name must not block its rename",
        )
    }

    @Example
    fun renamingARowToAnotherRowsDisplayedNameIsRejected() {
        val gens = seededCatalogGens()
        val catalog = gens.map { it.category }
        val belajar = gens.first { it.kind == Kind.DEFAULT && it.position == 0 }
        val sainsSpec = DefaultCategories.ALL.first { it.key == DefaultCategories.SAINS }

        assertEquals(
            "Science",
            sainsSpec.nameFor(AppLanguage.ENGLISH),
            "The Sains default must display 'Science' in English",
        )
        assertFalse(
            CategoryNaming.isAcceptableSubmittedName(
                "Science", belajar.category, catalog, AppLanguage.ENGLISH, "Uncategorized",
            ),
            "Renaming Belajar to the Sains default's English Displayed Name must be rejected",
        )
    }

    @Example
    fun aFreshNameIsAcceptedInBothLanguages() {
        val catalog = seededCatalog()

        assertTrue(
            CategoryNaming.isAcceptableSubmittedName(
                "Skripsi 2025", null, catalog, AppLanguage.ENGLISH, "Uncategorized",
            ),
        )
        assertTrue(
            CategoryNaming.isAcceptableSubmittedName(
                " Skripsi 2025 ", null, catalog, AppLanguage.INDONESIAN, "Tanpa Kategori",
            ),
        )
    }

    @Example
    fun blankAndWhitespaceOnlyProposalsAreRejected() {
        val catalog = seededCatalog()

        for (proposal in listOf("", "   ", "\t\n")) {
            assertFalse(
                CategoryNaming.isAcceptableSubmittedName(
                    proposal, null, catalog, AppLanguage.ENGLISH, "Uncategorized",
                ),
                "A blank proposal ('$proposal') must be rejected against a catalog",
            )
            assertFalse(
                CategoryNaming.isAcceptableSubmittedName(
                    proposal, null, emptyList(), AppLanguage.ENGLISH, "Uncategorized",
                ),
                "A blank proposal ('$proposal') must be rejected even against an empty catalog",
            )
        }
    }

    @Example
    fun anEmptyCatalogAcceptsAnyNonBlankProposal() {
        val gens = seededCatalogGens()

        assertTrue(
            CategoryNaming.isAcceptableSubmittedName(
                "Belajar", null, emptyList(), AppLanguage.ENGLISH, "Uncategorized",
            ),
            "With no categories at all, any non-blank proposal must be accepted",
        )
        // Renaming the only row of a single-row catalog never blocks itself.
        val only = listOf(gens[1]) // one seeded default, no reserved row
        assertTrue(
            CategoryNaming.isAcceptableSubmittedName(
                only[0].category.name, only[0].category, only.map { it.category },
                AppLanguage.ENGLISH, "Uncategorized",
            ),
            "A single-row catalog must accept that row's own stored name back",
        )
    }
}
