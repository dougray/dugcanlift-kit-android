package com.dugcanlift.kit

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

/**
 * Fill my week and the copy name against dugcanlift-kit's `data/fill-week-cases.json` and
 * `data/copy-name-cases.json`, copied byte for byte with their `.sha256`. Mirrors the iOS kit's
 * tests; LIFT web and Coach web run the same files through `fill-week.js` and `copy-name.js`.
 * Never edit either file here, and never regenerate them from this code: when a case fails, the
 * code changes, never the case.
 */
class CookWeekCasesTest {

    private fun resourceBytes(name: String) = javaClass.getResourceAsStream("/fixtures/$name")!!.readBytes()
    private fun cases(name: String): JSONArray = JSONObject(String(resourceBytes(name), Charsets.UTF_8)).getJSONArray("cases")

    private fun assertKitBytes(stem: String) {
        val sum = String(resourceBytes("$stem.sha256"), Charsets.UTF_8).trim()
        assertTrue("$stem.sha256 should be one bare sha256", sum.matches(Regex("[0-9a-f]{64}")))
        val actual = MessageDigest.getInstance("SHA-256").digest(resourceBytes("$stem.json")).joinToString("") { "%02x".format(it) }
        assertEquals(
            "$stem.json does not match $stem.sha256. Copy dugcanlift-kit/data/$stem.json AND $stem.sha256 over together; never edit either here.",
            sum, actual
        )
    }

    @Test
    fun `the fill week cases are the kit's bytes`() = assertKitBytes("fill-week-cases")

    @Test
    fun `the copy name cases are the kit's bytes`() = assertKitBytes("copy-name-cases")

    private fun number(o: Any?): Double = when (o) {
        is Number -> o.toDouble()
        "NaN" -> Double.NaN
        "Infinity" -> Double.POSITIVE_INFINITY
        "-Infinity" -> Double.NEGATIVE_INFINITY
        else -> error("not a figure: $o")
    }

    private fun figures(o: Any?): PlanDayTotals.Figures? =
        if (o == null || o == JSONObject.NULL) null else (o as JSONObject).let {
            PlanDayTotals.Figures(number(it.get("calories")), number(it.get("proteinG")), number(it.get("carbsG")), number(it.get("fatG")))
        }

    private fun strings(a: JSONArray?): List<String> = if (a == null) emptyList() else (0 until a.length()).map { a.getString(it) }

    private fun request(c: JSONObject) = FillWeek.Request(
        today = c.getString("today"),
        days = strings(c.getJSONArray("days")),
        slots = strings(c.getJSONArray("slots")),
        goal = figures(c.opt("goal")),
        chip = if (c.isNull("chip")) null else c.getString("chip"),
        recipes = c.getJSONArray("recipes").let { a ->
            (0 until a.length()).map { i ->
                val r = a.getJSONObject(i)
                FillWeek.Recipe(r.getString("id"), r.getString("name"), figures(r.opt("perServing")), strings(r.optJSONArray("tags")))
            }
        },
        planned = c.getJSONArray("planned").let { a ->
            (0 until a.length()).map { i ->
                val p = a.getJSONObject(i)
                FillWeek.Planned(p.getString("day"), p.getString("slot"), p.getString("recipeId"), figures(p.opt("figures")))
            }
        }
    )

    @Test
    fun `every fill week case gives its picks, counts and summary`() {
        val all = cases("fill-week-cases.json")
        assertTrue("${all.length()} cases", all.length() >= 24)
        val failures = ArrayList<String>()
        for (i in 0 until all.length()) {
            val c = all.getJSONObject(i)
            val id = c.getString("id")
            val expect = c.getJSONObject("expect")
            val result = FillWeek.suggest(request(c))
            val picks = expect.getJSONArray("picks").let { a ->
                (0 until a.length()).map { j ->
                    val p = a.getJSONObject(j)
                    FillWeek.Pick(p.getString("day"), p.getString("slot"), p.getString("recipeId"), p.getDouble("servings"))
                }
            }
            if (result.picks != picks) failures += "$id: picks ${result.picks}, expected $picks"
            expect.optJSONObject("counts")?.let { k ->
                val counts = listOf(k.getInt("slotsAsked"), k.getInt("leftNoRecipe"), k.getInt("leftGoalReached"),
                    k.getInt("recipesWithoutMacros"), k.getInt("daysSkipped"))
                val actual = listOf(result.slotsAsked, result.leftNoRecipe, result.leftGoalReached, result.recipesWithoutMacros, result.daysSkipped)
                if (actual != counts) failures += "$id: counts $actual, expected $counts"
            }
            val summary = strings(expect.getJSONArray("summary"))
            val actualSummary = FillWeek.summary(result)
            if (actualSummary != summary) failures += "$id: summary $actualSummary, expected $summary"
        }
        assertEquals(emptyList<String>(), failures)
    }

    @Test
    fun `every copy name case gives its name`() {
        val all = cases("copy-name-cases.json")
        assertTrue("${all.length()} cases", all.length() >= 16)
        val failures = ArrayList<String>()
        for (i in 0 until all.length()) {
            val c = all.getJSONObject(i)
            val actual = CopyName.next(c.getString("name"), strings(c.getJSONArray("existing")))
            if (actual != c.getString("expect")) failures += "${c.getString("id")}: \"$actual\", expected \"${c.getString("expect")}\""
        }
        assertEquals(emptyList<String>(), failures)
    }
}
