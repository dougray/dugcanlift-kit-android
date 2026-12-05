package com.dugcanlift.kit

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.util.Locale

/**
 * The Dough tool's rules against dugcanlift-kit's `data/dough-cases.json`, copied byte for byte
 * with its `dough-cases.sha256`. Mirrors `DoughTests` in the iOS kit case for case; LIFT web and
 * Coach web check their ports against the same file. Never edit either file here, and never
 * regenerate them from this code: a fixture written by the code under test proves only that the
 * code agrees with itself.
 */
class DoughTest {

    private fun resourceBytes(name: String) = javaClass.getResourceAsStream("/fixtures/$name")!!.readBytes()

    private val table: JSONObject by lazy { JSONObject(String(resourceBytes("dough-cases.json"), Charsets.UTF_8)) }

    private fun input(c: JSONObject): DoughInput {
        val percents = if (c.isNull("percents")) null else c.getJSONObject("percents").let {
            DoughPercents(
                hydration = it.getDouble("hydration"),
                salt = it.getDouble("salt"),
                oil = it.getDouble("oil"),
                sugar = it.getDouble("sugar"),
                yeast = it.getDouble("yeast")
            )
        }
        return DoughInput(
            style = DoughStyles.style(c.getString("style"))!!,
            pieces = c.getInt("pieces"),
            pieceGrams = c.getDouble("pieceGrams"),
            yeastType = DoughYeastType.fromId(c.getString("yeastType"))!!,
            fermentation = DoughFermentation.fromId(c.getString("fermentation"))!!,
            percents = percents
        )
    }

    private fun strings(array: JSONArray) = (0 until array.length()).map { array.getString(it) }

    private fun neapolitan(pieces: Int = 6, pieceGrams: Double = 425.0, percents: DoughPercents? = null,
                           yeastType: DoughYeastType = DoughYeastType.INSTANT,
                           fermentation: DoughFermentation = DoughFermentation.SAME_DAY) =
        DoughInput(DoughStyles.style("neapolitan")!!, pieces, pieceGrams, yeastType, fermentation, percents)

    // --- The shared fixture ------------------------------------------------

    @Test
    fun `the dough cases are the kit's bytes`() {
        val sum = String(resourceBytes("dough-cases.sha256"), Charsets.UTF_8).trim()
        assertTrue("dough-cases.sha256 should be one bare sha256", sum.matches(Regex("[0-9a-f]{64}")))
        val actual = MessageDigest.getInstance("SHA-256").digest(resourceBytes("dough-cases.json"))
            .joinToString("") { "%02x".format(it) }
        assertEquals(
            "dough-cases.json does not match dough-cases.sha256. Copy dugcanlift-kit/data/" +
                "dough-cases.json AND dough-cases.sha256 over together; the kit writes the " +
                "checksum with node data/validate-dough-cases.mjs --write-checksum.",
            sum, actual
        )
    }

    /** When the iOS kit is checked out beside this one, the copies must be identical. */
    @Test
    fun `the dough cases match the iOS kit's copy`() {
        val ios = File(System.getProperty("user.dir")).resolve("../../dugcanlift-kit/data/dough-cases.json")
        assumeTrue("dugcanlift-kit's dough-cases.json is not checked out beside this repo", ios.isFile)
        assertTrue("dough-cases.json differs between the two kits",
            ios.readBytes().contentEquals(resourceBytes("dough-cases.json")))
    }

