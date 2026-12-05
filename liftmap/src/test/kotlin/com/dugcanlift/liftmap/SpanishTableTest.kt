package com.dugcanlift.liftmap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The Spanish table has an entry for every English one and nothing else, and
 * says at the top that it is not reviewed yet. Read off disk, so it needs no
 * Android runtime; lint's MissingTranslation catches the same gap at build time.
 */
class SpanishTableTest {
    private fun names(path: String): Set<String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(path))
        val root = doc.documentElement
        val out = mutableSetOf<String>()
        for (tag in listOf("string", "plurals")) {
            val nodes = root.getElementsByTagName(tag)
            for (i in 0 until nodes.length) {
                val e = nodes.item(i) as Element
                if (e.getAttribute("translatable") != "false") out += "$tag/${e.getAttribute("name")}"
            }
        }
        return out
    }

    @Test fun everyEnglishEntryHasASpanishOne() {
        val english = names("src/main/res/values/strings.xml")
        val spanish = names("src/main/res/values-es/strings.xml")
        assertTrue("expected the Maps strings, found ${english.size}", english.size >= 20)
        assertEquals("missing in values-es", emptySet<String>(), english - spanish)
        assertEquals("in values-es and not in values", emptySet<String>(), spanish - english)
    }

    @Test fun theSpanishTableSaysItIsNotReviewed() {
        val text = File("src/main/res/values-es/strings.xml").readText()
        assertTrue(text.contains("First-pass Spanish, needs review by LIFT's testers (2026-12-05)"))
    }
}
