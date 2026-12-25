package com.tangtingtung.readmate

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Validates: Requirements 22.1, 22.2, 22.3
 *
 * `summary_reading` is the Home Header summary label (EN "Reading", ID "Dibaca").
 * `status_reading`  is the Read Status label used everywhere else
 *                   (EN "Reading", ID "Sedang dibaca") and must not change.
 */
class SummaryReadingStringTest {

    private fun stringValues(path: String): Map<String, String> {
        val file = File(path)
        assertTrue(file.exists(), "String resource file not found: ${file.absolutePath}")
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val result = mutableMapOf<String, String>()
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as Element
            result[element.getAttribute("name")] = element.textContent
        }
        return result
    }

    @Test
    fun `summary_reading is Reading in English`() {
        val en = stringValues("src/main/res/values/strings.xml")
        assertNotNull(en["summary_reading"], "summary_reading key missing from EN strings")
        assertEquals("Reading", en["summary_reading"],
            "EN summary_reading should be \"Reading\" (the Home Header summary label)")
    }

    @Test
    fun `summary_reading is Dibaca in Indonesian`() {
        val id = stringValues("src/main/res/values-in/strings.xml")
        assertNotNull(id["summary_reading"], "summary_reading key missing from ID strings")
        assertEquals("Dibaca", id["summary_reading"],
            "ID summary_reading should be \"Dibaca\" (the Home Header summary label)")
    }

    @Test
    fun `status_reading is Reading in English`() {
        val en = stringValues("src/main/res/values/strings.xml")
        assertNotNull(en["status_reading"], "status_reading key missing from EN strings")
        assertEquals("Reading", en["status_reading"],
            "EN status_reading should stay \"Reading\" (Read Status label)")
    }

    @Test
    fun `status_reading is Sedang dibaca in Indonesian`() {
        val id = stringValues("src/main/res/values-in/strings.xml")
        assertNotNull(id["status_reading"], "status_reading key missing from ID strings")
        assertEquals("Sedang dibaca", id["status_reading"],
            "ID status_reading should stay \"Sedang dibaca\" (Read Status label)")
    }
}
