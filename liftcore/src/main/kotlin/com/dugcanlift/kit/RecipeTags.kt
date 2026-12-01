package com.dugcanlift.kit

import org.json.JSONArray

/**
 * Recipe tags: the one rule set every Cook build shares. The Kotlin twin of the iOS kit's
 * `RecipeTags` and the web's `cook/web/tags.js` (`LiftRecipeTags`). Storage is each app's own (a
 * `tags` field on the app's recipe JSON on Android); nothing here stores anything.
 *
 * - A tag is trimmed (the parser's whitespace set, JavaScript's `trim()`); a blank one is dropped; it keeps the case it was first typed in.
 * - Two tags equal ignoring case ([String.lowercase], which is locale-free) are one tag, the first
 *   kept. Order is as entered.
 * - The rule never cuts a tag. The editor's field stops at [EDITOR_MAX_LENGTH]; a longer tag
 *   arriving in a backup is kept whole.
 * - Tags never reach a number: not a plan link, a total, an amount or a shopping list.
 */
object RecipeTags {

    /** The editor's tag field stops accepting text here. The rule itself never cuts. */
    const val EDITOR_MAX_LENGTH = 40

    private fun key(tag: String) = tag.lowercase()

    /** Trimmed, blank dropped, one per case-insensitive spelling (the first), order kept. */
    fun normalize(tags: List<String>): List<String> {
        val seen = HashSet<String>()
        val out = ArrayList<String>()
        for (raw in tags) {
            val tag = IngredientParser.trimmedOfWhitespace(raw)
            if (tag.isEmpty()) continue
            if (seen.add(key(tag))) out += tag
        }
        return out
    }

    /**
     * A backup's `tags`, read leniently: anything that is not an array (a [JSONArray], a [List] or
     * an [Array]) is no tags; within one, anything that is not a string is dropped; then [normalize].
     */
    fun lenient(json: Any?): List<String> {
        val items: List<Any?> = when (json) {
            is JSONArray -> (0 until json.length()).map { json.opt(it) }
            is List<*> -> json
            is Array<*> -> json.toList()
            else -> return emptyList()
        }
        return normalize(items.filterIsInstance<String>())
    }

    /**
     * A restore: the device's tags first, then the file's not already there ignoring case. Nothing
     * is removed.
     */
    fun union(local: List<String>, incoming: List<String>): List<String> = normalize(local + incoming)

    /**
     * The chip row after **All**: one chip per tag in use, the most-used first (by how many recipes
     * carry it), ties in code-point order of the spelling shown. A chip shows the spelling most of
     * those recipes use, ties the same way.
     */
    fun chips(tagsByRecipe: List<List<String>>): List<String> {
        // key -> (spelling -> recipes using it), in first-seen order (the order never decides).
        val spellings = LinkedHashMap<String, LinkedHashMap<String, Int>>()
        for (recipe in tagsByRecipe) {
            for (tag in normalize(recipe)) {
                val bySpelling = spellings.getOrPut(key(tag)) { LinkedHashMap() }
                bySpelling[tag] = (bySpelling[tag] ?: 0) + 1
            }
        }
        val chips = spellings.values.map { bySpelling ->
            val shown = bySpelling.entries
                .sortedWith { a, b -> if (a.value != b.value) b.value - a.value else compareCodePoints(a.key, b.key) }
                .first().key
            shown to bySpelling.values.sum()
        }
        return chips
            .sortedWith { a, b -> if (a.second != b.second) b.second - a.second else compareCodePoints(a.first, b.first) }
            .map { it.first }
    }

    /** Whether a recipe with [tags] shows under [chip]; a null chip is All. */
    fun matches(tags: List<String>, chip: String?): Boolean {
        if (chip == null) return true
        val wanted = key(chip)
        return normalize(tags).any { key(it) == wanted }
    }

    /**
     * The chip to keep selected once the chips have changed: [chip] while a chip of that tag still
     * exists (compared ignoring case), otherwise null, which is All. A recipe deleted with the last
     * of a tag never leaves an empty filtered list with no chip to leave it by.
     */
    fun selection(after: String?, chips: List<String>): String? {
        if (after == null) return null
        val wanted = key(after)
        return chips.firstOrNull { key(it) == wanted }
    }

    /**
     * What the editor offers under "Add tag": the chips containing [typed] ignoring case, minus
     * those the recipe already has ([existing]), in chip order. Blank typing offers every chip the
     * recipe lacks.
     */
    fun suggestions(typed: String, existing: List<String>, chips: List<String>): List<String> {
        val needle = key(IngredientParser.trimmedOfWhitespace(typed))
        val have = normalize(existing).mapTo(HashSet()) { key(it) }
        return chips.filter { key(it) !in have && key(it).contains(needle) }
    }

    /** Unicode code-point order, which is what Swift and JavaScript's code-point sorts give. */
    internal fun compareCodePoints(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val ca = a.codePointAt(i)
            val cb = b.codePointAt(j)
            if (ca != cb) return ca.compareTo(cb)
            i += Character.charCount(ca)
            j += Character.charCount(cb)
        }
        return (a.length - i).compareTo(b.length - j)
    }
}
