package com.tangtingtung.readmate.domain

import com.tangtingtung.readmate.domain.model.CardImage
import com.tangtingtung.readmate.domain.model.FileType

/**
 * Resolves the display image for a File Entry card using a strict precedence rule.
 *
 * Precedence (first match wins):
 * 1. If [broken] is true → [CardImage.Backup] (broken link, show fallback regardless of paths)
 * 2. If [customPath] is non-null → [CardImage.Custom]
 * 3. If [originalPath] is non-null → [CardImage.Original]
 * 4. Otherwise → [CardImage.Backup]
 *
 * Never returns null.
 *
 * Requirements: 9.2, 11.2, 11.5, 11.6
 */
object ImageResolver {

    /**
     * Resolves the card image for a File Entry.
     *
     * @param customPath  Internal path of the user-chosen category custom cover, or null.
     * @param originalPath Internal path of the generated original thumbnail, or null.
     * @param type        The file type, used to select the correct backup thumbnail.
     * @param broken      True when the entry's URI is no longer readable.
     * @return A non-null [CardImage] following the Custom → Original → Backup precedence,
     *         with [CardImage.Backup] forced when [broken] is true.
     */
    fun resolve(
        customPath: String?,
        originalPath: String?,
        type: FileType,
        broken: Boolean,
    ): CardImage {
        if (broken) return CardImage.Backup(type)
        if (customPath != null) return CardImage.Custom(customPath)
        if (originalPath != null) return CardImage.Original(originalPath)
        return CardImage.Backup(type)
    }
}
