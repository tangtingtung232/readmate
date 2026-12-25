package com.tangtingtung.readmate.domain

/**
 * Pure planning of the Default Seed (Requirement 21).
 *
 * The plan is consumed by the data layer on exactly two paths: the Room
 * `onCreate` callback for fresh installs and `MIGRATION_1_2` for version 1.0
 * upgrades. Wiring those paths is task 25.7; this file only computes rows.
 *
 * Requirements: 21.1, 21.2, 21.3, 21.5, 21.6
 */
object DefaultCategorySeed {

    /** One category row to insert during the Default Seed. */
    data class SeedRow(
        val name: String,
        val colorSwatch: Int,
        val iconKey: String,
        val defaultKey: String,
    )

    /**
     * Returns the Default Categories in canonical order, skipping every default
     * whose English or Indonesian name equals an existing category name ignoring
     * case (and after trimming), so existing user categories are never duplicated
     * or touched (Requirement 21.6).
     *
     * Each returned row stores the Indonesian name, its canonical icon key, its
     * curated swatch index (position in the full 18-entry list mod 8), and its
     * distinct stable default key.
     */
    fun plan(existingNames: Collection<String>): List<SeedRow> {
        val existing = existingNames.map { it.trim().lowercase() }.toHashSet()
        return DefaultCategories.ALL
            .asSequence()
            .filter { spec ->
                spec.nameEn.trim().lowercase() !in existing &&
                    spec.nameId.trim().lowercase() !in existing
            }
            .map { spec ->
                SeedRow(
                    name = spec.nameId,
                    colorSwatch = spec.swatchIndex,
                    iconKey = spec.iconKey,
                    defaultKey = spec.key,
                )
            }
            .toList()
    }
}
