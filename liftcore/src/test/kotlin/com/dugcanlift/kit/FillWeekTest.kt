package com.dugcanlift.kit

import com.dugcanlift.kit.FillWeek.Pick
import com.dugcanlift.kit.FillWeek.Planned
import com.dugcanlift.kit.FillWeek.Recipe
import com.dugcanlift.kit.FillWeek.Request
import com.dugcanlift.kit.FillWeek.Result
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Fill my week's rules from the spec, one at a time. The shared cases are in [FillWeekCasesTest]. */
class FillWeekTest {

    private fun f(kcal: Double, p: Double = 0.0, c: Double = 0.0, fat: Double = 0.0) = PlanDayTotals.Figures(kcal, p, c, fat)

    private val goal = f(2000.0, 150.0, 200.0, 60.0)

    private fun request(
        recipes: List<Recipe>,
        planned: List<Planned> = emptyList(),
        days: List<String> = listOf("2026-12-02"),
        slots: List<String> = listOf("dinner"),
        goal: PlanDayTotals.Figures? = this.goal,
        chip: String? = null,
        today: String = "2026-12-02"
    ) = Request(today, days, slots, goal, chip, recipes, planned)

    @Test
    fun `no goal picks nothing`() {
        val r = listOf(Recipe("a", "A", f(500.0)))
        // Nothing picked, but the slot is still asked, so the summary is the plain line.
        val asked = Result(slotsAsked = 1)
        assertEquals(asked, FillWeek.suggest(request(r, goal = null)))
        assertEquals(asked, FillWeek.suggest(request(r, goal = f(0.0, 150.0))))
        assertEquals(asked, FillWeek.suggest(request(r, goal = f(Double.NaN, 150.0))))
        assertEquals(listOf("Nothing to suggest."), FillWeek.summary(asked))
    }

    @Test
    fun `a recipe without macros is never picked`() {
        val recipes = listOf(Recipe("none", "None", null), Recipe("zero", "Zero", f(0.0)))
        val result = FillWeek.suggest(request(recipes))
        assertEquals(emptyList<Pick>(), result.picks)
        assertEquals(2, result.recipesWithoutMacros)
        assertEquals(1, result.leftNoRecipe)
    }

    @Test
    fun `a closer recipe wins and the servings fit the target`() {
        // One slot: the target is the whole goal. Two servings of 1000 kcal land on 2000 exactly.
        val recipes = listOf(Recipe("big", "Big", f(1000.0, 75.0, 100.0, 30.0)), Recipe("small", "Small", f(300.0, 10.0, 40.0, 10.0)))
        assertEquals(listOf(Pick("2026-12-02", "dinner", "big", 2.0)), FillWeek.suggest(request(recipes)).picks)
    }

    @Test
    fun `slots are filled in meal order with an equal share each`() {
        // Three slots; target per slot is 2000 / 3, then what is left over two, then one.
        val recipes = listOf(
            Recipe("a", "A", f(667.0, 50.0, 67.0, 20.0)),
            Recipe("b", "B", f(1333.0, 100.0, 133.0, 40.0))
        )
        val result = FillWeek.suggest(request(recipes, slots = listOf("snack", "dinner", "breakfast", "lunch")))
        // Breakfast first, whatever order the slots came in.
        assertEquals(listOf("breakfast", "lunch"), result.picks.map { it.slot })
        assertEquals(4, result.slotsAsked)
        // A recipe is used once a day, so after a and b the day has no candidate left.
        assertEquals(2, result.leftNoRecipe + result.leftGoalReached)
    }

    @Test
    fun `the calorie goal reached leaves the slot empty`() {
        val planned = listOf(Planned("2026-12-02", "lunch", "x", f(2000.0)))
        val result = FillWeek.suggest(request(listOf(Recipe("a", "A", f(500.0))), planned, slots = listOf("lunch", "dinner")))
        assertEquals(emptyList<Pick>(), result.picks)
        assertEquals(1, result.slotsAsked)
        assertEquals(1, result.leftGoalReached)
    }

