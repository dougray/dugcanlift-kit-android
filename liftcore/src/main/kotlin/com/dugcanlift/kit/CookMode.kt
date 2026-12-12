package com.dugcanlift.kit

/**
 * One line of a recipe for [CookMode.ingredientLines]. It is the kit's own [RecipeIngredient], so
 * an app that already holds those passes them straight in, and `IngredientLine(qty = …, unit = …,
 * item = …, rawText = …)` (plan 2's spelling) builds one by name.
 */
typealias IngredientLine = RecipeIngredient

/**
 * Cook mode's rules: one step per screen, "Step 3 of 8", Back and Next, and the ingredients scaled
 * to the servings the person sets in the Ingredients sheet. The Kotlin twin of the iOS kit's
 * `CookMode`; LIFT web and Coach web carry `cook/web/cook-mode.js`. No view in it, so the paging and
 * the scaling are tested here rather than in four screens.
 *
 * A value: [next], [back] and [stepServings] return the new state and leave this one alone, so a
 * Compose screen holds it as `var mode by remember { mutableStateOf(CookMode(…)) }` and writes
 * `mode = mode.next()`.
 *
 * - Blank steps (the parser's whitespace set) are dropped; the rest are shown as written.
 * - Next stops at the last step and Back at the first: no wrap.
 * - Servings start at the recipe's own (at least 1); 0, a negative, a missing (NaN) or a
 *   sentinel servings below [MIN_RECIPE_SERVINGS] reads as 1, so a factor is never a division by zero. The stepper moves by 1 and never goes
 *   below 1.
 * - A line with an item and a finite quantity reads its quantity times [factor] (the shared
 *   `trimZeros` rule), its unit with the count sentinel dropped, then its item. Any other line is
 *   its raw text, unchanged. **Numbers inside step text never scale**: a step is text, and
 *   "bake 20 minutes at 400" for twice the people is still 20 minutes at 400.
 */
data class CookMode private constructor(
    /** The recipe's steps, blank ones dropped. */
    val steps: List<String>,
    /** The recipe's own servings, 1 when it had none. What [factor] divides by. */
    val recipeServings: Double,
    /** The step on screen, 0-based. */
    val index: Int,
    /** The servings the Ingredients sheet's stepper shows. */
    val servings: Double
) {
    constructor(steps: List<String>, recipeServings: Double?) : this(
        steps = steps.filter { IngredientParser.trimmedOfWhitespace(it).isNotEmpty() },
        recipeServings = baseServings(recipeServings),
        index = 0,
        servings = maxOf(MIN_SERVINGS, baseServings(recipeServings))
    )

    val hasSteps: Boolean get() = steps.isNotEmpty()
    val canGoBack: Boolean get() = index > 0
    val canGoNext: Boolean get() = index < steps.size - 1

    /** The step on screen, or null when the recipe has no steps ([NO_STEPS] then). */
    val currentStep: String? get() = steps.getOrNull(index)

    /** "Step 3 of 8"; empty when there are no steps. */
    val stepLabel: String get() = stepLabel(CookModeWords())

    /** [stepLabel] in the caller's [words]. */
    fun stepLabel(words: CookModeWords): String = if (hasSteps) words.step(index + 1, steps.size) else ""

    /** servings ÷ recipe servings. */
    val factor: Double get() = servings / recipeServings

    fun next(): CookMode = if (canGoNext) copy(index = index + 1) else this

    fun back(): CookMode = if (canGoBack) copy(index = index - 1) else this

    /** Moves to [index], clamped to the steps (a pager's swipe lands here). */
    fun goTo(index: Int): CookMode =
        if (!hasSteps) this else copy(index = index.coerceIn(0, steps.size - 1))

    /** The stepper: by [delta] (±1 on every build), never below 1. */
    fun stepServings(delta: Double): CookMode {
        val moved = servings + delta
        return copy(servings = if (moved >= MIN_SERVINGS) moved else MIN_SERVINGS)
    }

    /** Each ingredient as the sheet shows it, scaled by [factor], in the recipe's order. */
    fun ingredientLines(ingredients: List<RecipeIngredient>): List<String> =
        ingredients.map { line ->
            val item = line.item
            val qty = line.qty
            if (item == null || qty == null || !qty.isFinite()) return@map line.rawText
            val unit = line.unit?.takeUnless { it.isEmpty() || it == IngredientParser.COUNT_UNIT }?.let { " $it" } ?: ""
            "${(qty * factor).trimZeros()}$unit $item"
        }

    companion object {
        const val NO_STEPS = "This recipe has no steps yet."
        const val MIN_SERVINGS = 1.0
        const val SERVINGS_STEP = 1.0

        /**
         * Below this a recipe's servings is not a count: the iOS kit stores a recipe saved with
         * blank servings as `ShoppingList`'s 0.0001 sentinel, and a backup can carry it here.
         * Scaling by it read "40000 cup rice". Such a recipe reads as 1, as 0 does, in both kits.
         */
        const val MIN_RECIPE_SERVINGS = 0.001

        private fun baseServings(servings: Double?): Double =
            if (servings != null && servings.isFinite() && servings >= MIN_RECIPE_SERVINGS) servings else 1.0
    }
}
