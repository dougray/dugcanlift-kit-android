package com.dugcanlift.kit

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * A planned day's totals against dugcanlift-kit's `data/plan-day-totals-cases.json`, copied byte
 * for byte with its `plan-day-totals-cases.sha256`. Mirrors `PlanDayTotalsTests` in the iOS kit;
 * LIFT web and Coach web check their ports against the same file. Never edit either file here, and
 * never regenerate them from this code.
 */
class PlanDayTotalsTest {

    private fun resourceBytes(name: String) = javaClass.getResourceAsStream("/fixtures/$name")!!.readBytes()

    private val cases: JSONArray by lazy {
        JSONObject(String(resourceBytes("plan-day-totals-cases.json"), Charsets.UTF_8)).getJSONArray("cases")
    }

    private fun figures(o: Any?): PlanDayTotals.Figures? =
        if (o == null || o == JSONObject.NULL) null else (o as JSONObject).let {
            PlanDayTotals.Figures(it.getDouble("calories"), it.getDouble("proteinG"), it.getDouble("carbsG"), it.getDouble("fatG"))
        }

    // --- The shared fixture ------------------------------------------------

    @Test
    fun `every fixture case gives its lines`() {
        assertEquals(11, cases.length())
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val meals = c.getJSONArray("meals").let { a -> (0 until a.length()).map { figures(a.get(it)) } }
            val want = c.getJSONArray("lines").let { a -> (0 until a.length()).map { a.getString(it) } }
            assertEquals(c.getString("id"), want, PlanDayTotals.lines(meals, figures(c.get("goal"))))
        }
    }

    @Test
    fun `the plan day totals cases are the kit's bytes`() {
        val sum = String(resourceBytes("plan-day-totals-cases.sha256"), Charsets.UTF_8).trim()
        assertTrue("plan-day-totals-cases.sha256 should be one bare sha256", sum.matches(Regex("[0-9a-f]{64}")))
        val actual = MessageDigest.getInstance("SHA-256").digest(resourceBytes("plan-day-totals-cases.json"))
            .joinToString("") { "%02x".format(it) }
        assertEquals(
            "plan-day-totals-cases.json does not match plan-day-totals-cases.sha256. Copy " +
                "dugcanlift-kit/data/plan-day-totals-cases.json AND plan-day-totals-cases.sha256 over " +
                "together; the kit writes the checksum with node data/validate-plan-day-totals.mjs " +
                "--write-checksum.",
            sum, actual
        )
    }

    /** When the iOS kit is checked out beside this one, the copies must be identical. */
    @Test
    fun `the plan day totals cases match the iOS kit's copy`() {
        val ios = File(System.getProperty("user.dir")).resolve("../../dugcanlift-kit/data/plan-day-totals-cases.json")
        assumeTrue("dugcanlift-kit's plan-day-totals-cases.json is not checked out beside this repo", ios.isFile)
        assertTrue("plan-day-totals-cases.json differs between the two kits",
            ios.readBytes().contentEquals(resourceBytes("plan-day-totals-cases.json")))
    }

    // --- Has nutrition -----------------------------------------------------

    @Test
    fun `fiber only or all zero is not set`() {
        assertFalse(PlanDayTotals.hasNutrition(null))
        assertFalse(PlanDayTotals.hasNutrition(PlanDayTotals.Figures(RecipeNutrition())))
        assertFalse(PlanDayTotals.hasNutrition(PlanDayTotals.Figures(RecipeNutrition(fiberG = 6.0))))
        assertFalse(PlanDayTotals.hasNutrition(PlanDayTotals.Figures(
            RecipeNutrition(fiberG = 6.0, saturatedFatG = 2.0, sugarG = 4.0, sodiumMg = 300.0))))
        assertFalse(PlanDayTotals.hasNutrition(PlanDayTotals.Figures(Double.NaN, 0.0, 0.0, 0.0)))
        assertTrue(PlanDayTotals.hasNutrition(PlanDayTotals.Figures(0.0, 0.0, 0.0, 3.0)))
    }

    @Test
    fun `a fiber only meal is counted as missing, not as zero`() {
        val meals = listOf(
            PlanDayTotals.Figures(RecipeNutrition(calories = 500.0, proteinG = 30.0, carbsG = 50.0, fatG = 20.0)),
            PlanDayTotals.Figures(RecipeNutrition(fiberG = 8.0))
        )
        assertEquals(
            listOf("500 kcal · from 1 of 2 meals", "Protein 30 g · Carbs 50 g · Fat 20 g"),
            PlanDayTotals.lines(meals, null)
        )
    }

    // --- Where a meal's figures come from ----------------------------------

    @Test
    fun `figures scale a recipe's per-serving nutrition`() {
        val perServing = RecipeNutrition(calories = 410.5, proteinG = 30.25, carbsG = 41.0, fatG = 12.5, fiberG = 5.0)
        assertEquals(PlanDayTotals.Figures(615.75, 45.375, 61.5, 18.75), PlanDayTotals.Figures(perServing, 1.5))
        assertEquals(PlanDayTotals.Figures(410.5, 30.25, 41.0, 12.5), PlanDayTotals.Figures(perServing))
        // The same figures as RecipeNutrition.scaled, what logging the meal writes.
        val scaled = perServing.scaled(1.5)
        assertEquals(PlanDayTotals.Figures(scaled), PlanDayTotals.Figures(perServing, 1.5))
        assertEquals(
            listOf("616 kcal", "Protein 45 g · Carbs 62 g · Fat 19 g"),
            PlanDayTotals.lines(listOf(PlanDayTotals.Figures(perServing, 1.5)), null)
        )
    }
}
