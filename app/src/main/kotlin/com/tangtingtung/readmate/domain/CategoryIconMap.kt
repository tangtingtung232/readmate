package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.R

/**
 * Stable string keys for the 18 built-in category icons.
 * Each key matches the drawable resource name (without the extension).
 *
 * Requirements: 8.1, 8.2
 */
object CategoryIconKeys {
    const val BELAJAR = "cat_belajar"
    const val EXCEL = "cat_excel"
    const val PROGRAMMING = "cat_programming"
    const val BAHASA = "cat_bahasa"
    const val AGAMA = "cat_agama"
    const val PEKERJAAN = "cat_pekerjaan"
    const val KEUANGAN = "cat_keuangan"
    const val NOVEL = "cat_novel"
    const val KOMIK = "cat_komik"
    const val VIDEO = "cat_video"
    const val MUSIK = "cat_musik"
    const val KESEHATAN = "cat_kesehatan"
    const val MASAKAN = "cat_masakan"
    const val PERJALANAN = "cat_perjalanan"
    const val KELUARGA = "cat_keluarga"
    const val TEKNOLOGI = "cat_teknologi"
    const val SAINS = "cat_sains"
    const val SEJARAH = "cat_sejarah"

    /** Neutral icon reserved for the Uncategorized row; not offered in the picker. */
    const val UNCATEGORIZED = "cat_uncategorized"

    /** All 18 keys in a stable display order. */
    val ALL: List<String> = listOf(
        BELAJAR, EXCEL, PROGRAMMING, BAHASA, AGAMA, PEKERJAAN,
        KEUANGAN, NOVEL, KOMIK, VIDEO, MUSIK, KESEHATAN,
        MASAKAN, PERJALANAN, KELUARGA, TEKNOLOGI, SAINS, SEJARAH
    )
}

/**
 * Maps each of the 18 built-in category icon keys to its [R.drawable] resource ID.
 *
 * Usage: `CATEGORY_ICON_MAP[CategoryIconKeys.BELAJAR]` returns `R.drawable.cat_belajar`.
 *
 * Requirements: 8.1, 8.2
 */
val CATEGORY_ICON_MAP: Map<String, Int> = mapOf(
    CategoryIconKeys.BELAJAR    to R.drawable.cat_belajar,
    CategoryIconKeys.EXCEL      to R.drawable.cat_excel,
    CategoryIconKeys.PROGRAMMING to R.drawable.cat_programming,
    CategoryIconKeys.BAHASA     to R.drawable.cat_bahasa,
    CategoryIconKeys.AGAMA      to R.drawable.cat_agama,
    CategoryIconKeys.PEKERJAAN  to R.drawable.cat_pekerjaan,
    CategoryIconKeys.KEUANGAN   to R.drawable.cat_keuangan,
    CategoryIconKeys.NOVEL      to R.drawable.cat_novel,
    CategoryIconKeys.KOMIK      to R.drawable.cat_komik,
    CategoryIconKeys.VIDEO      to R.drawable.cat_video,
    CategoryIconKeys.MUSIK      to R.drawable.cat_musik,
    CategoryIconKeys.KESEHATAN  to R.drawable.cat_kesehatan,
    CategoryIconKeys.MASAKAN    to R.drawable.cat_masakan,
    CategoryIconKeys.PERJALANAN to R.drawable.cat_perjalanan,
    CategoryIconKeys.KELUARGA   to R.drawable.cat_keluarga,
    CategoryIconKeys.TEKNOLOGI  to R.drawable.cat_teknologi,
    CategoryIconKeys.SAINS      to R.drawable.cat_sains,
    CategoryIconKeys.SEJARAH    to R.drawable.cat_sejarah,
    CategoryIconKeys.UNCATEGORIZED to R.drawable.cat_uncategorized,
)
