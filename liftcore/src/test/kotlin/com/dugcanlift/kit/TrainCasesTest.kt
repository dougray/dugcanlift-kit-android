package com.dugcanlift.kit

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest
import kotlin.math.floor

/**
 * The Train tools against dugcanlift-kit's hand-written cases: `warmup-cases.json`,
 * `deload-cases.json`, `personal-bests-cases.json`, `effort-cases.json`, `split-picks-cases.json`
 * (over `splits.json`) and `tape-sites.json`, each copied byte for byte with its `.sha256`.
 * Mirrors the iOS kit's `TrainRulesTests`; LIFT web runs the same files. Never edit them here, and
 * never regenerate them from this code: when a case fails, the code changes, never the case.
 */
class TrainCasesTest {

    private fun resourceBytes(name: String) = javaClass.getResourceAsStream("/fixtures/$name")!!.readBytes()
    private fun json(stem: String) = JSONObject(String(resourceBytes("$stem.json"), Charsets.UTF_8))
    private fun strings(a: JSONArray): List<String> = (0 until a.length()).map { a.getString(it) }
    private fun objects(a: JSONArray): List<JSONObject> = (0 until a.length()).map { a.getJSONObject(it) }
    private fun stringOrNull(o: JSONObject, key: String) = if (o.isNull(key)) null else o.getString(key)

    @Test
    fun `every Train fixture is the kit's bytes`() {
        for (stem in listOf("warmup-cases", "deload-cases", "personal-bests-cases", "effort-cases", "split-picks-cases", "tape-sites", "splits")) {
            val sum = String(resourceBytes("$stem.sha256"), Charsets.UTF_8).trim()
            assertTrue("$stem.sha256 should be one bare sha256", sum.matches(Regex("[0-9a-f]{64}")))
            val actual = MessageDigest.getInstance("SHA-256").digest(resourceBytes("$stem.json")).joinToString("") { "%02x".format(it) }
            assertEquals(
                "$stem.json does not match $stem.sha256. Copy dugcanlift-kit/data/$stem.json AND $stem.sha256 over together; never edit either here.",
                sum, actual
            )
        }
    }

    // --- Warm-ups ----------------------------------------------------------

    /**
     * The fixture gym's "heaviest load at or under x", ported from `warmup-reference.mjs`: whole
     * steps, the dumbbells owned, or for plates every per-side sum the pairs can make (in
     * hundredths) and the heaviest bar + 2 x side at or under x. Test-only: each app has its own
     * plate math.
     */
    private fun roundDownFor(gym: JSONObject): (Double) -> Double {
        if (gym.has("step")) { val step = gym.getDouble("step"); return { x -> maxOf(0.0, floor(x / step) * step) } }
        if (gym.has("dumbbells")) {
            val owned = gym.getJSONArray("dumbbells").let { a -> (0 until a.length()).map { a.getDouble(it) } }
            return { x -> owned.filter { it <= x }.fold(0.0, ::maxOf) }
        }
        fun unit(v: Double) = Math.round(v * 100)
        val bar = gym.getDouble("bar")
        val plates = objects(gym.getJSONArray("plates")).map { unit(it.getDouble("weight")) to it.getInt("pairs") }
        return { x ->
            val room = Math.floorDiv(unit(x) - unit(bar), 2L)
            if (room < 0) 0.0 else {
                var reach = setOf(0L)
                for ((weight, pairs) in plates) {
                    val next = reach.toMutableSet()
                    for (s in reach) for (n in 1..pairs) { val t = s + n * weight; if (t <= room) next += t }
                    reach = next
                }
                (unit(bar) + 2 * reach.max()) / 100.0
            }
        }
    }

    @Test
    fun `every warmup case`() {
        val failures = ArrayList<String>()
        for (c in objects(json("warmup-cases").getJSONArray("cases"))) {
            val gym = c.getJSONObject("gym")
            val working = c.getDouble("working")
            val bar = if (gym.has("bar")) gym.getDouble("bar") else null
            val steps = WarmupRamp.sets(working, bar, roundDownFor(gym))
            val expect = c.getJSONObject("expect")
            val want = objects(expect.getJSONArray("steps")).map { WarmupRamp.Step(it.getDouble("weight"), it.getInt("reps")) }
            if (steps != want) failures += "${c.getString("id")}: $steps, expected $want"
            val line = WarmupRamp.line(steps, working, c.getString("unit"))
            if (line != stringOrNull(expect, "line")) failures += "${c.getString("id")}: \"$line\""
        }
        assertEquals(emptyList<String>(), failures)
    }

    // --- Lighter weeks -----------------------------------------------------

