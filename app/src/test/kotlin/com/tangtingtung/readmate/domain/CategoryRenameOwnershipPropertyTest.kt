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

/**
 * Property-based tests for the rename-ownership transition of
 * [CategoryNaming.applyEdit].
 *
 * Covers Design Property 25:
 *   For all Default Categories, languages, and accepted submitted names,
 *   `CategoryNaming.applyEdit` stores the trimmed submitted name with
 *   `nameUserOwned = true` when it differs from the current Displayed Name.
 *   When it equals the Displayed Name, the stored name and `nameUserOwned`
 *   stay unchanged while the color and icon update.
 *
 * **Validates: Requirements 21.10, 21.12**
 * - Req 21.10: WHEN the user saves a rename of a Default Category with a
 *   trimmed name that differs from its Displayed Name, THE app SHALL store
 *   the submitted name as a User-owned Name (nameUserOwned = true), and the
 *   User-owned Name then displays unchanged in every language (Req 21.11
 *   follow-through).
 * - Req 21.12: WHEN the user saves an edit of a Default Category that changes
 *   only its icon or color (including a padded re-entry of the same name),
 *   THE app SHALL keep its name and its User-owned Name state unchanged.
 */
class CategoryRenameOwnershipPropertyTest {

    // -- Model of one generated category row ------------------------------------

    /** The rename-ownership rule a generated row exercises. */
    enum class Kind { UNCATEGORIZED, USER, DEFAULT, DEFAULT_OWNED, CORRUPT_KEY }

    /** One generated category plus the rule its Displayed Name must follow. */
    data class GenCategory(
        val category: Category,
        val kind: Kind,
        val position: Int?, // canonical position for DEFAULT kinds, else null
    )

    // -- Arbitrary providers ----------------------------------------------------

    /** Both selectable app languages. */
    @Provide
    fun languages(): Arbitrary<AppLanguage> =
        Arbitraries.of(AppLanguage.ENGLISH, AppLanguage.INDONESIAN)

    /**
     * Realistic localized reserved Uncategorized names: the canonical EN and
     * ID constants, plus arbitrary generated names that are non-blank and carry
     * no leading or trailing whitespace. A reserved name must never be blank or
     * whitespace-padded, otherwise a padded Displayed-Name re-entry would trim
     * to a different string and count as a real rename.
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

    /**
     * Arbitrary stored names for user rows and renamed defaults: non-blank
     * with no leading or trailing whitespace (trim-stable), mirroring how real
     * stored names are trimmed on save. Interior spaces may stay. A padded
     * stored name would make a padded Displayed-Name re-entry trim to a
     * different string and count as a real rename.
     */
    @Provide
    fun storedNames(): Arbitrary<String> =
        Arbitraries.strings()
            .withCharRange(' ', '~')
            .ofMinLength(1)
            .ofMaxLength(24)
            .map { name -> name.trim() }
            .filter { name -> name.isNotBlank() }

    /** Curated swatch indices. */
    @Provide
    fun swatches(): Arbitrary<Int> = Arbitraries.integers().between(0, 7)

    /** The 18 picker icon keys; the reserved neutral icon is never submitted. */
    @Provide
    fun iconKeys(): Arbitrary<String> = Arbitraries.of(CategoryIconKeys.ALL)

    /** Case toggles for Displayed-Name variants that still count as renames. */
    @Provide
    fun upperToggles(): Arbitrary<Boolean> = Arbitraries.of(true, false)

    /** Whitespace padding of length 0 to 4 for submitted names. */
    @Provide
    fun paddings(): Arbitrary<String> =
        Arbitraries.strings().withChars(' ', '\t', '\n', '\r')
            .ofMinLength(0)
            .ofMaxLength(4)

    /** Submitted names wrapped in arbitrary leading and trailing whitespace. */
    @Provide
    fun paddedSubmittedNames(): Arbitrary<String> =
        combine(paddings(), paddings(), storedNames()) { left, right, name ->
            left + name + right
        }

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
     * One generated category row of every rename-ownership kind: the reserved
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

    /** A seeded, unrenamed Default Category row for canonical [position]. */
    private fun seededDefaultRow(position: Int): Category {
        val spec = DefaultCategories.ALL[position]
        return Category(
            id = 40L + position,
            name = spec.nameId,
            colorSwatch = spec.swatchIndex,
            iconKey = spec.iconKey,
            defaultKey = spec.key,
            nameUserOwned = false,
        )
    }