    @Test
    fun `every dough case matches the fixture`() {
        val cases = table.getJSONArray("cases")
        assertTrue(cases.length() >= 14)
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val id = c.getString("id")
            val input = input(c)
            val unit = DoughUnit.fromSymbol(c.getString("unit"))!!
            val expect = c.getJSONObject("expect")

            assertEquals(id, expect.getDouble("totalGrams"), input.totalGrams, 0.005)
            assertEquals(id, expect.getString("summary"), DoughFormula.summary(input, unit))

            val rows = DoughFormula.rows(input)
            val expectRows = expect.getJSONArray("rows")
            assertEquals(id, expectRows.length(), rows.size)
            rows.forEachIndexed { r, row ->
                val e = expectRows.getJSONObject(r)
                assertEquals("$id row $r", e.getString("name"), row.name)
                assertEquals("$id row $r", e.getString("amount"), DoughFormula.amountText(row.grams, unit, row.isYeast))
                assertEquals("$id row $r", e.getString("percent"), DoughFormula.percentText(row.percent, row.isYeast))
            }

            assertEquals(id, expect.getString("text"), DoughFormula.text(input, unit))

            val recipe = expect.getJSONObject("recipe")
            assertEquals(id, recipe.getString("title"), DoughFormula.recipeTitle(input, unit))
            assertEquals(id, recipe.getInt("servings"), input.pieces)
            assertEquals(id, recipe.getDouble("totalWeightGrams"), input.totalGrams, 0.0)
            assertEquals(id, strings(recipe.getJSONArray("lines")), DoughFormula.recipeLines(input))
            assertEquals(id, strings(recipe.getJSONArray("steps")), DoughFormula.steps(input))
        }
    }

    @Test
    fun `styles match the fixture table`() {
        val styles = table.getJSONArray("styles")
        assertEquals(styles.length(), DoughStyles.all.size)
        for (i in 0 until styles.length()) {
            val s = styles.getJSONObject(i)
            val style = DoughStyles.all[i]
            val id = s.getString("id")
            assertEquals(id, style.id)
            assertEquals(id, s.getString("name"), style.name)
            assertEquals(id, s.getBoolean("pizza"), style.isPizza)
            assertEquals(id, s.getDouble("hydration"), style.hydration, 0.0)
            assertEquals(id, s.getDouble("salt"), style.salt, 0.0)
            assertEquals(id, s.getDouble("oil"), style.oil, 0.0)
            assertEquals(id, s.getDouble("sugar"), style.sugar, 0.0)
            assertEquals(id, s.getDouble("yeast"), style.yeast, 0.0)
            if (s.isNull("gramsPerSquareInch")) assertNull(id, style.gramsPerSquareInch)
            else assertEquals(id, s.getDouble("gramsPerSquareInch"), style.gramsPerSquareInch!!, 0.0)
            assertEquals(id, s.getInt("defaultPieces"), style.defaultPieces)
            if (s.isNull("defaultDiameter")) assertNull(id, style.defaultDiameter)
            else assertEquals(id, s.getInt("defaultDiameter"), style.defaultDiameter)
            assertEquals(id, s.getDouble("defaultPieceGrams"), style.defaultPieceGrams, 0.0)
            assertEquals(id, style, DoughStyles.style(id))
        }

        val diameters = table.getJSONArray("diameters")
        assertEquals((0 until diameters.length()).map { diameters.getInt(it) }, DoughStyles.diameters)

        val types = table.getJSONArray("yeastTypes")
        assertEquals(types.length(), DoughYeastType.entries.size)
        for (i in 0 until types.length()) {
            val t = types.getJSONObject(i)
            val type = DoughYeastType.entries[i]
            assertEquals(t.getString("id"), type.id)
            assertEquals(t.getString("name"), type.displayName)
            assertEquals(t.getString("ingredient"), type.ingredient)
            assertEquals(t.getDouble("factor"), type.factor, 0.0)
        }

        val ferments = table.getJSONArray("fermentations")
        assertEquals(ferments.length(), DoughFermentation.entries.size)
        for (i in 0 until ferments.length()) {
            val f = ferments.getJSONObject(i)
            val ferment = DoughFermentation.entries[i]
            assertEquals(f.getString("id"), ferment.id)
            assertEquals(f.getString("name"), ferment.displayName)
            assertEquals(f.getDouble("factor"), ferment.factor, 0.0)
            assertEquals(f.getString("line"), ferment.line)
            assertEquals(f.getString("step"), ferment.step)
        }

        val steps = table.getJSONObject("steps")
        assertEquals(steps.getString("mix"), DoughSteps.MIX)
        assertEquals(steps.getString("knead"), DoughSteps.KNEAD)
        assertEquals(steps.getString("divide"), DoughSteps.DIVIDE)
        assertEquals(steps.getString("divideOne"), DoughSteps.DIVIDE_ONE)
        assertEquals(steps.getString("bake"), DoughSteps.BAKE)
    }

    /** A pizza style's default piece weight is the suggestion at its default diameter. */
    @Test
    fun `the default piece weight is the diameter suggestion`() {
        for (style in DoughStyles.all) {
            if (style.isPizza) {
                assertEquals(style.id, style.defaultPieceGrams,
                    DoughStyles.suggestedPieceGrams(style, style.defaultDiameter!!)!!, 0.0)
            } else {
                assertNull(style.id, DoughStyles.suggestedPieceGrams(style, 12))
            }
        }
    }

    // --- Rules the fixture cannot show on its own ---------------------------

    @Test
    fun `the unit switch converts through grams`() {
        assertEquals(425.0, DoughFormula.gramsFromOunces(DoughFormula.ouncesFromGrams(425.0)), 0.0)
        assertEquals(14.0, DoughFormula.ouncesFromGrams(DoughFormula.gramsFromOunces(14.0)), 0.0)
        assertEquals("14.99 oz", DoughFormula.amountText(425.0, DoughUnit.OUNCES, isYeast = false))
    }

    /** Yeast sits in the divisor, so a change moves flour and water and the dough still weighs T. */
    @Test
    fun `the total stays fixed when the yeast changes`() {
        val base = DoughFormula.rows(neapolitan())
        for (type in DoughYeastType.entries) for (ferment in DoughFermentation.entries) {
            val input = neapolitan(yeastType = type, fermentation = ferment)
            val rows = DoughFormula.rows(input)
            assertEquals("$type $ferment", 2550.0, rows.sumOf { it.grams }, 1e-9)
            if (type != DoughYeastType.INSTANT || ferment != DoughFermentation.SAME_DAY) {
                assertNotEquals("$type $ferment", base[0].grams, rows[0].grams, 0.0)
            }
            assertEquals(type.displayName, rows.single { it.isYeast }.name)
        }
    }

    /**
     * A percentage field cleared to blank reads as 0: the table still totals T, nothing is NaN, and
     * no row says "nan%". A value that is not a finite number reads as 0 too.
     */
    @Test
    fun `blankPercentReadsAsZero`() {
        val zero = DoughPercents(hydration = 0.0, salt = 0.0, oil = 0.0, sugar = 0.0, yeast = 0.0)
        val blanks = listOf(zero, DoughPercents(Double.NaN, Double.NaN, Double.NaN, Double.NaN, Double.NaN))
        for (percents in blanks) {
            val input = neapolitan(pieces = 2, pieceGrams = 250.0, percents = percents)
            val rows = DoughFormula.rows(input)
            assertEquals(listOf("Flour", "Water", "Salt", "Instant dry yeast"), rows.map { it.name })
            assertEquals(500.0, rows[0].grams, 0.0)
            assertTrue(rows.drop(1).all { it.grams == 0.0 && it.percent == 0.0 })
            val text = DoughFormula.text(input, DoughUnit.GRAMS)
            assertFalse(text, text.contains("NaN", ignoreCase = true))
            assertTrue(text, text.contains("Water 0 g · 0%"))
            assertEquals(listOf("500 g bread flour"), DoughFormula.recipeLines(input))
        }
        // Only one field blank: oil reads as 0 and its row is hidden.
        val partial = neapolitan(percents = DoughPercents(62.0, 2.8, Double.NaN, 0.0, 0.3))
        assertEquals(DoughFormula.rows(neapolitan()), DoughFormula.rows(partial))
    }

    /** Spec test 4: the saved lines, read back through IngredientParser, give the table's grams. */
    @Test
    fun `saved lines round trip through the parser in German`() {
        val saved = Locale.getDefault()
        try {
            for (locale in listOf(Locale.US, Locale.GERMANY)) {
                Locale.setDefault(locale)
                for (style in DoughStyles.all) {
                    val input = DoughInput(style, 24, 425.5, DoughYeastType.FRESH, DoughFermentation.OVERNIGHT)
                    val rows = DoughFormula.rows(input)
                    val lines = DoughFormula.recipeLines(input)
                    assertEquals(rows.size, lines.size)
                    rows.zip(lines).forEach { (row, line) ->
                        val parsed = IngredientParser.parse(line)
                        assertEquals("$locale $line", "g", parsed.unit)
                        assertEquals("$locale $line", row.ingredient, parsed.item)
                        val shown = DoughFormula.amountText(row.grams, DoughUnit.GRAMS, row.isYeast)
                        assertEquals("$locale $line", shown.removeSuffix(" g").replace(",", ""),
                            parsed.grams!!.trimZeros())
                    }
                    assertFalse(lines.joinToString(), lines.any { it.contains(',') })
                }
                assertEquals("2,550 g", DoughFormula.amountText(2550.0, DoughUnit.GRAMS, isYeast = false))
            }
        } finally {
            Locale.setDefault(saved)
        }
    }

    @Test
    fun `display rounding`() {
        assertEquals("1,544,520 g", DoughFormula.amountText(1544519.5, DoughUnit.GRAMS, isYeast = false))
        assertEquals("4.6 g", DoughFormula.amountText(4.63, DoughUnit.GRAMS, isYeast = true))
        assertEquals("0 g", DoughFormula.amountText(0.0, DoughUnit.GRAMS, isYeast = true))
        assertEquals("0 oz", DoughFormula.amountText(0.0, DoughUnit.OUNCES, isYeast = true))
        assertEquals("<0.01 oz", DoughFormula.amountText(0.1, DoughUnit.OUNCES, isYeast = true))
        assertEquals("0.16 oz", DoughFormula.amountText(4.6, DoughUnit.OUNCES, isYeast = true))
        assertEquals("0.08%", DoughFormula.percentText(0.075, isYeast = true))
        assertEquals("2.8%", DoughFormula.percentText(2.8, isYeast = false))
        assertEquals("100%", DoughFormula.percentText(100.0, isYeast = false))
    }
}
