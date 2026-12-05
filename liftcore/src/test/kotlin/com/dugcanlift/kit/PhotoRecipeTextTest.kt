package com.dugcanlift.kit

import org.junit.Assert.assertEquals
import org.junit.Test

/** The join rule. Mirrors `PhotoRecipeTextTests` in the iOS kit by name. */
class PhotoRecipeTextTest {

    @Test
    fun linesAreTrimmedAndBlocksSeparatedByABlankLine() {
        assertEquals("2 eggs\n\nMix well", PhotoRecipeText.join(listOf(listOf(listOf("  2 eggs ", ""), listOf("Mix well")))))
    }

    @Test
    fun picturesJoinInOrder() {
        val first = listOf(listOf("Pancakes", "Serves 4"))
        val second = listOf(listOf("1 cup flour"), listOf("Whisk."))
        assertEquals("Pancakes\nServes 4\n\n1 cup flour\n\nWhisk.", PhotoRecipeText.join(listOf(first, second)))
    }

    @Test
    fun onlyAllEmptyIsAFailure() {
        assertEquals("Serves 4", PhotoRecipeText.join(listOf(listOf(listOf(" ")), listOf(listOf("Serves 4")))))
        assertEquals("", PhotoRecipeText.join(listOf(listOf(listOf("")), emptyList())))
        assertEquals(4, PhotoRecipeText.MAX_PICTURES)
    }

    @Test
    fun aTallScreenshotIsReadInStrips() {
        assertEquals(listOf(listOf("a", "b", "c")),
            PhotoRecipeText.joinStrips(listOf(listOf(listOf("a", "b")), listOf(listOf("b", "c")))))
        assertEquals(listOf(listOf("a"), listOf("c")),
            PhotoRecipeText.joinStrips(listOf(listOf(listOf("a")), listOf(listOf("c")))))
        // The seam joins the last block of one strip to the first of the next; the rest follow.
        assertEquals(listOf(listOf("x"), listOf("a", "b", "c"), listOf("d")),
            PhotoRecipeText.joinStrips(listOf(listOf(listOf("x"), listOf("a", "b ")), listOf(listOf(" b", "c"), listOf("d")))))
        assertEquals(listOf(listOf("a")), PhotoRecipeText.joinStrips(listOf(listOf(listOf("a")), listOf(listOf(" ")))))
    }

    @Test
    fun wordAccuracy() {
        val ten = "one two three four five six seven eight nine ten"
        assertEquals(1.0, PhotoRecipeText.wordAccuracy(ten, ten), 1e-9)
        assertEquals(0.9, PhotoRecipeText.wordAccuracy(ten, ten.replace("six", "sax")), 1e-9)
        assertEquals(1.0, PhotoRecipeText.wordAccuracy("Two Eggs", "two\neggs"), 1e-9)
        assertEquals(0.0, PhotoRecipeText.wordAccuracy("a", "x y z w"), 1e-9)
        assertEquals(1.0, PhotoRecipeText.wordAccuracy("", " "), 1e-9)
    }
}
