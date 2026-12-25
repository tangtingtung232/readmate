package com.tangtingtung.readmate.domain

import androidx.annotation.DrawableRes
import com.tangtingtung.readmate.R
import com.tangtingtung.readmate.domain.model.CardImage
import com.tangtingtung.readmate.domain.model.FileType

// ---------------------------------------------------------------------------
// Backup thumbnail drawable mapping
// ---------------------------------------------------------------------------

/**
 * Returns the [R.drawable] resource ID for the built-in backup thumbnail that
 * corresponds to [type].
 *
 * - Every [FileType] value maps to a distinct colored-document drawable.
 * - `null` maps to the generic "other file / empty category" drawable
 *   ([R.drawable.ic_backup_lainnya]).
 *
 * The special empty-category backup ([R.drawable.ic_backup_kategori]) is exposed
 * separately via [backupDrawableForEmptyCategory] because the caller must
 * distinguish "no entries in category" from "unknown file type".
 *
 * Usage:
 * ```kotlin
 * val resId: Int = backupDrawableFor(FileType.PDF)          // R.drawable.ic_backup_pdf
 * val resId: Int = backupDrawableFor(null)                  // R.drawable.ic_backup_lainnya
 * val resId: Int = backupDrawableForEmptyCategory()         // R.drawable.ic_backup_kategori
 * ```
 *
 * Requirements: 11.4
 */
@DrawableRes
fun backupDrawableFor(type: FileType?): Int = when (type) {
    FileType.PDF         -> R.drawable.ic_backup_pdf
    FileType.WORD        -> R.drawable.ic_backup_word
    FileType.EXCEL       -> R.drawable.ic_backup_excel
    FileType.POWERPOINT  -> R.drawable.ic_backup_powerpoint
    FileType.EPUB        -> R.drawable.ic_backup_epub
    FileType.TEXT        -> R.drawable.ic_backup_teks
    FileType.VIDEO       -> R.drawable.ic_backup_video
    FileType.AUDIO       -> R.drawable.ic_backup_audio
    null                 -> R.drawable.ic_backup_lainnya
}

/**
 * Returns the drawable resource ID for the empty-category backup thumbnail
 * ([R.drawable.ic_backup_kategori]).
 *
 * Use this when a [Category] has no entries or none of its entries has a thumbnail,
 * rather than a [FileType]-specific fallback.
 *
 * Requirements: 11.4
 */
@DrawableRes
fun backupDrawableForEmptyCategory(): Int = R.drawable.ic_backup_kategori

/**
 * Convenience extension on [CardImage.Backup] that resolves to the correct
 * [R.drawable] resource ID.
 *
 * Requirements: 11.4
 */
@DrawableRes
fun CardImage.Backup.drawableRes(): Int = backupDrawableFor(type)
