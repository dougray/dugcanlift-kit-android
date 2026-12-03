package com.dugcanlift.kit

/**
 * Fill my week: a plain, greedy, one-pass search over the person's own recipes toward a day's goal,
 * and the summary lines the review opens with. No randomness: every Cook build gives the same picks
 * for the same input. The Kotlin twin of the iOS kit's `FillWeek` and the web's
 * `cook/web/fill-week.js` (`LiftFillWeek`); all three are checked against dugcanlift-kit's
 * `data/fill-week-cases.json`. Spec: LIFT superproject
 * `docs/superpowers/specs/2026-12-02-cook-fill-week-drag-collections-duplicate-design.md`, "19".
 *
 * It ranks recipes, never the person: nothing here says "best", grades a day or books anything.
 * A recipe without macros is counted and never picked, never read as zero.
 */
object FillWeek {

    /** The meal slots, in the order a day is filled. A tag equal to one (any case) steers a recipe. */
    val MEAL_WORDS = listOf("breakfast", "lunch", "dinner", "snack")

    /** The servings the search tries for each recipe. The review's menu goes further. */
    val SERVING_STEPS = listOf(0.5, 1.0, 1.5, 2.0)

    /** A recipe is used at most this many times in the week, planned meals included. */
    const val MAX_USES_PER_WEEK = 2

    /** A recipe in the library: per-serving figures, or null when it has no macros. */
    data class Recipe(
        val id: String,
        val name: String,
        val perServing: PlanDayTotals.Figures?,
        val tags: List<String> = emptyList()
    )

    /** A meal already in the plan: its figures as booked (scaled), or null when it has none. */
    data class Planned(
        val day: String,
        val slot: String,
        val recipeId: String,
        val figures: PlanDayTotals.Figures?
    )

    data class Request(
        /** Today's day key; a day before it is skipped. Day keys compare as strings. */
        val today: String,
        /** The plan's days, in order. */
        val days: List<String>,
        /** The chosen slots, a subset of [MEAL_WORDS]. */
        val slots: List<String>,
        val goal: PlanDayTotals.Figures?,
        /** The selected tag chip, or null for All. */
        val chip: String?,
        val recipes: List<Recipe>,
        val planned: List<Planned>
    )

    data class Pick(val day: String, val slot: String, val recipeId: String, val servings: Double)

    data class Result(
        /** In day then slot order. */
        val picks: List<Pick> = emptyList(),
        /** Chosen slots with no planned meal, on days not skipped. */
        val slotsAsked: Int = 0,
        val leftNoRecipe: Int = 0,
        val leftGoalReached: Int = 0,
        /** Recipes that pass the chip but have no macros (or the all-zero shape). */
        val recipesWithoutMacros: Int = 0,
        /** Days before today. */
        val daysSkipped: Int = 0
    )

    /** The [MEAL_WORDS] among [tags], ignoring case (tags trimmed as [RecipeTags] trims them). */
    fun mealTags(tags: List<String>): Set<String> =
        RecipeTags.normalize(tags).map { it.lowercase() }.filterTo(LinkedHashSet()) { it in MEAL_WORDS }

