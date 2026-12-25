package com.tangtingtung.readmate.ui.util

import com.tangtingtung.readmate.domain.model.AppLanguage
import java.text.DateFormat
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Locale mapping and language-aware formatting for dates and file sizes.
 *
 * Pure JVM code (no Android types) so it can be unit tested directly.
 * Only app-provided values are formatted here; user category names and
 * File Entry titles are never passed through any translation (Req 5.6).
 *
 * Requirements: 5.2, 5.5, 5.6
 */
object LocaleFormat {

    /** Indonesian locale; Android resolves both "id" and legacy "in" to `values-in`. */
    val INDONESIAN: Locale = Locale.forLanguageTag("id-ID")
    val ENGLISH: Locale = Locale.forLanguageTag("en-US")

    /** Maps the stored Language Preference to the locale applied in-app. */
    fun localeFor(language: AppLanguage): Locale = when (language) {
        AppLanguage.ENGLISH    -> ENGLISH
        AppLanguage.INDONESIAN -> INDONESIAN
    }

    /**
     * Maps a locale applied in-app back to the stored Language Preference.
     *
     * Indonesian is recognized through both the modern "id" and the legacy "in"
     * language codes; every other locale resolves to English, which is also the
     * fallback used before the first preference emission.
     *
     * Requirement: 21.9
     */
    fun languageFor(locale: Locale): AppLanguage = when (locale.language.lowercase()) {
        "id", "in" -> AppLanguage.INDONESIAN
        else       -> AppLanguage.ENGLISH
    }

    private const val KB = 1_024L
    private const val MB = 1_024L * KB
    private const val GB = 1_024L * MB

    /**
     * Formats [bytes] as a short size string using the decimal separator of
     * [locale]: e.g. "1.5 MB" in English, "1,5 MB" in Indonesian.
     * Returns null when the size is unknown so callers can show a localized
     * placeholder.
     */
    fun formatFileSize(bytes: Long?, locale: Locale): String? {
        if (bytes == null || bytes < 0) return null
        val symbols = DecimalFormatSymbols.getInstance(locale)
        return when {
            bytes >= GB -> "${DecimalFormat("#,##0.##", symbols).format(bytes / GB.toDouble())} GB"
            bytes >= MB -> "${DecimalFormat("#,##0.##", symbols).format(bytes / MB.toDouble())} MB"
            bytes >= KB -> "${DecimalFormat("#,##0.#", symbols).format(bytes / KB.toDouble())} KB"
            else        -> "$bytes B"
        }
    }

    /**
     * Formats an epoch-millis timestamp as a medium date plus short time in
     * [locale] (e.g. "May 15, 2024, 9:30 AM" / "15 Mei 2024 09.30").
     */
    fun formatDateTime(
        epochMillis: Long,
        locale: Locale,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
        format.timeZone = timeZone
        return format.format(Date(epochMillis))
    }
}