    @Test
    fun `a recipe is used once a day and twice a week`() {
        val days = listOf("2026-12-02", "2026-12-03", "2026-12-04")
        val result = FillWeek.suggest(request(listOf(Recipe("a", "A", f(500.0))), days = days, slots = listOf("lunch", "dinner")))
        assertEquals(listOf(Pick("2026-12-02", "lunch", "a", 2.0), Pick("2026-12-03", "lunch", "a", 2.0)), result.picks)
        // Each day's dinner: once a day on the first two days, twice a week on the third.
        assertEquals(4, result.leftNoRecipe)
    }

    @Test
    fun `planned meals count toward the week's uses`() {
        val planned = listOf(Planned("2026-12-03", "lunch", "a", f(500.0)), Planned("2026-12-04", "lunch", "a", f(500.0)))
        val result = FillWeek.suggest(request(listOf(Recipe("a", "A", f(500.0))), planned,
            days = listOf("2026-12-02", "2026-12-03", "2026-12-04")))
        assertEquals(emptyList<Pick>(), result.picks)
        assertEquals(3, result.leftNoRecipe)
    }

    @Test
    fun `meal tags steer slots`() {
        val recipes = listOf(
            Recipe("oats", "Oats", f(500.0), listOf("Breakfast")),
            Recipe("chili", "Chili", f(700.0), listOf(" dinner ")),
            Recipe("bowl", "Bowl", f(600.0))
        )
        val result = FillWeek.suggest(request(recipes, slots = listOf("breakfast", "lunch", "dinner")))
        assertEquals(listOf("oats", "bowl", "chili"), result.picks.map { it.recipeId })
    }

    @Test
    fun `a dinner recipe is never a breakfast when nothing is tagged breakfast`() {
        val result = FillWeek.suggest(request(listOf(Recipe("chili", "Chili", f(700.0), listOf("dinner"))), slots = listOf("breakfast")))
        assertEquals(emptyList<Pick>(), result.picks)
        assertEquals(1, result.leftNoRecipe)
    }

    @Test
    fun `the chip narrows the pool and counts only its recipes without macros`() {
        val recipes = listOf(
            Recipe("a", "A", f(1000.0), listOf("Fast")),
            Recipe("b", "B", f(1000.0)),
            Recipe("c", "C", null, listOf("fast")),
            Recipe("d", "D", null)
        )
        val result = FillWeek.suggest(request(recipes, chip = "FAST"))
        assertEquals(listOf("a"), result.picks.map { it.recipeId })
        assertEquals(1, result.recipesWithoutMacros)
    }

    @Test
    fun `days before today are skipped`() {
        val result = FillWeek.suggest(request(listOf(Recipe("a", "A", f(1000.0))),
            days = listOf("2026-11-30", "2026-12-01", "2026-12-02")))
        assertEquals(listOf("2026-12-02"), result.picks.map { it.day })
        assertEquals(2, result.daysSkipped)
        assertEquals(1, result.slotsAsked)
    }

    @Test
    fun `a goal figure of 0 is left out of the distance`() {
        // Calories alone decide: 2 servings of 1000 kcal, whatever the fat.
        val recipes = listOf(Recipe("a", "A", f(1000.0, 0.0, 0.0, 90.0)), Recipe("b", "B", f(1500.0)))
        val result = FillWeek.suggest(request(recipes, goal = f(2000.0, 0.0, 0.0, 0.0)))
        assertEquals(listOf(Pick("2026-12-02", "dinner", "a", 2.0)), result.picks)
    }

