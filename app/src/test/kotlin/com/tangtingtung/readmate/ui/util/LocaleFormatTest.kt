package com.tangtingtung.readmate.ui.util

import com.tangtingtung.readmate.domain.model.AppLanguage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.TimeZone

/**
 * Example tests for language-aware date and file-size formatting (Req 5.5).
 */
class LocaleFormatTest {

    private val en = LocaleFormat.localeFor(AppLanguage.ENGLISH)
    private val id = LocaleFormat.localeFor(AppLanguage.INDONESIAN)
    private val utc = TimeZone.getTimeZone("UTC")

    // 2024-05-15T09:30:00Z
    private val may15 = 1_715_765_400_000L

    @Test
    fun `language maps to its locale`() {
        assertEquals("en", en.language)
        // JDK/Android may report Indonesian as "id" or legacy "in".
        assertTrue(id.language == "id" || id.language == "in")
    }

    @Test
    fun `locale maps back to its language preference`() {
        // Round trip through the applied locale (Req 21.9 Displayed Names).
        assertEquals(AppLanguage.ENGLISH, LocaleFormat.languageFor(en))
        assertEquals(AppLanguage.INDONESIAN, LocaleFormat.languageFor(id))
        // Legacy "in" and unrelated locales resolve deterministically.
        assertEquals(AppLanguage.INDONESIAN, LocaleFormat.languageFor(java.util.Locale("in")))
        assertEquals(AppLanguage.ENGLISH, LocaleFormat.languageFor(java.util.Locale.US))
        assertEquals(AppLanguage.ENGLISH, LocaleFormat.languageFor(java.util.Locale.FRANCE))
    }

    @Test
    fun `file size uses the language decimal separator`() {
        assertEquals("1.5 MB", LocaleFormat.formatFileSize(1_572_864L, en))
        assertEquals("1,5 MB", LocaleFormat.formatFileSize(1_572_864L, id))
        assertEquals("2.5 KB", LocaleFormat.formatFileSize(2_560L, en))
        assertEquals("2,5 KB", LocaleFormat.formatFileSize(2_560L, id))
    }

    @Test
    fun `file size edge cases`() {
        assertEquals("0 B", LocaleFormat.formatFileSize(0L, en))
        assertEquals("1023 B", LocaleFormat.formatFileSize(1_023L, id))
        assertEquals("1 GB", LocaleFormat.formatFileSize(1_073_741_824L, en))
        assertNull(LocaleFormat.formatFileSize(null, en))
        assertNull(LocaleFormat.formatFileSize(-1L, en))
    }

    @Test
    fun `date uses the language month names`() {
        val enText = LocaleFormat.formatDateTime(may15, en, utc)
        val idText = LocaleFormat.formatDateTime(may15, id, utc)
        assertTrue(enText.contains("May") && enText.contains("2024"), enText)
        assertTrue(idText.contains("Mei") && idText.contains("2024"), idText)
    }
}
