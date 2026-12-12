package com.dugcanlift.kit

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The `words` seam. The shared fixtures already hold every default to the English (their tests
 * pass no words); what is held here is that a caller's words replace every English word the
 * function writes, and nothing else: numbers, units, order and punctuation are the kit's.
 *
 * The Spanish below is only test text, shaped like an app's `values-es`.
 */
class WordsTest {

    @Test
    fun `cook mode's step label takes the caller's words`() {
        val words = CookModeWords(step = { number, count -> "Paso $number de $count" })
        val mode = CookMode(listOf("a", "b"), 2.0).next()
        assertEquals("Paso 2 de 2", mode.stepLabel(words))
        assertEquals("Step 2 of 2", mode.stepLabel)
        assertEquals("", CookMode(emptyList(), 2.0).stepLabel(words))
    }

    @Test
    fun `a shared recipe's headings take the caller's words`() {
        val words = RecipeTextWords(
            oneServing = "1 porción",
            servings = { "$it porciones" },
            ingredients = "Ingredientes",
            steps = "Pasos",
            perServing = { kcal, p, c, f -> "Por porción: $kcal kcal, $p g P, $c g C, $f g G" }
        )
        assertEquals(
            "Arroz\n2.5 porciones\n\nIngredientes\n- 600 g rice\n\nPasos\n1. Cook.\n\nPor porción: 520 kcal, 39 g P, 44 g C, 18 g G",
            RecipeText.text(
                "Arroz", 2.5, listOf("600 g rice"), listOf("Cook."),
                RecipeNutrition(calories = 520.0, proteinG = 39.0, carbsG = 44.0, fatG = 18.0), words
            )
        )
        assertEquals("Arroz\n1 porción", RecipeText.text("Arroz", 1.0, emptyList(), emptyList(), null, words))
    }

    @Test
    fun `a shared shopping list's heading and note take the caller's words`() {
        val words = ShoppingTextWords(title = "Lista de compras", note = { "nota: $it" })
        val line = ShoppingListText.Line("Lemons", mapOf(IngredientParser.COUNT_UNIT to 2.0), note = "unwaxed")
        assertEquals(
            "Lista de compras\n[ ] Lemons, 2\n    nota: unwaxed",
            ShoppingListText.text(listOf(ShoppingListText.Section(null, listOf(line))), false, words)
        )
    }

    private val deload = DeloadWords(
        twoNames = { a, b -> "$a y $b" },
        threeNames = { a, b, c -> "$a, $b y $c" },
        moreNames = { a, b, more -> "$a, $b y $more más" },
        stalled = { names, sessions -> "$names: $sessions sesiones." },
        explainer = "Explicación.",
        sets = { if (it == 1) "1 serie" else "$it series" },
        line = { weight, sets, reps, from -> "Ligera: $weight, $sets de $reps, menos que $from." }
    )

    @Test
    fun `the lighter week takes the caller's words`() {
        val lifts = listOf("A", "B").map { name ->
            DeloadRule.Lift(name, (1..4).map { DeloadRule.Session("2026-12-0${10 - it}", 100.0) })
        }
        assertEquals(
            listOf("A y B: 3 sesiones.", "Explicación."),
            DeloadRule.suggestion(lifts, "2026-12-10", null, null, deload)?.lines
        )
        assertEquals("A, B y C", DeloadRule.names(listOf("A", "B", "C"), deload))
        assertEquals("A, B y 2 más", DeloadRule.names(listOf("A", "B", "C", "D"), deload))
        assertEquals("Ligera: 165 lb, 1 serie de 8, menos que 185 lb.", DeloadRule.line(165.0, 185.0, 1, 8, "lb", deload))
        assertEquals("Ligera: 165 lb, 2 series de 8, menos que 185 lb.", DeloadRule.line(165.0, 185.0, 2, 8, "lb", deload))
    }

    @Test
    fun `new bests take the caller's words`() {
        val words = PersonalBestsWords(
            heaviest = { now, was -> "Peso $now ($was)" },
            mostReps = { now, was -> "Reps $now ($was)" },
            mostRepsAt = { weight, now, was -> "Reps con $weight: $now ($was)" },
            mostVolume = { now, was -> "Volumen $now ($was)" }
        )
        val lift = PersonalBests.Lift(
            "Bench",
            today = listOf(PersonalBests.LoggedSet(200.0, 5), PersonalBests.LoggedSet(185.0, 8)),
            earlierDays = listOf(listOf(PersonalBests.LoggedSet(185.0, 6)))
        )
        assertEquals(
            listOf("Peso 200 lb (185 lb)", "Reps con 185 lb: 8 (6)", "Volumen 2,480 lb (1,110 lb)"),
            PersonalBests.results(listOf(lift), "lb", words).single().lines
        )
        val bodyweight = PersonalBests.Lift(
            "Pull up",
            today = listOf(PersonalBests.LoggedSet(0.0, 9)),
            earlierDays = listOf(listOf(PersonalBests.LoggedSet(0.0, 7)))
        )
        assertEquals(listOf("Reps 9 (7)"), PersonalBests.results(listOf(bodyweight), "lb", words).single().lines)
    }

