package com.dugcanlift.kit

/**
 * A planned day's calories, protein, carbs and fat: the two lines Cook → Plan shows under each
 * day's heading, measured against a goal when there is one.
 *
 * Checked against dugcanlift-kit's `data/plan-day-totals-cases.json`, the same hand-written cases
 * the iOS kit's `PlanDayTotals`, LIFT web and Coach web are checked against. Spec: LIFT
 * superproject `docs/superpowers/specs/2026-11-30-plan-day-totals-design.md`.
 *
 * It takes plain values rather than a planned meal, so LIFT (a meal's own scaled snapshot) and
 * Coach (the recipe's current figures times servings) both call it with the figures that meal is
 * logged or sent with.
 */
object PlanDayTotals {

    /** One meal's figures, already scaled by its servings or grams, or a goal. */
    data class Figures(
        val calories: Double,
        val proteinG: Double,
        val carbsG: Double,
        val fatG: Double
    ) {
        /**
         * A meal's figures from its nutrition times a factor: a recipe's per-serving figures times
         * the meal's servings, or 1 for nutrition that is already scaled. Fiber and the
         * tracked-only nutrients are not part of a day's totals.
         */
        constructor(nutrition: RecipeNutrition, scale: Double = 1.0) : this(
            calories = nutrition.calories * scale,
            proteinG = nutrition.proteinG * scale,
            carbsG = nutrition.carbsG * scale,
            fatG = nutrition.fatG * scale
        )
    }

    /**
     * Present, and not the all-zero "macros not set" shape. Fiber does not count, and a
     * non-finite figure reads as zero.
     */
    fun hasNutrition(f: Figures?): Boolean =
        f != null && listOf(f.calories, f.proteinG, f.carbsG, f.fatG).any { finite(it) != 0.0 }

    /**
     * Zero or two lines: nothing when no meal of the day has nutrition, otherwise
     *
     *     1640 of 1748 kcal · from 3 of 4 meals
     *     Protein 120 of 160 g · Carbs 150 of 167 g · Fat 55 of 49 g
     *
     * A meal without nutrition is never counted as zero: it is left out of the sums and the first
     * line says how many meals the totals cover. A missing goal, or one whose calories are not
     * above 0, is no goal, and the lines read totals only. Sums are unrounded; each number is
     * rounded once, last, half away from zero on its shortest decimal string, with no digit
     * grouping.
     */
    fun lines(meals: List<Figures?>, goal: Figures?, words: PlanDayTotalsWords = PlanDayTotalsWords()): List<String> {
        val covered = meals.filterNotNull().filter { hasNutrition(it) }
        if (covered.isEmpty()) return emptyList()
        val sum = Figures(
            calories = covered.fold(0.0) { t, m -> t + finite(m.calories) },
            proteinG = covered.fold(0.0) { t, m -> t + finite(m.proteinG) },
            carbsG = covered.fold(0.0) { t, m -> t + finite(m.carbsG) },
            fatG = covered.fold(0.0) { t, m -> t + finite(m.fatG) }
        )
        val usableGoal = goal?.takeIf { finite(it.calories) > 0 }

        fun of(figure: (Figures) -> Double, unit: String): String {
            val total = round(figure(sum))
            return if (usableGoal == null) "$total$unit" else words.of(total, "${round(figure(usableGoal))}$unit")
        }

        var first = of(Figures::calories, " kcal")
        if (covered.size < meals.size) first += " · ${words.fromMeals(covered.size, meals.size)}"
        return listOf(
            first,
            words.macros(of(Figures::proteinG, " g"), of(Figures::carbsG, " g"), of(Figures::fatG, " g"))
        )
    }

    private fun finite(v: Double) = if (v.isFinite()) v else 0.0

    private fun round(v: Double) = DecimalText.rounded(finite(v), 0)
}
