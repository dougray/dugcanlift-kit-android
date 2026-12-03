package com.dugcanlift.kit

import org.json.JSONObject

/**
 * Which ready-made strength splits fit a week and a gym. The Kotlin twin of the iOS kit's
 * `StarterSplitPicker`, checked against dugcanlift-kit's `data/split-picks-cases.json` and
 * `data/splits.json`. Spec: LIFT superproject
 * `docs/superpowers/specs/2026-12-02-train-from-alpha-progression-design.md`, rule 5.
 *
 * A folder in `splits.json`'s `splits` list is a strength split. Its needs are derived, never
 * declared: the lowercased, non-empty equipment of its routines' exercises ("body only"
 * included). A folder not listed (Mobility & Recovery, Running) is not a split and fits any week;
 * the app lists it under its own heading.
 */
object StarterSplitPicker {

    data class Split(val folder: String, val days: IntRange, val needs: Set<String>)

    /** The strength splits in a `splits.json`, in its `splits` order. Unreadable is none. */
    fun splits(json: String): List<Split> {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
        val listed = root.optJSONArray("splits") ?: return emptyList()
        val routines = root.optJSONArray("routines")
        val needsByFolder = HashMap<String, MutableSet<String>>()
        if (routines != null) for (i in 0 until routines.length()) {
            val routine = routines.optJSONObject(i) ?: continue
            val folder = routine.optString("folder", "")
            val exercises = routine.optJSONArray("exercises") ?: continue
            for (j in 0 until exercises.length()) {
                val equipment = exercises.optJSONObject(j)?.optString("equipment", "") ?: continue
                val need = IngredientParser.trimmedOfWhitespace(equipment).lowercase()
                if (need.isNotEmpty()) needsByFolder.getOrPut(folder) { LinkedHashSet() } += need
            }
        }
        return (0 until listed.length()).mapNotNull { i ->
            val entry = listed.optJSONObject(i) ?: return@mapNotNull null
            val folder = entry.optString("folder", "").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val days = entry.optJSONArray("days") ?: return@mapNotNull null
            if (days.length() != 2) return@mapNotNull null
            val from = days.optInt(0, -1)
            val to = days.optInt(1, -1)
            if (from < 0 || to < from) return@mapNotNull null
            Split(folder, from..to, needsByFolder[folder] ?: emptySet())
        }
    }

    fun splits(json: ByteArray): List<Split> = splits(String(json, Charsets.UTF_8))

    /** The splits whose range holds [days] and that need nothing in [notOwned], in file order. */
    fun fitting(splits: List<Split>, days: Int, notOwned: Set<String>): List<Split> {
        val missing = notOwned.mapTo(HashSet()) { IngredientParser.trimmedOfWhitespace(it).lowercase() }
        return splits.filter { days in it.days && it.needs.none { need -> need in missing } }
    }
}