    @Test
    fun `the warm-up line takes the caller's words`() {
        val words = WarmupWords(line = { working, list -> "Calentamiento $working: $list" })
        assertEquals(
            "Calentamiento 225 lb: 45 x 10 · 95 x 5",
            WarmupRamp.line(listOf(WarmupRamp.Step(45.0, 10), WarmupRamp.Step(95.0, 5)), 225.0, "lb", words)
        )
    }

    @Test
    fun `day totals take the caller's words`() {
        val words = PlanDayTotalsWords(
            of = { total, goal -> "$total de $goal" },
            fromMeals = { covered, meals -> "de $covered de $meals comidas" },
            macros = { p, c, f -> "P $p · C $c · G $f" }
        )
        val meal = PlanDayTotals.Figures(1640.0, 120.0, 150.0, 55.0)
        assertEquals(
            listOf("1640 de 1748 kcal · de 1 de 2 comidas", "P 120 de 160 g · C 150 de 167 g · G 55 de 49 g"),
            PlanDayTotals.lines(listOf(meal, null), PlanDayTotals.Figures(1748.0, 160.0, 167.0, 49.0), words)
        )
        assertEquals(listOf("1640 kcal", "P 120 g · C 150 g · G 55 g"), PlanDayTotals.lines(listOf(meal), null, words))
    }

    @Test
    fun `fill my week takes the caller's words`() {
        val words = FillWeekWords(
            suggested = { meals, days -> "S $meals $days" },
            allPlanned = "Todo",
            nothing = "Nada",
            leftNoRecipe = { "sin receta $it" },
            leftGoalReached = { "objetivo $it" },
            withoutMacros = { "sin macros $it" },
            daysSkipped = { "omitidos $it" }
        )
        val result = FillWeek.Result(
            picks = listOf(FillWeek.Pick("2026-12-07", "lunch", "a", 1.0), FillWeek.Pick("2026-12-07", "dinner", "b", 1.0)),
            slotsAsked = 9, leftNoRecipe = 1, leftGoalReached = 2, recipesWithoutMacros = 3, daysSkipped = 4
        )
        assertEquals(
            listOf("S 2 1", "sin receta 1", "objetivo 2", "sin macros 3", "omitidos 4"),
            FillWeek.summary(result, words)
        )
        assertEquals(listOf("Todo"), FillWeek.summary(FillWeek.Result(), words))
        assertEquals(listOf("Nada"), FillWeek.summary(FillWeek.Result(slotsAsked = 1), words))
    }

    private val dough = DoughWords(
        styleName = { "estilo ${it.id}" },
        yeastName = { "levadura ${it.id}" },
        fermentationName = { "nombre ${it.id}" },
        fermentationLine = { "línea ${it.id}" },
        fermentationStep = { "paso ${it.id}" },
        flour = "Harina",
        water = "Agua",
        salt = "Sal",
        oliveOil = "Aceite",
        sugar = "Azúcar",
        pieces = { "$it piezas" },
        summary = { pieces, each, total -> "$pieces · $each · $total" },
        recipeTitle = { style, pieces, piece -> "Masa $style, $pieces × $piece" },
        mix = "Mezclar.",
        knead = "Amasar.",
        divide = { "Dividir en $it." },
        shapeOne = "Formar.",
        bake = "Hornear."
    )

    @Test
    fun `dough takes the caller's words`() {
        val input = DoughInput(DoughStyles.style("newYork")!!, pieces = 3, pieceGrams = 503.0)
        assertEquals(
            listOf("Harina", "Agua", "Sal", "levadura instant", "Aceite", "Azúcar"),
            DoughFormula.rows(input, dough).map { it.name }
        )
        assertEquals("Masa estilo newYork, 3 × 503 g", DoughFormula.recipeTitle(input, DoughUnit.GRAMS, dough))
        assertEquals("3 piezas · 503 g · 1,509 g", DoughFormula.summary(input, DoughUnit.GRAMS, dough))
        val text = DoughFormula.text(input, DoughUnit.GRAMS, dough).lines()
        assertEquals("Masa estilo newYork, 3 × 503 g", text.first())
        assertEquals("línea sameDay", text.last())
        assertEquals(
            listOf("Mezclar.", "Amasar.", "Dividir en 3.", "paso sameDay", "Hornear."),
            DoughFormula.steps(input, dough)
        )
        assertEquals("Formar.", DoughFormula.steps(input.copy(pieces = 1), dough)[2])
    }

    @Test
    fun `a saved dough's ingredient lines stay English for the parser`() {
        val input = DoughInput(DoughStyles.style("newYork")!!, pieces = 3, pieceGrams = 503.0)
        assertEquals(
            DoughFormula.rows(input).map { it.ingredient },
            DoughFormula.rows(input, dough).map { it.ingredient }
        )
        assertEquals(
            listOf("bread flour", "water", "salt", "instant dry yeast", "olive oil", "sugar"),
            DoughFormula.recipeLines(input).map { IngredientParser.parse(it).item }
        )
    }
}
