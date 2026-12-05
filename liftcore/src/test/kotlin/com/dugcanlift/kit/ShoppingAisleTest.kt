package com.dugcanlift.kit

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

/**
 * The aisle rule against dugcanlift-kit's `data/aisles-cases.json`, copied byte for byte with its
 * `aisles-cases.sha256`. Mirrors `ShoppingAisleTests` in the iOS kit; LIFT web and Coach web run
 * the same file through `aisles.js`. Never edit either file here, and never regenerate them: when
 * a case fails, the table changes (in all three builds), never the case.
 */
class ShoppingAisleTest {

    private fun resourceBytes(name: String) = javaClass.getResourceAsStream("/fixtures/$name")!!.readBytes()
    private val table: JSONObject by lazy { JSONObject(String(resourceBytes("aisles-cases.json"), Charsets.UTF_8)) }

    @Test
    fun theFixtureIsTheKitsBytes() {
        val sum = String(resourceBytes("aisles-cases.sha256"), Charsets.UTF_8).trim()
        assertTrue("aisles-cases.sha256 should be one bare sha256", sum.matches(Regex("[0-9a-f]{64}")))
        val actual = MessageDigest.getInstance("SHA-256").digest(resourceBytes("aisles-cases.json"))
            .joinToString("") { "%02x".format(it) }
        assertEquals(
            "aisles-cases.json does not match aisles-cases.sha256. Copy dugcanlift-kit/data/aisles-cases.json " +
                "AND aisles-cases.sha256 over together; never edit either here.",
            sum, actual
        )
    }

    @Test
    fun headingsInOrder() {
        val ids = table.getJSONArray("aisles")
        val titles = table.getJSONArray("titles")
        assertEquals(ids.length(), ShoppingAisle.entries.size)
        ShoppingAisle.entries.forEachIndexed { i, aisle ->
            assertEquals(ids.getString(i), aisle.id)
            assertEquals(titles.getString(i), aisle.title)
            assertEquals(aisle, ShoppingAisle.fromId(aisle.id))
        }
        val canned = table.getJSONArray("cannedUnits")
        assertEquals((0 until canned.length()).map { canned.getString(it) }, ShoppingAisle.CANNED_UNITS)
    }

    @Test
    fun everyFixtureCase() {
        val cases = table.getJSONArray("cases")
        val failures = ArrayList<String>()
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val input = c.getString("input")
            val expected = ShoppingAisle.fromId(c.getString("aisle"))!!
            val actual = when (val kind = c.getString("kind")) {
                "name", "note" -> ShoppingAisle.of(input, c.optString("unit").ifEmpty { null })
                "noItem" -> {
                    val parsed = IngredientParser.parse(input)
                    if (parsed.item != null) failures += "$input: parsed an item"
                    ShoppingAisle.forKey(input.lowercase(), listOf(parsed))
                }
                "added" -> {
                    val reads = if (c.isNull("reads")) null else c.getJSONObject("reads").let {
                        ShoppingAisle.AddedItem(it.getString("item"), if (it.isNull("unit")) null else it.getString("unit"))
                    }
                    val read = ShoppingAisle.addedItem(input)
                    if (read != reads) failures += "$input: read $read, expected $reads"
                    ShoppingAisle.ofAddedText(input)
                }
                else -> { failures += "$input: unknown kind $kind"; continue }
            }
            if (actual != expected) failures += "$input: ${actual.id}, expected ${expected.id}"
        }
        assertTrue("${cases.length()} cases" , cases.length() >= 160)
        assertEquals(emptyList<String>(), failures)
    }

    @Test
    fun aCanUnitIsCanned() {
        assertEquals(ShoppingAisle.CANNED, ShoppingAisle.of("tomatoes", "can"))
        assertEquals(ShoppingAisle.PRODUCE, ShoppingAisle.of("tomatoes"))
        val line = IngredientParser.parse("1 can (14 oz) tomatoes")
        assertEquals(ShoppingAisle.CANNED, ShoppingAisle.forKey("(14 oz) tomatoes", listOf(line)))
        // Any contributing ingredient with a can makes the merged line canned.
        val fresh = IngredientParser.parse("2 tomatoes")
        assertEquals(ShoppingAisle.CANNED, ShoppingAisle.forKey("tomatoes", listOf(fresh, IngredientParser.parse("1 can tomatoes"))))
        assertEquals(ShoppingAisle.CANNED, ShoppingAisle.of("beans", "CANS"))
    }

    @Test
    fun anUnparsedLineIsOther() {
        assertEquals(ShoppingAisle.OTHER, ShoppingAisle.forKey("1 cup chopped carrots", listOf(RecipeIngredient(rawText = "1 cup chopped carrots"))))
        assertEquals(ShoppingAisle.OTHER, ShoppingAisle.forKey("carrots", emptyList()))
    }

    @Test
    fun addedTextIsParsedThenMatched() {
        assertEquals(ShoppingAisle.AddedItem("Chicken thigh", "g"), ShoppingAisle.addedItem("Chicken thigh, 600 g"))
        assertEquals(ShoppingAisle.MEAT, ShoppingAisle.ofAddedText("Chicken thigh, 600 g"))
        assertEquals(ShoppingAisle.PRODUCE, ShoppingAisle.ofAddedText("2 lemons"))
    }

    @Test
    fun anAddedItemWithNoParsedItemIsOther() {
        assertNull(ShoppingAisle.addedItem("paper towels"))
        assertEquals(ShoppingAisle.OTHER, ShoppingAisle.ofAddedText("paper towels"))
        assertEquals(ShoppingAisle.OTHER, ShoppingAisle.ofAddedText("Salt, to taste"))
        assertEquals(ShoppingAisle.OTHER, ShoppingAisle.ofAddedText(", 2 cups"))
    }

    @Test
    fun groupedDropsEmptyAislesAndKeepsOrder() {
        val lines = listOf("milk" to ShoppingAisle.DAIRY, "apples" to ShoppingAisle.PRODUCE,
            "butter" to ShoppingAisle.DAIRY, "pears" to ShoppingAisle.PRODUCE)
        val grouped = ShoppingAisle.grouped(lines) { it.second }
        assertEquals(listOf(ShoppingAisle.PRODUCE, ShoppingAisle.DAIRY), grouped.map { it.first })
        assertEquals(listOf("apples", "pears"), grouped[0].second.map { it.first })
        assertEquals(listOf("milk", "butter"), grouped[1].second.map { it.first })
    }

    @Test
    fun theHeadNounWinsATie() {
        assertEquals(ShoppingAisle.of("stock"), ShoppingAisle.of("chicken stock"))
        assertEquals(ShoppingAisle.CANNED, ShoppingAisle.of("coconut milk"))
        assertEquals(ShoppingAisle.MEAT, ShoppingAisle.of("ground beef"))
    }
}
