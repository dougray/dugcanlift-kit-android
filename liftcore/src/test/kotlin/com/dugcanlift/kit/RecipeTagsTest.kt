package com.dugcanlift.kit

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The tag rules. Mirrors `RecipeTagsTests` in the iOS kit and `cook/web/tags.test.mjs` by name. */
class RecipeTagsTest {

    @Test
    fun normalizeDropsBlankAndTrims() {
        assertEquals(listOf("dinner", "meal prep"), RecipeTags.normalize(listOf("  dinner\n", " ", "Dinner", "meal prep")))
    }

    @Test
    fun trimIsTheParsersWhitespace() {
        assertEquals(listOf("quick", "\u001Cx"), RecipeTags.normalize(listOf("\uFEFFquick\u3000", "\u001Cx")))
    }

    @Test
    fun normalizeNeverCuts() {
        val long = "a".repeat(RecipeTags.EDITOR_MAX_LENGTH + 20)
        assertEquals(listOf(long), RecipeTags.normalize(listOf(long)))
        assertEquals(40, RecipeTags.EDITOR_MAX_LENGTH)
    }

    @Test
    fun restoreUnionsIgnoringCase() {
        assertEquals(listOf("Dinner", "meal prep"), RecipeTags.union(local = listOf("Dinner"), incoming = listOf("dinner", "meal prep")))
        assertEquals(listOf("quick"), RecipeTags.union(local = emptyList(), incoming = listOf("quick")))
        assertEquals(listOf("quick"), RecipeTags.union(local = listOf("quick"), incoming = emptyList()))
    }

    @Test
    fun lenientDropsNonStrings() {
        assertEquals(listOf("a", "b"), RecipeTags.lenient(JSONArray("""["a", 3, null, "b", {"x":1}]""")))
        assertEquals(listOf("a", "b"), RecipeTags.lenient(listOf("a", 3, null, "b")))
        assertEquals(emptyList<String>(), RecipeTags.lenient("a"))
        assertEquals(emptyList<String>(), RecipeTags.lenient(null))
        assertEquals(emptyList<String>(), RecipeTags.lenient(JSONObject.NULL))
        assertEquals(emptyList<String>(), RecipeTags.lenient(JSONObject("""{"tags":"a"}""")))
        assertEquals(listOf("Dinner"), RecipeTags.lenient(JSONArray("""[" Dinner ", "dinner", ""]""")))
    }

    @Test
    fun chipsMostUsedFirst() {
        assertEquals(listOf("dinner", "quick"), RecipeTags.chips(listOf(listOf("dinner"), listOf("Dinner", "quick"), listOf("dinner"))))
    }

    @Test
    fun chipSpellingTiesByCodePoint() {
        assertEquals(listOf("Dinner"), RecipeTags.chips(listOf(listOf("Dinner"), listOf("dinner"))))
        // Count ties between tags go the same way.
        assertEquals(listOf("Zest", "apple", "pear"), RecipeTags.chips(listOf(listOf("pear", "apple", "Zest"))))
    }

    @Test
    fun aRecipeCountsOnceForATag() {
        assertEquals(listOf("b", "a"), RecipeTags.chips(listOf(listOf("a", "A"), listOf("b"), listOf("b"))))
    }

    @Test
    fun codePointOrderIsNotUtf16Order() {
        // U+FF41 sorts before U+1F600 by code point, after it by UTF-16 unit.
        assertTrue(RecipeTags.compareCodePoints("ａ", "😀") < 0)
        assertTrue(RecipeTags.compareCodePoints("ab", "a") > 0)
        assertEquals(0, RecipeTags.compareCodePoints("x", "x"))
    }

    @Test
    fun matchesIgnoresCaseAndAllMatchesEverything() {
        assertTrue(RecipeTags.matches(listOf("Dinner"), "dinner"))
        assertFalse(RecipeTags.matches(listOf("Dinner"), "quick"))
        assertTrue(RecipeTags.matches(emptyList(), null))
    }

    @Test
    fun aVanishedTagFallsBackToAll() {
        assertNull(RecipeTags.selection(after = "quick", chips = listOf("dinner")))
        assertEquals("dinner", RecipeTags.selection(after = "Dinner", chips = listOf("dinner")))
        assertNull(RecipeTags.selection(after = null, chips = listOf("dinner")))
    }

    @Test
    fun suggestionsSkipTagsAlreadyOnTheRecipe() {
        val chips = listOf("dinner", "Meal prep", "dessert", "quick")
        assertEquals(listOf("dessert"), RecipeTags.suggestions("DE", existing = listOf("Dinner"), chips = chips))
        assertEquals(listOf("Meal prep", "dessert", "quick"), RecipeTags.suggestions(" ", existing = listOf("dinner"), chips = chips))
    }
}