    // -- Property 25A: the edit rule itself -------------------------------------

    /**
     * Property 25A - For every category row (reserved, user-created, seeded
     * default, renamed default, or corrupt default key), language, reserved
     * name, padded submitted name, swatch, and icon key,
     * `CategoryNaming.applyEdit` trims the submitted name before comparing,
     * stores it with `nameUserOwned = true` exactly when it differs from the
     * current Displayed Name (keeping the previous ownership otherwise), keeps
     * the stored name unchanged when it does not differ, always updates the
     * color and icon, and never touches id, default key, or cover path.
     *
     * **Validates: Requirements 21.10, 21.12**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun applyEditFollowsTheRenameOwnershipRule(
        @ForAll("genCategories") gen: GenCategory,
        @ForAll("languages") language: AppLanguage,
        @ForAll("uncategorizedNames") uncategorizedName: String,
        @ForAll("paddedSubmittedNames") submitted: String,
        @ForAll("swatches") swatch: Int,
        @ForAll("iconKeys") iconKey: String,
    ) {
        val original = gen.category
        val trimmed = submitted.trim()
        val displayed = CategoryNaming.displayName(original, language, uncategorizedName)
        val edited = CategoryNaming.applyEdit(
            original, submitted, swatch, iconKey, language, uncategorizedName,
        )

        val differs = trimmed != displayed
        assertEquals(
            if (differs) trimmed else original.name,
            edited.name,
            "The stored name must become the trimmed submitted name only on a real rename " +
                "(kind=${gen.kind}, trimmed='$trimmed', displayed='$displayed')",
        )
        assertEquals(
            if (differs) true else original.nameUserOwned,
            edited.nameUserOwned,
            "Ownership must be set exactly when the trimmed name differs from the Displayed Name",
        )
        assertEquals(swatch, edited.colorSwatch, "The color swatch must always update")
        assertEquals(iconKey, edited.iconKey, "The icon key must always update")
        assertEquals(original.id, edited.id, "The row id must never change")
        assertEquals(original.defaultKey, edited.defaultKey, "The default key must never change")
        assertEquals(
            original.customCoverPath,
            edited.customCoverPath,
            "The cover path must never change on a rename",
        )
    }

    // -- Property 25B: padded Displayed-Name re-entry keeps name and ownership --

    /**
     * Property 25B - For every category row, language, reserved name, and new
     * swatch and icon, submitting the current Displayed Name wrapped in
     * arbitrary whitespace (an icon or color change, or a cosmetic re-entry of
     * the same name) keeps the stored name and the `nameUserOwned` state
     * unchanged while the color and icon still update, and the Displayed Name
     * of the edited row is unchanged.
     *
     * **Validates: Requirement 21.12**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun displayedNameReEntryKeepsStoredNameAndOwnership(
        @ForAll("genCategories") gen: GenCategory,
        @ForAll("languages") language: AppLanguage,
        @ForAll("uncategorizedNames") uncategorizedName: String,
        @ForAll("paddings") padLeft: String,
        @ForAll("paddings") padRight: String,
        @ForAll("swatches") swatch: Int,
        @ForAll("iconKeys") iconKey: String,
    ) {
        val original = gen.category
        val displayed = CategoryNaming.displayName(original, language, uncategorizedName)
        val edited = CategoryNaming.applyEdit(
            original, padLeft + displayed + padRight, swatch, iconKey, language, uncategorizedName,
        )

        assertEquals(
            original.name,
            edited.name,
            "A padded re-entry of the Displayed Name must keep the stored name unchanged " +
                "(kind=${gen.kind})",
        )
        assertEquals(
            original.nameUserOwned,
            edited.nameUserOwned,
            "A padded re-entry of the Displayed Name must keep the ownership state unchanged",
        )
        assertEquals(swatch, edited.colorSwatch, "The color swatch must still update")
        assertEquals(iconKey, edited.iconKey, "The icon key must still update")
        assertEquals(
            displayed,
            CategoryNaming.displayName(edited, language, uncategorizedName),
            "The Displayed Name must survive an icon or color change unchanged",
        )
    }

    // -- Property 25C: a differing rename of an unrenamed default ----------------

    /**
     * Property 25C - For every canonical default position, language, reserved
     * name, padded submitted name, swatch, and icon, saving a rename of an
     * unrenamed Default Category whose trimmed submitted name differs from its
     * Displayed Name stores that trimmed name with `nameUserOwned = true`,
     * keeps the default key, and makes the Displayed Name equal the stored
     * User-owned Name in both languages. Before the rename, the same row
     * displays its localized table name in each language.
     *
     * **Validates: Requirements 21.10, 21.9, 21.11**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun differingRenameOfADefaultBecomesUserOwnedAndStableAcrossLanguages(
        @ForAll("positions") position: Int,
        @ForAll("languages") language: AppLanguage,
        @ForAll("uncategorizedNames") uncategorizedName: String,
        @ForAll("paddedSubmittedNames") submitted: String,
        @ForAll("swatches") swatch: Int,
        @ForAll("iconKeys") iconKey: String,
    ) {
        val spec = DefaultCategories.ALL[position]
        val original = seededDefaultRow(position)
        val displayed = CategoryNaming.displayName(original, language, uncategorizedName)

        // Before the rename: an unrenamed default localizes per language.
        assertEquals(
            spec.nameFor(AppLanguage.ENGLISH),
            CategoryNaming.displayName(original, AppLanguage.ENGLISH, uncategorizedName),
            "Before the rename the default must display its English table name",
        )
        assertEquals(
            spec.nameFor(AppLanguage.INDONESIAN),
            CategoryNaming.displayName(original, AppLanguage.INDONESIAN, uncategorizedName),
            "Before the rename the default must display its Indonesian table name",
        )
        assertEquals(
            spec.nameFor(language),
            displayed,
            "The pre-rename Displayed Name must be the localized table name",
        )

        var renamed = submitted.trim()
        if (renamed == displayed) renamed = "X$renamed" // force a differing accepted name
        val edited = CategoryNaming.applyEdit(
            original, " $renamed ", swatch, iconKey, language, uncategorizedName,
        )

        assertEquals(renamed, edited.name, "The trimmed differing name must be stored")
        assertEquals(true, edited.nameUserOwned, "The differing rename must be User-owned")
        assertEquals(spec.key, edited.defaultKey, "The default key must survive the rename")
        // Follow-through: the User-owned Name displays unchanged in every language.
        assertEquals(
            renamed,
            CategoryNaming.displayName(edited, AppLanguage.ENGLISH, uncategorizedName),
            "The User-owned Name must display unchanged in English",
        )
        assertEquals(
            renamed,
            CategoryNaming.displayName(edited, AppLanguage.INDONESIAN, uncategorizedName),
            "The User-owned Name must display unchanged in Indonesian",
        )
    }

    // -- Property 25D: a case variant of the Displayed Name is a real rename ----

    /**
     * Property 25D - For every canonical default position, language, and case
     * toggle, submitting the upper- or lower-case variant of the current
     * Displayed Name (which differs from it exactly, though not ignoring case)
     * is a real rename: the variant is stored as a User-owned Name and becomes
     * the Displayed Name in both languages.
     *
     * **Validates: Requirement 21.10**
     */
    @Property(tries = 200, generation = GenerationMode.RANDOMIZED)
    fun caseVariantOfTheDisplayedNameIsARealRename(
        @ForAll("positions") position: Int,
        @ForAll("languages") language: AppLanguage,
        @ForAll("upperToggles") toUpper: Boolean,
        @ForAll("swatches") swatch: Int,
        @ForAll("iconKeys") iconKey: String,
    ) {
        val original = seededDefaultRow(position)
        val displayed = CategoryNaming.displayName(original, language, "Uncategorized")
        val variant = if (toUpper) displayed.uppercase() else displayed.lowercase()
        assertNotEquals(
            displayed,
            variant,
            "Every canonical Displayed Name must have a case variant that differs from it",
        )

        val edited = CategoryNaming.applyEdit(
            original, variant, swatch, iconKey, language, "Uncategorized",
        )
        assertEquals(variant, edited.name, "The case variant must be stored as submitted")
        assertEquals(true, edited.nameUserOwned, "The case variant rename must be User-owned")
        assertEquals(
            variant,
            CategoryNaming.displayName(edited, AppLanguage.ENGLISH, "Uncategorized"),
            "The case variant must display unchanged in English",
        )
        assertEquals(
            variant,
            CategoryNaming.displayName(edited, AppLanguage.INDONESIAN, "Tanpa Kategori"),
            "The case variant must display unchanged in Indonesian",
        )
    }

