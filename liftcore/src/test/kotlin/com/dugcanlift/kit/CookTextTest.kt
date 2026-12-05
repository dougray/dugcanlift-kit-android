package com.dugcanlift.kit

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * Recipe and shopping list Share/Print text against dugcanlift-kit's `data/recipe-text-cases.json`
 * and `data/shopping-text-cases.json`, each copied byte for byte with its `.sha256`. Mirrors
 * `CookTextTests` in the iOS kit case for case. Never edit the fixtures here, and never regenerate
 * them from this code.
 */
class CookTextTest {

    private fun resourceBytes(name: String) = javaClass.getResourceAsStream("/fixtures/$name")!!.readBytes()

    private fun fixture(name: String) = JSONObject(String(resourceBytes(name), Charsets.UTF_8))

    private fun strings(array: JSONArray) = (0 until array.length()).map { array.getString(it) }

    // --- The shared fixtures -------------------------------------------------

    @Test
    fun `the text cases are the kit's bytes`() {
        for (base in listOf("recipe-text-cases", "shopping-text-cases")) {
            val sum = String(resourceBytes("$base.sha256"), Charsets.UTF_8).trim()
            assertTrue("$base.sha256 should be one bare sha256", sum.matches(Regex("[0-9a-f]{64}")))
            val actual = MessageDigest.getInstance("SHA-256").digest(resourceBytes("$base.json"))
                .joinToString("") { "%02x".format(it) }
            assertEquals(
                "$base.json does not match $base.sha256. Copy dugcanlift-kit/data/$base.json AND " +
                    "$base.sha256 over together; the kit writes the checksum with " +
                    "node data/validate-text-cases.mjs --write-checksum.",
                sum, actual
            )
        }
    }

    /** When the iOS kit is checked out beside this one, the copies must be identical. */
    @Test
    fun `the text cases match the iOS kit's copies`() {
        for (base in listOf("recipe-text-cases", "shopping-text-cases")) {
            val ios = File(System.getProperty("user.dir")).resolve("../../dugcanlift-kit/data/$base.json")
            assumeTrue("dugcanlift-kit's $base.json is not checked out beside this repo", ios.isFile)
            assertTrue("$base.json differs between the two kits", ios.readBytes().contentEquals(resourceBytes("$base.json")))
        }
    }

    @Test
    fun `every recipe text case`() {
        val cases = fixture("recipe-text-cases.json").getJSONArray("cases")
        assertTrue(cases.length() >= 5)
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val perServing = if (c.isNull("perServing")) null else c.getJSONObject("perServing").let {
                RecipeNutrition(
                    calories = it.getDouble("calories"),
                    proteinG = it.getDouble("proteinG"),
                    carbsG = it.getDouble("carbsG"),
                    fatG = it.getDouble("fatG")
                )
            }
            val text = RecipeText.text(
                title = c.getString("title"),
                servings = c.getDouble("servings"),
                ingredients = strings(c.getJSONArray("ingredients")),
                steps = strings(c.getJSONArray("steps")),
                perServing = perServing
            )
            assertEquals(c.getString("id"), c.getString("text"), text)
        }
    }

    @Test
    fun `every shopping text case`() {
        val table = fixture("shopping-text-cases.json")
        assertEquals(IngredientParser.COUNT_UNIT, table.getString("countUnit"))
        val cases = table.getJSONArray("cases")
        assertTrue(cases.length() >= 6)
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val sectionsJson = c.getJSONArray("sections")
            val sections = (0 until sectionsJson.length()).map { s ->
                val section = sectionsJson.getJSONObject(s)
                val linesJson = section.getJSONArray("lines")
                ShoppingListText.Section(
                    aisle = if (section.isNull("aisle")) null else section.getString("aisle"),
                    lines = (0 until linesJson.length()).map { l ->
                        val line = linesJson.getJSONObject(l)
                        val amounts = line.getJSONObject("amounts")
                        ShoppingListText.Line(
                            name = line.getString("name"),
                            amounts = amounts.keySet().associateWith { amounts.getDouble(it) },
                            unparsed = strings(line.getJSONArray("unparsed")),
                            checked = line.getBoolean("checked"),
                            note = if (line.isNull("note")) null else line.getString("note")
                        )
                    }
                )
            }
            assertEquals(c.getString("id"), c.getString("text"), ShoppingListText.text(sections, c.getBoolean("grouped")))
        }
    }

    // --- The amount formatter ------------------------------------------------

    /** Half-up on the shortest decimal string: 1.005 is "1.01", where the binary value gives "1". */
    @Test
    fun `amount rounds half up on the shortest decimal`() {
        assertEquals("1.01", ShoppingAmountFormat.amount(1.005))
        assertEquals("1.67", ShoppingAmountFormat.amount(1.6666666666666665))
        assertEquals("416.67", ShoppingAmountFormat.amount(416.66666666666663))
        assertEquals("3", ShoppingAmountFormat.amount(3.0))
        assertEquals("2.5", ShoppingAmountFormat.amount(2.5))
        assertEquals("0", ShoppingAmountFormat.amount(0.0))
        assertEquals("0", ShoppingAmountFormat.amount(0.001))
        assertEquals("1234567", ShoppingAmountFormat.amount(1234567.0))
    }

    @Test
    fun `label sorts units and prints a count bare`() {
        assertEquals("2", ShoppingAmountFormat.label(mapOf(IngredientParser.COUNT_UNIT to 2.0)))
        assertEquals("20 ml + 3 tbsp", ShoppingAmountFormat.label(mapOf("tbsp" to 3.0, "ml" to 20.0)))
        assertEquals("2 + 300 g", ShoppingAmountFormat.label(mapOf("g" to 300.0, IngredientParser.COUNT_UNIT to 2.0)))
        assertEquals("", ShoppingAmountFormat.label(emptyMap()))
    }

    @Test
    fun `label prints an empty unit bare, as a count`() {
        // LiftKit's SwiftData store reads the count sentinel back as "": the formatters agree.
        assertEquals("2", ShoppingAmountFormat.label(mapOf("" to 2.0)))
        assertEquals("2 + 400 g", ShoppingAmountFormat.label(mapOf("g" to 400.0, "" to 2.0)))
    }
}
