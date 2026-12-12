package com.dugcanlift.kit

/*
 * The words the kit puts on screen, one class per tool, each passed as an optional `words`
 * argument. `liftcore` is pure JVM and has no string table of its own, so an app that speaks
 * another language fills these from its own `strings.xml`.
 *
 * Every default is the English the shared fixtures pin, so a caller that passes nothing gets
 * exactly what it got before. A sentence with a number in it is a function, so the app can use
 * its platform's plural rules.
 *
 * Deliberately not here, because they are stored, parsed or sent rather than only read: a dough's
 * saved ingredient lines ([DoughFormula.recipeLines] is English in every language, as
 * [IngredientParser] reads it back), [CopyName]'s "copy" suffix, unit symbols, "RPE" and "RIR",
 * and every wire and backup value. [ShoppingAisle.title] and [TapeSite.label] stay English too:
 * they are plain names of an enum, so an app maps the enum to its own string.
 */

/** [CookMode]'s "Step 3 of 8". */
class CookModeWords(
    val step: (number: Int, count: Int) -> String = { number, count -> "Step $number of $count" }
)

/** [RecipeText]'s headings. [servings] is given the amount already written ("2.5"), never 1. */
class RecipeTextWords(
    val oneServing: String = "1 serving",
    val servings: (amount: String) -> String = { "$it servings" },
    val ingredients: String = "Ingredients",
    val steps: String = "Steps",
    val perServing: (calories: String, protein: String, carbs: String, fat: String) -> String =
        { calories, protein, carbs, fat ->
            "Per serving: $calories kcal, $protein g protein, $carbs g carbs, $fat g fat"
        }
)

/** [ShoppingListText]'s heading and note line. */
class ShoppingTextWords(
    val title: String = "Shopping list",
    val note: (text: String) -> String = { "note: $it" }
)

/**
 * [DeloadRule]'s card. [stalled]'s `names` is built by [twoNames], [threeNames] or [moreNames].
 * In [line], `weight` and `from` carry their unit ("165 lb") and `sets` is [sets]'s text.
 * The card's title is [DeloadRule.TITLE], which the kit never puts into a sentence.
 */
class DeloadWords(
    val twoNames: (first: String, second: String) -> String = { a, b -> "$a and $b" },
    val threeNames: (first: String, second: String, third: String) -> String = { a, b, c -> "$a, $b and $c" },
    val moreNames: (first: String, second: String, more: Int) -> String = { a, b, more -> "$a, $b and $more more" },
    val stalled: (names: String, sessions: Int) -> String = { names, sessions ->
        "$names haven't beaten their best in $sessions sessions."
    },
    val explainer: String = "A lighter week is about 10% less weight and half the sets, for 7 days.",
    val sets: (count: Int) -> String = { "$it ${if (it == 1) "set" else "sets"}" },
    val line: (weight: String, sets: String, reps: Int, from: String) -> String = { weight, sets, reps, from ->
        "Lighter week: $weight, $sets of $reps. About 10% under $from."
    }
)

/** [PersonalBests]' lines. A weight or volume arrives with its unit ("1,545 lb"). */
class PersonalBestsWords(
    val heaviest: (now: String, was: String) -> String = { now, was -> "Heaviest: $now (was $was)" },
    val mostReps: (now: Int, was: Int) -> String = { now, was -> "Most reps: $now (was $was)" },
    val mostRepsAt: (weight: String, now: Int, was: Int) -> String = { weight, now, was ->
        "Most reps at $weight: $now (was $was)"
    },
    val mostVolume: (now: String, was: String) -> String = { now, was -> "Most volume: $now (was $was)" }
)

/** [WarmupRamp]'s line: `working` with its unit, `list` the steps ("45 x 10 · 95 x 5"). */
class WarmupWords(
    val line: (working: String, list: String) -> String = { working, list -> "Warmups for $working: $list" }
)

/**
 * [PlanDayTotals]' two lines. [of] is "1640 of 1748 kcal", the goal arriving with its unit;
 * [macros] is given each of those, already written.
 */
class PlanDayTotalsWords(
    val of: (total: String, goal: String) -> String = { total, goal -> "$total of $goal" },
    val fromMeals: (covered: Int, meals: Int) -> String = { covered, meals -> "from $covered of $meals meals" },
    val macros: (protein: String, carbs: String, fat: String) -> String = { protein, carbs, fat ->
        "Protein $protein · Carbs $carbs · Fat $fat"
    }
)

/** [FillWeek.summary]'s lines. Each count is above 0 when its function is called. */
class FillWeekWords(
    val suggested: (meals: Int, days: Int) -> String = { meals, days ->
        "Suggested $meals ${if (meals == 1) "meal" else "meals"} for $days ${if (days == 1) "day" else "days"}."
    },
    val allPlanned: String = "Nothing to suggest: every meal you picked is already planned.",
    val nothing: String = "Nothing to suggest.",
    val leftNoRecipe: (count: Int) -> String = {
        if (it == 1) "1 meal left empty: no recipe was left for it."
        else "$it meals left empty: no recipe was left for them."
    },
    val leftGoalReached: (count: Int) -> String = {
        if (it == 1) "1 meal left empty: its day already reaches the calorie goal."
        else "$it meals left empty: their days already reach the calorie goal."
    },
    val withoutMacros: (count: Int) -> String = {
        if (it == 1) "1 recipe has no macros, so it was not used."
        else "$it recipes have no macros, so they were not used."
    },
    val daysSkipped: (count: Int) -> String = {
        if (it == 1) "1 day before today was skipped."
        else "$it days before today were skipped."
    }
)

/**
 * The Dough tool's words. In [summary], `pieces` is [pieces]'s text and `each` and `total` are
 * amounts with their unit. [recipeTitle] and the five steps become a saved recipe's title and
 * steps, in the language the person saved it in, as LIFT iPhone and LIFT web save them.
 */
class DoughWords(
    val styleName: (style: DoughStyle) -> String = { it.name },
    val yeastName: (type: DoughYeastType) -> String = { it.displayName },
    val fermentationName: (fermentation: DoughFermentation) -> String = { it.displayName },
    val fermentationLine: (fermentation: DoughFermentation) -> String = { it.line },
    val fermentationStep: (fermentation: DoughFermentation) -> String = { it.step },
    val flour: String = "Flour",
    val water: String = "Water",
    val salt: String = "Salt",
    val oliveOil: String = "Olive oil",
    val sugar: String = "Sugar",
    val pieces: (count: Int) -> String = { "$it ${if (it == 1) "piece" else "pieces"}" },
    val summary: (pieces: String, each: String, total: String) -> String = { pieces, each, total ->
        "$pieces · $each each · $total of dough"
    },
    val recipeTitle: (style: String, pieces: Int, piece: String) -> String = { style, pieces, piece ->
        "$style dough, $pieces × $piece"
    },
    val mix: String = DoughSteps.MIX,
    val knead: String = DoughSteps.KNEAD,
    val divide: (pieces: Int) -> String = { DoughSteps.DIVIDE.replace("{n}", it.toString()) },
    val shapeOne: String = DoughSteps.DIVIDE_ONE,
    val bake: String = DoughSteps.BAKE
)