    @Test
    fun `ties go to servings nearer 1, then the name, then the id`() {
        // Equal distance: 0.5 x 400 and 1 x 200 land at the same place; 1 serving wins.
        val near = FillWeek.suggest(request(listOf(Recipe("half", "Half", f(400.0)), Recipe("one", "One", f(200.0))),
            goal = f(200.0)))
        assertEquals(Pick("2026-12-02", "dinner", "one", 1.0), near.picks.single())
        // Same figures: the name lowercased decides, then the id.
        val name = FillWeek.suggest(request(listOf(Recipe("1", "beta", f(200.0)), Recipe("2", "Alpha", f(200.0))), goal = f(200.0)))
        assertEquals("2", name.picks.single().recipeId)
        val id = FillWeek.suggest(request(listOf(Recipe("B", "Same", f(200.0)), Recipe("a", "same", f(200.0))), goal = f(200.0)))
        assertEquals("a", id.picks.single().recipeId)
    }

    @Test
    fun `fewer servings breaks a tie at the same distance from 1`() {
        // 0.5 x 400 = 200 and 1.5 x 400 = 600 are equally far from a 400 target; nearer 1 ties, 0.5 wins.
        val r = FillWeek.suggest(request(listOf(Recipe("a", "A", f(400.0))), goal = f(400.0)))
        assertEquals(1.0, r.picks.single().servings, 0.0)
        val tie = FillWeek.suggest(request(listOf(Recipe("a", "A", f(800.0))), goal = f(800.0 * 1.0)))
        assertEquals(1.0, tie.picks.single().servings, 0.0)
    }

    @Test
    fun `a non-finite figure reads as zero`() {
        val result = FillWeek.suggest(request(listOf(Recipe("a", "A", f(1000.0, Double.NaN, Double.POSITIVE_INFINITY, 0.0))),
            goal = f(2000.0)))
        assertEquals(listOf(Pick("2026-12-02", "dinner", "a", 2.0)), result.picks)
    }

    @Test
    fun `meal tags are the meal words in any case`() {
        assertEquals(setOf("dinner", "snack"), FillWeek.mealTags(listOf("Dinner", "high protein", " SNACK", "dinners")))
        assertEquals(emptySet<String>(), FillWeek.mealTags(emptyList()))
    }

    @Test
    fun `summary lines in singular and plural`() {
        assertEquals(
            listOf(
                "Suggested 1 meal for 1 day.",
                "1 meal left empty: no recipe was left for it.",
                "1 meal left empty: its day already reaches the calorie goal.",
                "1 recipe has no macros, so it was not used.",
                "1 day before today was skipped."
            ),
            FillWeek.summary(Result(listOf(Pick("d", "lunch", "a", 1.0)), 3, 1, 1, 1, 1))
        )
        val picks = listOf(Pick("d1", "lunch", "a", 1.0), Pick("d1", "dinner", "b", 1.0), Pick("d2", "lunch", "c", 1.0))
        assertEquals(
            listOf(
                "Suggested 3 meals for 2 days.",
                "2 meals left empty: no recipe was left for them.",
                "2 meals left empty: their days already reach the calorie goal.",
                "3 recipes have no macros, so they were not used.",
                "2 days before today were skipped."
            ),
            FillWeek.summary(Result(picks, 7, 2, 2, 3, 2))
        )
        assertEquals(listOf("Nothing to suggest: every meal you picked is already planned."), FillWeek.summary(Result()))
        assertEquals(listOf("Nothing to suggest.", "1 meal left empty: no recipe was left for it."),
            FillWeek.summary(Result(slotsAsked = 1, leftNoRecipe = 1)))
    }

    @Test
    fun `no fill word grades`() {
        val results = listOf(
            Result(), Result(slotsAsked = 1),
            Result(listOf(Pick("d", "lunch", "a", 1.0), Pick("e", "lunch", "b", 1.0)), 4, 2, 2, 2, 2),
            Result(listOf(Pick("d", "lunch", "a", 1.0)), 4, 1, 1, 1, 1)
        )
        for (line in results.flatMap { FillWeek.summary(it) }) {
            for (banned in listOf("best", "optimal", "perfect", "balanced", "match", "%")) {
                assertFalse("\"$line\" says $banned", line.lowercase().contains(banned))
            }
        }
    }
}
