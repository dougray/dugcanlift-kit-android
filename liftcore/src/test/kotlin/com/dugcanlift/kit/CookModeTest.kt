package com.dugcanlift.kit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cook mode's rules. Mirrors `CookModeTests` in the iOS kit by name. */
class CookModeTest {

    private val three = listOf("Rinse the rice.", "Simmer 20 minutes.", "Rest 5 minutes.")

    @Test
    fun stepLabel() {
        val mode = CookMode(three, 4.0)
        assertEquals("Step 1 of 3", mode.stepLabel)
        assertEquals("Step 2 of 3", mode.next().stepLabel)
        assertEquals("Rinse the rice.", mode.currentStep)
    }

    @Test
    fun nextStopsAtTheLastStep() {
        var mode = CookMode(three, 4.0)
        assertFalse(mode.canGoBack)
        mode = mode.next().next()
        assertEquals(2, mode.index)
        assertFalse(mode.canGoNext)
        assertEquals(mode, mode.next())
        assertEquals("Step 3 of 3", mode.next().stepLabel)
        mode = mode.back().back().back()
        assertEquals(0, mode.index)
    }

    @Test
    fun goToIsClamped() {
        val mode = CookMode(three, 4.0)
        assertEquals(2, mode.goTo(9).index)
        assertEquals(0, mode.goTo(-1).index)
        assertEquals(0, CookMode(emptyList(), 1.0).goTo(3).index)
    }

    @Test
    fun blankStepsAreDropped() {
        val mode = CookMode(listOf("Mix.", "", "  \n", "Bake."), 2.0)
        assertEquals(listOf("Mix.", "Bake."), mode.steps)
        assertEquals("Step 1 of 2", mode.stepLabel)
    }

    @Test
    fun blankIsTheParsersWhitespace() {
        // U+FEFF is whitespace to every parser; U+001C is not, to any of them.
        assertEquals(listOf("\u001C"), CookMode(listOf("\uFEFF\u00A0", "\u001C"), 1.0).steps)
    }

    @Test
    fun aFractionalRecipeStartsAtOneServing() {
        val mode = CookMode(three, 0.5)
        assertEquals(1.0, mode.servings, 0.0)
        assertEquals(2.0, mode.factor, 0.0)
    }

    @Test
    fun aLineWithNoQuantityIsItsRawText() {
        val line = IngredientLine(rawText = "Parsley to serve", item = "parsley", qty = null)
        assertEquals(listOf("Parsley to serve"), CookMode(three, 1.0).ingredientLines(listOf(line)))
    }

    @Test
    fun noStepsSaysSo() {
        val mode = CookMode(listOf(" "), 2.0)
        assertFalse(mode.hasSteps)
        assertNull(mode.currentStep)
        assertFalse(mode.canGoNext)
        assertEquals("This recipe has no steps yet.", CookMode.NO_STEPS)
    }

    @Test
    fun zeroServingsRecipeScalesAsOne() {
        for (servings in listOf(0.0, -2.0, Double.NaN, null)) {
            val mode = CookMode(three, servings)
            assertEquals(1.0, mode.servings, 0.0)
            assertEquals(1.0, mode.factor, 0.0)
            val doubled = mode.stepServings(1.0)
            assertEquals(listOf("2 cup rice"), doubled.ingredientLines(listOf(IngredientParser.parse("1 cup rice"))))
        }
    }

    @Test
    fun theBlankServingsSentinelScalesAsOne() {
        // A recipe saved with blank servings on iPhone is stored as 0.0001.
        val mode = CookMode(three, 0.0001)
        assertEquals(1.0, mode.recipeServings, 0.0)
        assertEquals(1.0, mode.factor, 0.0)
        assertEquals(listOf("4 cups rice"), mode.ingredientLines(listOf(IngredientParser.parse("4 cups rice"))))
        assertEquals(0.001, CookMode(three, 0.001).recipeServings, 0.0)
    }

    @Test
    fun servingsStepByOneWithAFloorOfOne() {
        var mode = CookMode(three, 2.0)
        assertEquals(2.0, mode.servings, 0.0)
        mode = mode.stepServings(-1.0).stepServings(-1.0).stepServings(-1.0)
        assertEquals(1.0, mode.servings, 0.0)
        mode = mode.stepServings(7.0)
        assertEquals(8.0, mode.servings, 0.0)
        assertEquals(4.0, mode.factor, 0.0)
    }

    @Test
    fun scaledLines() {
        val mode = CookMode(three, 4.0).stepServings(-1.0).stepServings(-1.0)
        val lines = listOf("4 cups rice", "2 eggs", "Salt to taste", "1/3 cup oil").map(IngredientParser::parse)
        assertEquals(listOf("2 cups rice", "1 eggs", "Salt to taste", "0.166667 cup oil"), mode.ingredientLines(lines))
    }

    @Test
    fun anIngredientLineBuiltByNameScales() {
        val line = IngredientLine(qty = 3.0, unit = "tbsp", item = "olive oil", rawText = "3 tbsp olive oil")
        assertEquals(listOf("6 tbsp olive oil"), CookMode(three, 1.0).stepServings(1.0).ingredientLines(listOf(line)))
    }

    @Test
    fun stepTextNeverScales() {
        val mode = CookMode(three, 4.0).stepServings(4.0)
        assertEquals(2.0, mode.factor, 0.0)
        assertEquals("Simmer 20 minutes.", mode.next().currentStep)
        assertTrue(mode.steps == three)
    }
}