    // -- Property 25E: user-created rows keep user content through edits --------

    /**
     * Property 25E - For every user-created category row, padded submitted name,
     * language, reserved name, swatch, and icon, `applyEdit` stores the trimmed
     * submitted name as the row's stored name, keeps `defaultKey` null, and the
     * edited row displays that stored name in both languages, so user-created
     * category names are never localized or translated.
     *
     * **Validates: Requirements 21.10, 5.6**
     */
    @Property(tries = 300, generation = GenerationMode.RANDOMIZED)
    fun userCreatedRowsKeepUserContentThroughEdits(
        @ForAll("ordinaryIds") id: Long,
        @ForAll("storedNames") storedName: String,
        @ForAll("paddedSubmittedNames") submitted: String,
        @ForAll("languages") language: AppLanguage,
        @ForAll("uncategorizedNames") uncategorizedName: String,
        @ForAll("swatches") swatch: Int,
        @ForAll("iconKeys") iconKey: String,
    ) {
        val original = Category(id = id, name = storedName, colorSwatch = 3, iconKey = iconKey)
        val trimmed = submitted.trim()
        val edited = CategoryNaming.applyEdit(
            original, submitted, swatch, iconKey, language, uncategorizedName,
        )

        assertEquals(trimmed, edited.name, "A user row must store the trimmed submitted name")
        assertEquals(null, edited.defaultKey, "A user row must never gain a default key")
        assertEquals(
            trimmed,
            CategoryNaming.displayName(edited, AppLanguage.ENGLISH, "Uncategorized"),
            "A user row must display its stored name in English",
        )
        assertEquals(
            trimmed,
            CategoryNaming.displayName(edited, AppLanguage.INDONESIAN, "Tanpa Kategori"),
            "A user row must display its stored name in Indonesian",
        )
    }