    @Test
    fun `every deload case`() {
        val table = json("deload-cases")
        val failures = ArrayList<String>()
        for (c in objects(table.getJSONArray("suggestion"))) {
            val lifts = objects(c.getJSONArray("lifts")).map { l ->
                DeloadRule.Lift(l.getString("name"), objects(l.getJSONArray("sessions")).map { DeloadRule.Session(it.getString("dayKey"), it.getDouble("bestE1RM")) })
            }
            val actual = DeloadRule.suggestion(lifts, c.getString("today"), stringOrNull(c, "lastDeloadEnd"), stringOrNull(c, "snoozedUntil"))
            val want = if (c.isNull("expect")) null else c.getJSONObject("expect").let {
                DeloadRule.Suggestion(strings(it.getJSONArray("stalled")), strings(it.getJSONArray("lines")))
            }
            if (actual != want) failures += "${c.getString("id")}: $actual, expected $want"
        }
        for (c in objects(table.getJSONArray("weight"))) {
            val actual = DeloadRule.weight(c.getDouble("top"), c.getDouble("step"))
            val want = if (c.isNull("expect")) null else c.getDouble("expect")
            if (actual != want) failures += "weight ${c.getString("id")}: $actual, expected $want"
        }
        for (c in objects(table.getJSONArray("sets"))) {
            val actual = DeloadRule.sets(c.getInt("straight"))
            if (actual != c.getInt("expect")) failures += "sets ${c.getInt("straight")}: $actual"
        }
        for (c in objects(table.getJSONArray("line"))) {
            val actual = DeloadRule.line(c.getDouble("weight"), c.getDouble("from"), c.getInt("sets"), c.getInt("reps"), c.getString("unit"))
            if (actual != c.getString("expect")) failures += "line: \"$actual\""
        }
        assertEquals(emptyList<String>(), failures)
    }

    // --- Records -----------------------------------------------------------

    @Test
    fun `every personal bests case`() {
        val failures = ArrayList<String>()
        fun sets(a: JSONArray) = objects(a).map { PersonalBests.LoggedSet(it.getDouble("weight"), it.getInt("reps"), it.optBoolean("warmup", false)) }
        for (c in objects(json("personal-bests-cases").getJSONArray("cases"))) {
            val lifts = objects(c.getJSONArray("lifts")).map { l ->
                PersonalBests.Lift(l.getString("title"), sets(l.getJSONArray("today")),
                    l.getJSONArray("earlierDays").let { d -> (0 until d.length()).map { sets(d.getJSONArray(it)) } })
            }
            val actual = PersonalBests.results(lifts, c.getString("unit"))
            val want = objects(c.getJSONArray("expect")).map { PersonalBests.Result(it.getString("title"), strings(it.getJSONArray("lines"))) }
            if (actual != want) failures += "${c.getString("id")}: $actual, expected $want"
        }
        assertEquals(emptyList<String>(), failures)
    }

    // --- Effort ------------------------------------------------------------

    @Test
    fun `every effort case`() {
        val table = json("effort-cases")
        val failures = ArrayList<String>()
        val labels = table.getJSONObject("labels")
        for (scale in EffortScale.entries) {
            if (Effort.label(scale) != labels.getString(scale.id)) failures += "label ${scale.id}"
            assertEquals(scale, EffortScale.fromId(scale.id))
        }
        for (c in objects(table.getJSONArray("display"))) {
            val rpe = c.getDouble("rpe")
            val scale = EffortScale.fromId(c.getString("scale"))!!
            val actual = listOf(Effort.text(rpe, scale), Effort.inline(rpe, scale), Effort.labeled(rpe, scale))
            val want = listOf(c.getString("text"), c.getString("inline"), c.getString("labeled"))
            if (actual != want) failures += "$rpe ${scale.id}: $actual, expected $want"
        }
        for (c in objects(table.getJSONArray("typed"))) {
            val scale = EffortScale.fromId(c.getString("scale"))!!
            val actual = Effort.rpe(c.getDouble("typed"), scale)
            val want = if (c.isNull("expect")) null else c.getDouble("expect")
            if (actual != want) failures += "typed ${c.get("typed")} ${scale.id}: $actual, expected $want"
        }
        assertEquals(emptyList<String>(), failures)
    }

    // --- Splits ------------------------------------------------------------

    @Test
    fun `every split pick case, over the kit's splits json`() {
        val splits = StarterSplitPicker.splits(resourceBytes("splits.json"))
        assertTrue("splits.json lists its strength splits", splits.isNotEmpty())
        val failures = ArrayList<String>()
        val cases = objects(json("split-picks-cases").getJSONArray("cases"))
        for (c in cases) {
            val actual = StarterSplitPicker.fitting(splits, c.getInt("days"), strings(c.getJSONArray("notOwned")).toSet()).map { it.folder }
            val want = strings(c.getJSONArray("expect"))
            if (actual != want) failures += "${c.getString("id")}: $actual, expected $want"
        }
        assertEquals(emptyList<String>(), failures)
    }

    // --- Tape --------------------------------------------------------------

    @Test
    fun `the tape sites and conversions`() {
        val table = json("tape-sites")
        val sites = objects(table.getJSONArray("sites"))
        assertEquals(sites.map { Triple(it.getString("label"), it.getString("wire"), it.getString("backup")) },
            TapeSite.entries.map { Triple(it.label, it.wireCode, it.backupName) })
        for (c in objects(table.getJSONArray("conversions"))) {
            assertEquals(c.optString("why"), c.getDouble("inches"), TapeSite.inches(c.getDouble("centimeters")), 0.0)
        }
    }
}