    fun suggest(request: Request): Result {
        // Rule 1: no goal, nothing picked. The days, the slots asked and the recipes without
        // macros are still counted, so the summary says what there was to fill.
        val goal = request.goal?.takeIf { finite(it.calories) > 0.0 }

        // Rule 2: the pool.
        val passing = request.recipes.filter { RecipeTags.matches(it.tags, request.chip) }
        val pool = passing.filter { PlanDayTotals.hasNutrition(it.perServing) }
        val withoutMacros = passing.size - pool.size

        // Rule 3: meal tags.
        val tagsOf = pool.associate { it.id to mealTags(it.tags) }
        fun eligible(slot: String): List<Recipe> {
            val tagged = pool.filter { slot in tagsOf.getValue(it.id) }
            return if (tagged.isNotEmpty()) tagged else pool.filter { tagsOf.getValue(it.id).isEmpty() }
        }

        val dayKeys = request.days.toSet()
        val uses = HashMap<String, Int>()
        for (p in request.planned) if (p.day in dayKeys) uses[p.recipeId] = (uses[p.recipeId] ?: 0) + 1

        val chosen = MEAL_WORDS.filter { it in request.slots }
        val goalFigures = goal?.let(::figuresOf)
        val picks = ArrayList<Pick>()
        var slotsAsked = 0
        var leftNoRecipe = 0
        var leftGoalReached = 0
        var daysSkipped = 0

        for (day in request.days) {
            // Rule 4: a day before today.
            if (day < request.today) {
                daysSkipped++
                continue
            }
            val plannedToday = request.planned.filter { it.day == day }
            // Rule 5: the day's empty slots.
            val empty = chosen.filter { slot -> plannedToday.none { it.slot == slot } }
            slotsAsked += empty.size
            if (goalFigures == null) continue

            // Rule 6: the running total, in slot order then input order.
            val running = DoubleArray(4)
            val inSlotOrder = plannedToday.withIndex()
                .sortedWith(compareBy({ slotIndex(it.value.slot) }, { it.index }))
                .map { it.value }
            for (p in inSlotOrder) {
                if (!PlanDayTotals.hasNutrition(p.figures)) continue
                val f = figuresOf(p.figures!!)
                for (i in 0 until 4) running[i] += f[i]
            }
            val onDay = plannedToday.mapTo(HashSet()) { it.recipeId }

            for ((index, slot) in empty.withIndex()) {
                // Rule 7: the calorie goal reached.
                if (running[0] >= goalFigures[0]) {
                    leftGoalReached++
                    continue
                }
                // Rule 8: candidates.
                val candidates = eligible(slot).filter { it.id !in onDay && (uses[it.id] ?: 0) < MAX_USES_PER_WEEK }
                if (candidates.isEmpty()) {
                    leftNoRecipe++
                    continue
                }
                // Rule 9: an equal share of what is left of the day.
                val k = (empty.size - index).toDouble()
                val target = DoubleArray(4) { (goalFigures[it] - running[it]) / k }

                // Rules 10 and 11.
                var best: Choice? = null
                for (recipe in candidates) {
                    val per = figuresOf(recipe.perServing!!)
                    val used = uses[recipe.id] ?: 0
                    for (servings in SERVING_STEPS) {
                        var d = 0.0
                        for (i in 0 until 4) {
                            if (goalFigures[i] <= 0.0) continue
                            val share = (servings * per[i] - target[i]) / goalFigures[i]
                            d += share * share
                        }
                        val choice = Choice(recipe, servings, d, used)
                        if (best == null || choice.beats(best)) best = choice
                    }
                }
                val pick = best!!
                picks += Pick(day, slot, pick.recipe.id, pick.servings)
                val per = figuresOf(pick.recipe.perServing!!)
                for (i in 0 until 4) running[i] += pick.servings * per[i]
                onDay += pick.recipe.id
                uses[pick.recipe.id] = pick.used + 1
            }
        }
        return Result(picks, slotsAsked, leftNoRecipe, leftGoalReached, withoutMacros, daysSkipped)
    }

    /** The review's opening lines, each only when its count is above 0. */
    fun summary(result: Result): List<String> {
        val lines = ArrayList<String>()
        val picks = result.picks.size
        if (picks > 0) {
            val days = result.picks.mapTo(HashSet()) { it.day }.size
            lines += "Suggested $picks ${plural(picks, "meal", "meals")} for $days ${plural(days, "day", "days")}."
        } else if (result.slotsAsked == 0) {
            lines += "Nothing to suggest: every meal you picked is already planned."
        } else {
            lines += "Nothing to suggest."
        }
        result.leftNoRecipe.let {
            if (it == 1) lines += "1 meal left empty: no recipe was left for it."
            else if (it > 1) lines += "$it meals left empty: no recipe was left for them."
        }
        result.leftGoalReached.let {
            if (it == 1) lines += "1 meal left empty: its day already reaches the calorie goal."
            else if (it > 1) lines += "$it meals left empty: their days already reach the calorie goal."
        }
        result.recipesWithoutMacros.let {
            if (it == 1) lines += "1 recipe has no macros, so it was not used."
            else if (it > 1) lines += "$it recipes have no macros, so they were not used."
        }
        result.daysSkipped.let {
            if (it == 1) lines += "1 day before today was skipped."
            else if (it > 1) lines += "$it days before today were skipped."
        }
        return lines
    }

    private class Choice(val recipe: Recipe, val servings: Double, val distance: Double, val used: Int) {
        /** Rule 11: smallest distance; then fewer uses, servings nearer 1, fewer servings, name, id. */
        fun beats(other: Choice): Boolean {
            if (distance != other.distance) return distance < other.distance
            if (used != other.used) return used < other.used
            val near = Math.abs(servings - 1.0)
            val otherNear = Math.abs(other.servings - 1.0)
            if (near != otherNear) return near < otherNear
            if (servings != other.servings) return servings < other.servings
            val byName = RecipeTags.compareCodePoints(recipe.name.lowercase(), other.recipe.name.lowercase())
            if (byName != 0) return byName < 0
            return RecipeTags.compareCodePoints(recipe.id.lowercase(), other.recipe.id.lowercase()) < 0
        }
    }

    private fun slotIndex(slot: String) = MEAL_WORDS.indexOf(slot).let { if (it < 0) MEAL_WORDS.size else it }

    private fun figuresOf(f: PlanDayTotals.Figures) =
        doubleArrayOf(finite(f.calories), finite(f.proteinG), finite(f.carbsG), finite(f.fatG))

    private fun finite(v: Double) = if (v.isFinite()) v else 0.0

    private fun plural(n: Int, one: String, many: String) = if (n == 1) one else many
}
