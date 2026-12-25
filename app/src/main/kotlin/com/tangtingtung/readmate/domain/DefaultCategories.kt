package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.AppLanguage

/**
 * One of the 18 built-in Default Categories (Requirement 21.1).
 *
 * Each spec carries:
 *  - a stable [key] used as `Category.defaultKey` in the database,
 *  - the built-in [iconKey] of the same subject (Requirement 21.2),
 *  - the curated [swatchIndex] (zero-based position n in the canonical order,
 *    swatch index n mod 8 — Requirement 21.3),
 *  - the English ([nameEn]) and Indonesian ([nameId]) Displayed Names.
 *
 * The stored row keeps the Indonesian name; the Displayed Name comes from this
 * table until the user renames the category to a User-owned Name.
 *
 * Requirements: 21.1, 21.2, 21.3, 21.9, 21.11
 */
data class DefaultCategorySpec(
    val key: String,
    val iconKey: String,
    val swatchIndex: Int,
    val nameEn: String,
    val nameId: String,
) {
    /** The localized Displayed Name for this default in [language]. */
    fun nameFor(language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH -> nameEn
        AppLanguage.INDONESIAN -> nameId
    }
}

/**
 * The canonical table of the 18 Default Categories, in Requirement 21.1 order.
 *
 * Both the Default Seed (migration and onCreate paths) and the UI Displayed-Name
 * resolution read from this single table, so default names are defined once.
 *
 * Requirements: 21.1, 21.2, 21.3, 21.9
 */
object DefaultCategories {

    const val BELAJAR = "belajar"
    const val EXCEL = "excel"
    const val PROGRAMMING = "programming"
    const val BAHASA = "bahasa"
    const val AGAMA = "agama"
    const val PEKERJAAN = "pekerjaan"
    const val KEUANGAN = "keuangan"
    const val NOVEL = "novel"
    const val KOMIK = "komik"
    const val VIDEO = "video"
    const val MUSIK = "musik"
    const val KESEHATAN = "kesehatan"
    const val MASAKAN = "masakan"
    const val PERJALANAN = "perjalanan"
    const val KELUARGA = "keluarga"
    const val TEKNOLOGI = "teknologi"
    const val SAINS = "sains"
    const val SEJARAH = "sejarah"

    /** The 18 defaults in canonical order (Requirement 21.1). */
    val ALL: List<DefaultCategorySpec> = listOf(
        DefaultCategorySpec(BELAJAR, CategoryIconKeys.BELAJAR, 0, "Study", "Belajar"),
        DefaultCategorySpec(EXCEL, CategoryIconKeys.EXCEL, 1, "Excel", "Excel"),
        DefaultCategorySpec(PROGRAMMING, CategoryIconKeys.PROGRAMMING, 2, "Programming", "Programming"),
        DefaultCategorySpec(BAHASA, CategoryIconKeys.BAHASA, 3, "Languages", "Bahasa"),
        DefaultCategorySpec(AGAMA, CategoryIconKeys.AGAMA, 4, "Religion", "Agama"),
        DefaultCategorySpec(PEKERJAAN, CategoryIconKeys.PEKERJAAN, 5, "Work", "Pekerjaan"),
        DefaultCategorySpec(KEUANGAN, CategoryIconKeys.KEUANGAN, 6, "Finance", "Keuangan"),
        DefaultCategorySpec(NOVEL, CategoryIconKeys.NOVEL, 7, "Novels and Stories", "Novel dan Cerita"),
        DefaultCategorySpec(KOMIK, CategoryIconKeys.KOMIK, 0, "Comics and Manga", "Komik dan Manga"),
        DefaultCategorySpec(VIDEO, CategoryIconKeys.VIDEO, 1, "Video Tutorials", "Video Tutorial"),
        DefaultCategorySpec(MUSIK, CategoryIconKeys.MUSIK, 2, "Music and Audio", "Musik dan Audio"),
        DefaultCategorySpec(KESEHATAN, CategoryIconKeys.KESEHATAN, 3, "Health", "Kesehatan"),
        DefaultCategorySpec(MASAKAN, CategoryIconKeys.MASAKAN, 4, "Cooking", "Masakan"),
        DefaultCategorySpec(PERJALANAN, CategoryIconKeys.PERJALANAN, 5, "Travel", "Perjalanan"),
        DefaultCategorySpec(KELUARGA, CategoryIconKeys.KELUARGA, 6, "Kids and Family", "Anak dan Keluarga"),
        DefaultCategorySpec(TEKNOLOGI, CategoryIconKeys.TEKNOLOGI, 7, "Technology", "Teknologi"),
        DefaultCategorySpec(SAINS, CategoryIconKeys.SAINS, 0, "Science", "Sains"),
        DefaultCategorySpec(SEJARAH, CategoryIconKeys.SEJARAH, 1, "History", "Sejarah"),
    )

    /** Returns the spec whose stable key equals [key], or null for user rows and unknown keys. */
    fun byKey(key: String?): DefaultCategorySpec? =
        if (key == null) null else ALL.firstOrNull { it.key == key }
}