    // -- Edge-case @Example tests -------------------------------------------------

    @Example
    fun renamingAnUnrenamedDefaultStoresTheTrimmedNameAsUserOwned() {
        val spec = DefaultCategories.ALL.first { it.key == DefaultCategories.BELAJAR }
        val original = Category(
            id = 4L,
            name = spec.nameId,
            colorSwatch = spec.swatchIndex,
            iconKey = spec.iconKey,
            defaultKey = spec.key,
            nameUserOwned = false,
        )

        val edited = CategoryNaming.applyEdit(
            original, "  Kursus Wajib  ", 5, CategoryIconKeys.SAINS,
            AppLanguage.ENGLISH, "Uncategorized",
        )

        assertEquals("Kursus Wajib", edited.name, "The stored name must be the trimmed submission")
        assertEquals(true, edited.nameUserOwned, "The rename must mark the name User-owned")
        assertEquals(5, edited.colorSwatch, "The color must update")
        assertEquals(CategoryIconKeys.SAINS, edited.iconKey, "The icon must update")
        assertEquals(
            "Kursus Wajib",
            CategoryNaming.displayName(edited, AppLanguage.ENGLISH, "Uncategorized"),
            "The User-owned Name must display in English after the rename",
        )
        assertEquals(
            "Kursus Wajib",
            CategoryNaming.displayName(edited, AppLanguage.INDONESIAN, "Tanpa Kategori"),
            "The User-owned Name must display in Indonesian after the rename",
        )
    }

    @Example
    fun iconOrColorOnlyEditKeepsNameAndOwnershipState() {
        val spec = DefaultCategories.ALL.first { it.key == DefaultCategories.SEJARAH }
        val original = Category(
            id = 21L,
            name = spec.nameId,
            colorSwatch = spec.swatchIndex,
            iconKey = spec.iconKey,
            defaultKey = spec.key,
            nameUserOwned = false,
        )

        // The user re-submits the current Displayed Name (English) and changes
        // only the icon and the color.
        val edited = CategoryNaming.applyEdit(
            original, " History ", 6, CategoryIconKeys.MUSIK,
            AppLanguage.ENGLISH, "Uncategorized",
        )

        assertEquals(spec.nameId, edited.name, "The stored seed name must stay unchanged")
        assertEquals(false, edited.nameUserOwned, "The ownership state must stay unchanged")
        assertEquals(6, edited.colorSwatch)
        assertEquals(CategoryIconKeys.MUSIK, edited.iconKey)
        assertEquals(
            "History",
            CategoryNaming.displayName(edited, AppLanguage.ENGLISH, "Uncategorized"),
            "An unrenamed default must keep localizing after an icon or color change",
        )
        assertEquals(
            "Sejarah",
            CategoryNaming.displayName(edited, AppLanguage.INDONESIAN, "Tanpa Kategori"),
            "An unrenamed default must keep localizing in Indonesian after the edit",
        )
    }

