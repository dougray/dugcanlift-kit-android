package com.dugcanlift.kit

import java.util.Locale

/**
 * A recipe as plain text, for Share and Print. Neither is a send and nothing is recorded.
 *
 * ```
 * Chicken and rice
 * 4 servings
 *
 * Ingredients
 * - 600 g chicken thigh
 *
 * Steps
 * 1. Cook the rice.
 *
 * Per serving: 520 kcal, 39 g protein, 44 g carbs, 18 g fat
 * ```
 *
 * A section with nothing in it is left out, and so is the per-serving line when the macros are
 * null or all four are zero (the "macros not set" shape). No trailing newline. Pinned by
 * dugcanlift-kit's `recipe-text-cases.json`; the iOS kit's `RecipeText` and the web ports give the
 * same text. There is no `Recipe` overload: each Android app passes its own recipe's fields.
 * The fixture pins the English; another language comes in through [RecipeTextWords].
 */
object RecipeText {

    /**
     * [ingredients] are the lines as the person wrote them (raw text, in order); [perServing] is
     * one serving's macros, each printed half-up to a whole number.
     */
    fun text(
        title: String,
        servings: Double,
        ingredients: List<String>,
        steps: List<String>,
        perServing: RecipeNutrition?,
        words: RecipeTextWords = RecipeTextWords()
    ): String {
        val out = mutableListOf(title, servingsLabel(servings, words))
        if (ingredients.isNotEmpty()) {
            out += ""
            out += words.ingredients
            ingredients.forEach { out += "- $it" }
        }
        if (steps.isNotEmpty()) {
            out += ""
            out += words.steps
            steps.forEachIndexed { i, step -> out += "${i + 1}. $step" }
        }
        if (perServing != null && macrosSet(perServing)) {
            val n = { v: Double -> DecimalText.rounded(v, 0) }
            out += ""
            out += words.perServing(
                n(perServing.calories), n(perServing.proteinG), n(perServing.carbsG), n(perServing.fatG)
            )
        }
        return out.joinToString("\n")
    }

    /** "1 serving", else "2.5 servings": iOS `CookFormat.servingsLabel`, through [trimZeros]. */
    private fun servingsLabel(value: Double, words: RecipeTextWords) =
        if (value == 1.0) words.oneServing else words.servings(value.trimZeros())

    private fun macrosSet(m: RecipeNutrition) =
        m.calories != 0.0 || m.proteinG != 0.0 || m.carbsG != 0.0 || m.fatG != 0.0
}

/**
 * The shopping list as plain text, for Share and Print (spec section 1.5):
 *
 * ```
 * Shopping list
 * Produce
 *   [ ] Spinach, 300 g
 *   [x] Lemons, 2
 *       note: unwaxed
 * ```
 *
 * Each line is `[ ]` or `[x]`, the name, then `, ` and the amounts ([ShoppingAmountFormat]) with
 * any text that never parsed appended after them, joined with " + " -- except unparsed text equal
 * to the line's name (trimmed, in any case), which is not printed twice. A note sits on its own line
 * under it. Grouped, each section's aisle is a heading and the lines are indented; ungrouped,
 * there are no headings and no indent. An empty section is skipped, and there is no trailing
 * newline. Aisles are **given** to it, never matched here, so the fixture does not depend on any
 * keyword table. Pinned by dugcanlift-kit's `shopping-text-cases.json`.
 *
 * There is no list aggregator in the kit: each Android app builds its own [Section]s.
 */
object ShoppingListText {

    /**
     * One line of the list. [amounts] is unit to unrounded total, keyed as [IngredientParser]
     * keys it (a count under [IngredientParser.COUNT_UNIT]); [unparsed] is the raw text of lines
     * that never parsed.
     */
    data class Line(
        val name: String,
        val amounts: Map<String, Double> = emptyMap(),
        val unparsed: List<String> = emptyList(),
        val checked: Boolean = false,
        val note: String? = null
    )

    /** One aisle's lines. [aisle] is the heading when grouped, and unread when not. */
    data class Section(val aisle: String?, val lines: List<Line>)

    fun text(sections: List<Section>, grouped: Boolean, words: ShoppingTextWords = ShoppingTextWords()): String {
        val out = mutableListOf(words.title)
        val indent = if (grouped) "  " else ""
        for (section in sections) {
            if (section.lines.isEmpty()) continue
            // A null aisle while grouped prints an empty heading, as the JS reference's join does.
            if (grouped) out += section.aisle ?: ""
            for (line in section.lines) {
                // Unparsed text that only repeats the line's own name is not printed again: a
                // line that never parsed is named by its raw text, and "salt to taste, salt to
                // taste" says nothing twice.
                val name = folded(line.name)
                val parts = buildList {
                    if (line.amounts.isNotEmpty()) add(ShoppingAmountFormat.label(line.amounts))
                    addAll(line.unparsed.filter { folded(it) != name })
                }.joinToString(" + ")
                val box = if (line.checked) "[x]" else "[ ]"
                out += "$indent$box ${line.name}" + (if (parts.isNotEmpty()) ", $parts" else "")
                if (!line.note.isNullOrEmpty()) out += "$indent    ${words.note(line.note)}"
            }
        }
        return out.joinToString("\n")
    }

    /** The JS reference's `t.trim().toLowerCase()`. */
    private fun folded(text: String): String = text.trim().lowercase(Locale.ROOT)
}
