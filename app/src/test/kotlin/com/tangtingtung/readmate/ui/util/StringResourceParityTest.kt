package com.tangtingtung.readmate.ui.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Both locales must define every string and plurals key so all UI text, errors,
 * dialogs, and read-status names exist in English and Bahasa Indonesia (Req 5.4).
 */
class StringResourceParityTest {

    private fun keys(path: String): Set<String> {
        val file = File(path)
        assertTrue(file.exists(), "missing ${file.absolutePath}")
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val result = mutableSetOf<String>()
        for (tag in listOf("string", "plurals", "string-array")) {
            val nodes = doc.getElementsByTagName(tag)
            for (i in 0 until nodes.length) {
                result += "$tag:" + (nodes.item(i) as Element).getAttribute("name")
            }
        }
        return result
    }

    @Test
    fun `english and indonesian define the same keys`() {
        val en = keys("src/main/res/values/strings.xml")
        val id = keys("src/main/res/values-in/strings.xml")
        assertEquals(emptySet<String>(), en - id, "keys missing in values-in")
        assertEquals(emptySet<String>(), id - en, "keys missing in values")
    }

    @Test
    fun `read status names are defined`() {
        val en = keys("src/main/res/values/strings.xml")
        listOf("status_unread", "status_reading", "status_finished", "category_uncategorized")
            .forEach { assertTrue("string:$it" in en, it) }
    }
}