    @Example
    fun paddedReEntryKeepsAUserOwnedNameStable() {
        val spec = DefaultCategories.ALL.first { it.key == DefaultCategories.SEJARAH }
        val original = Category(
            id = 7L,
            name = "Histori Dunia",
            colorSwatch = spec.swatchIndex,
            iconKey = spec.iconKey,
            defaultKey = spec.key,
            nameUserOwned = true,
        )

        val edited = CategoryNaming.applyEdit(
            original, "\tHistori Dunia\n", 2, CategoryIconKeys.TEKNOLOGI,
            AppLanguage.INDONESIAN, "Tanpa Kategori",
        )

        assertEquals("Histori Dunia", edited.name, "The User-owned Name must stay unchanged")
        assertEquals(true, edited.nameUserOwned, "The row must stay User-owned")
        assertEquals(2, edited.colorSwatch)
        assertEquals(CategoryIconKeys.TEKNOLOGI, edited.iconKey)
        assertEquals(
            "Histori Dunia",
            CategoryNaming.displayName(edited, AppLanguage.ENGLISH, "Uncategorized"),
            "A User-owned Name must stay fixed in English",
        )
        assertEquals(
            "Histori Dunia",
            CategoryNaming.displayName(edited, AppLanguage.INDONESIAN, "Tanpa Kategori"),
            "A User-owned Name must stay fixed in Indonesian",
        )
    }

    @Example
    fun submittingTheOtherLocalizedDefaultNameBecomesUserOwned() {
        val spec = DefaultCategories.ALL.first { it.key == DefaultCategories.BELAJAR }
        val original = Category(
            id = 4L,
            name = spec.nameId,
            colorSwatch = spec.swatchIndex,
            iconKey = spec.iconKey,
            defaultKey = spec.key,
            nameUserOwned = false,
        )

        // The language is English, so the Displayed Name is "Study"; submitting
        // the Indonesian table name is a differing rename and becomes stored.
        val edited = CategoryNaming.applyEdit(
            original, " Belajar ", spec.swatchIndex, spec.iconKey,
            AppLanguage.ENGLISH, "Uncategorized",
        )

        assertEquals("Belajar", edited.name)
        assertEquals(true, edited.nameUserOwned)
        assertEquals(
            "Belajar",
            CategoryNaming.displayName(edited, AppLanguage.INDONESIAN, "Tanpa Kategori"),
            "The stored submission must display in Indonesian too, not the table name",
        )
    }

    @Example
    fun userCategoryRenameDisplaysStoredTrimmedNameInBothLanguages() {
        val original = Category(
            id = 9L, name = "Skripsi 2025", colorSwatch = 3, iconKey = CategoryIconKeys.SAINS,
        )

        val edited = CategoryNaming.applyEdit(
            original, "  Laporan Skripsi  ", 0, CategoryIconKeys.MASAKAN,
            AppLanguage.INDONESIAN, "Tanpa Kategori",
        )

        assertEquals("Laporan Skripsi", edited.name)
        assertEquals(null, edited.defaultKey)
        // `nameUserOwned` means the stored name is User-owned, not that the row
        // is a user-created row: any accepted rename whose trimmed name differs
        // from the Displayed Name sets it, for user rows too.
        assertEquals(
            true,
            edited.nameUserOwned,
            "A differing rename of a user-created row stores a User-owned Name",
        )
        assertEquals(
            "Laporan Skripsi",
            CategoryNaming.displayName(edited, AppLanguage.ENGLISH, "Uncategorized"),
        )
        assertEquals(
            "Laporan Skripsi",
            CategoryNaming.displayName(edited, AppLanguage.INDONESIAN, "Tanpa Kategori"),
        )
    }
}

