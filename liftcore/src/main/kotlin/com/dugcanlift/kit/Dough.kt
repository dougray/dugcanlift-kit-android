package com.dugcanlift.kit

import kotlin.math.PI

/*
 * The Dough tool: baker's percentages, a seed table of styles, and every string the tool shows,
 * shares or saves. Pure values with no view and no store in them. Spec: LIFT superproject,
 * `docs/superpowers/specs/2026-11-13-dough-and-shopping-list-design.md` section 2. Every value
 * and string here is pinned by dugcanlift-kit's `data/dough-cases.json`, which the iOS kit and
 * the two web ports are checked against too; `dough-reference.mjs` there is the reference.
 */

/** The person's display unit. The maths is always grams; [symbol] is the fixture's spelling. */
enum class DoughUnit(val symbol: String) {
    GRAMS("g"),
    OUNCES("oz");

    companion object {
        fun fromSymbol(symbol: String): DoughUnit? = entries.firstOrNull { it.symbol == symbol }
    }
}

/**
 * One row of the seed table. Percentages are baker's percentages (flour is 100), and [yeast] is
 * instant dry yeast for a same-day ferment. [gramsPerSquareInch] and [defaultDiameter] are null
 * for a style that is not a pizza. [defaultPieceGrams] is the diameter suggestion at the default
 * diameter for a pizza, and a plain weight otherwise. Starting values, never advice.
 */
data class DoughStyle(
    val id: String,
    val name: String,
    val isPizza: Boolean,
    val hydration: Double,
    val salt: Double,
    val oil: Double,
    val sugar: Double,
    val yeast: Double,
    val gramsPerSquareInch: Double?,
    val defaultPieces: Int,
    val defaultDiameter: Int?,
    val defaultPieceGrams: Double
)

/**
 * Converts the style's instant-yeast figure by the standard ratios. [id] is the fixture's (and
 * a stored preference's) spelling; [displayName] is the row name, [ingredient] the saved line's.
 */
enum class DoughYeastType(val id: String, val displayName: String, val ingredient: String, val factor: Double) {
    INSTANT("instant", "Instant dry yeast", "instant dry yeast", 1.0),
    ACTIVE_DRY("activeDry", "Active dry yeast", "active dry yeast", 1.25),
    FRESH("fresh", "Fresh yeast", "fresh yeast", 3.0);

    companion object {
        fun fromId(id: String): DoughYeastType? = entries.firstOrNull { it.id == id }
    }
}

/**
 * How long the dough ferments. Yeast scales down by [factor] so a long cold ferment does not
 * over-prove. [line] is the shared text's last line and [step] the saved recipe's ferment step.
 */
enum class DoughFermentation(
    val id: String,
    val displayName: String,
    val factor: Double,
    val line: String,
    val step: String
) {
    SAME_DAY(
        "sameDay", "Same day", 1.0,
        "Fermentation: same day, about 8 hours",
        "Cover and leave at room temperature for about 8 hours."
    ),
    OVERNIGHT(
        "overnight", "Overnight", 0.5,
        "Fermentation: overnight in the fridge, about 24 hours",
        "Cover and refrigerate for about 24 hours, then let it come to room temperature."
    ),
    COLD_MULTI(
        "coldMulti", "Two to three days", 0.25,
        "Fermentation: in the fridge for two to three days",
        "Cover and refrigerate for two to three days, then let it come to room temperature."
    );

    companion object {
        fun fromId(id: String): DoughFermentation? = entries.firstOrNull { it.id == id }
    }
}

/** The seed table, in the fixture's order. `DoughTest` compares it with the fixture field by field. */
object DoughStyles {

    val all: List<DoughStyle> = listOf(
        DoughStyle("neapolitan", "Neapolitan", true, 62.0, 2.8, 0.0, 0.0, 0.3, 2.2, 4, 12, 249.0),
        DoughStyle("newYork", "New York", true, 62.0, 2.5, 3.0, 2.0, 0.5, 2.5, 3, 16, 503.0),
        DoughStyle("thinCrispy", "Thin and crispy", true, 55.0, 2.0, 3.0, 1.0, 0.6, 1.8, 4, 12, 204.0),
        DoughStyle("pan", "Pan / Sicilian", false, 72.0, 2.2, 4.0, 0.0, 0.7, null, 1, null, 900.0),
        DoughStyle("loaf", "Sandwich loaf", false, 65.0, 2.0, 3.0, 4.0, 1.0, null, 1, null, 900.0)
    )

    /** Pizza diameters offered, in inches. */
    val diameters: List<Int> = listOf(10, 12, 14, 16, 18)

    fun style(id: String): DoughStyle? = all.firstOrNull { it.id == id }

    /**
     * `round(gramsPerSquareInch x pi x (diameter / 2)^2)`, half-up to 1 g, for a pizza style; null
     * for a style with no diameter (Pan / Sicilian, Sandwich loaf).
     */
    fun suggestedPieceGrams(style: DoughStyle, diameter: Int): Double? {
        val perSquareInch = style.gramsPerSquareInch ?: return null
        val radius = diameter / 2.0
        return DecimalText.rounded(perSquareInch * PI * (radius * radius), 0).toDouble()
    }
}

/**
 * The five percentages a person can edit, yeast already converted for type and fermentation.
 * A field cleared to blank is passed as 0; a value that is not a finite number, or is below 0,
 * reads as 0 in [DoughFormula], so a table never shows NaN or a negative.
 */
data class DoughPercents(
    val hydration: Double,
    val salt: Double,
    val oil: Double,
    val sugar: Double,
    val yeast: Double
)

/**
 * Everything the table is computed from. [pieceGrams] is canonical grams whatever the display
 * unit. [percents] null means the style's own, with the yeast converted; edited percents replace
 * all five, yeast included.
 */
data class DoughInput(
    val style: DoughStyle,
    val pieces: Int,
    val pieceGrams: Double,
    val yeastType: DoughYeastType = DoughYeastType.INSTANT,
    val fermentation: DoughFermentation = DoughFermentation.SAME_DAY,
    val percents: DoughPercents? = null
) {
    /** `T`, the dough's whole weight. Fixed when the yeast type or fermentation changes. */
    val totalGrams: Double get() = pieces * pieceGrams

    /**
     * The percentages the table uses. The style's yeast is multiplied in this order,
     * `(style yeast x type factor) x fermentation factor`, because floating-point multiplication
     * is not associative and every build must give the same bits.
     */
    val effectivePercents: DoughPercents
        get() = percents ?: DoughPercents(
            hydration = style.hydration,
            salt = style.salt,
            oil = style.oil,
            sugar = style.sugar,
            yeast = (style.yeast * yeastType.factor) * fermentation.factor
        )
}

/**
 * One row of the table, unrounded. [name] is what the table and the text show; [ingredient] is
 * the saved recipe line's name.
 */
data class DoughRow(
    val name: String,
    val ingredient: String,
    val grams: Double,
    val percent: Double,
    val isYeast: Boolean
)

/** The saved recipe's step wording, the fixture's `steps` table. */
internal object DoughSteps {
    const val MIX = "Mix the flour and water until no dry flour is left, then rest for 20 minutes."
    const val KNEAD = "Add the rest of the ingredients and knead until smooth."
    const val DIVIDE = "Divide into {n} pieces and shape each one."
    const val DIVIDE_ONE = "Shape the dough."
    const val BAKE = "Shape and bake."
}

/**
 * The maths and every string. Flour is `T / (1 + (hydration + salt + oil + sugar + yeast) / 100)`
 * and every other row is flour x its percent / 100, all unrounded; display rounds once, last,
 * half-up on the value's shortest decimal string.
 */
object DoughFormula {

    /** 28.349523125 g. Ounces are shown to 0.01 oz; grams are canonical. */
    const val GRAMS_PER_OUNCE = 28.349523125

    fun gramsFromOunces(ounces: Double): Double = ounces * GRAMS_PER_OUNCE

    fun ouncesFromGrams(grams: Double): Double = grams / GRAMS_PER_OUNCE

    /** Flour, water, salt, yeast, then olive oil and sugar only when above 0. Unrounded. */
    fun rows(input: DoughInput, words: DoughWords = DoughWords()): List<DoughRow> {
        val p = input.effectivePercents
        val hydration = readable(p.hydration)
        val salt = readable(p.salt)
        val oil = readable(p.oil)
        val sugar = readable(p.sugar)
        val yeast = readable(p.yeast)
        val divisor = 1 + (hydration + salt + oil + sugar + yeast) / 100
        val flour = input.totalGrams / divisor
        fun row(name: String, ingredient: String, percent: Double, isYeast: Boolean = false) =
            DoughRow(name, ingredient, flour * percent / 100, percent, isYeast)
        return buildList {
            add(DoughRow(words.flour, "bread flour", flour, 100.0, false))
            add(row(words.water, "water", hydration))
            add(row(words.salt, "salt", salt))
            add(row(words.yeastName(input.yeastType), input.yeastType.ingredient, yeast, isYeast = true))
            if (oil > 0) add(row(words.oliveOil, "olive oil", oil))
            if (sugar > 0) add(row(words.sugar, "sugar", sugar))
        }
    }

    /**
     * Grams to 1 g (yeast 0.1 g), or ounces to 0.01 oz, digits grouped with "," in every locale.
     * A non-zero amount that rounds to 0 oz is "<0.01 oz".
     */
    fun amountText(grams: Double, unit: DoughUnit, isYeast: Boolean): String = when (unit) {
        DoughUnit.OUNCES -> {
            val text = DecimalText.rounded(ouncesFromGrams(grams), 2)
            if (text == "0" && grams > 0) "<0.01 oz" else "${DecimalText.grouped(text)} oz"
        }
        DoughUnit.GRAMS -> "${DecimalText.grouped(DecimalText.rounded(grams, if (isYeast) 1 else 0))} g"
    }

    /** One decimal, yeast two, trailing zeros dropped: "62%", "2.8%", "0.08%". */
    fun percentText(percent: Double, isYeast: Boolean): String =
        "${DecimalText.rounded(percent, if (isYeast) 2 else 1)}%"

    /** "6 pieces · 425 g each · 2,550 g of dough", "1 piece · …" for one, in the person's unit. */
    fun summary(input: DoughInput, unit: DoughUnit, words: DoughWords = DoughWords()): String =
        words.summary(
            words.pieces(input.pieces),
            amountText(input.pieceGrams, unit, false),
            amountText(input.totalGrams, unit, false)
        )

    /** "Neapolitan dough, 6 × 425 g", in the person's unit. */
    fun recipeTitle(input: DoughInput, unit: DoughUnit, words: DoughWords = DoughWords()): String =
        words.recipeTitle(words.styleName(input.style), input.pieces, amountText(input.pieceGrams, unit, false))

    /**
     * The Share/Print text: the title, the summary, one "{Name} {amount} · {percent}" per row,
     * then the fermentation line. No trailing newline.
     */
    fun text(input: DoughInput, unit: DoughUnit, words: DoughWords = DoughWords()): String = buildList {
        add(recipeTitle(input, unit, words))
        add(summary(input, unit, words))
        rows(input, words).forEach {
            add("${it.name} ${amountText(it.grams, unit, it.isYeast)} · ${percentText(it.percent, it.isYeast)}")
        }
        add(words.fermentationLine(input.fermentation))
    }.joinToString("\n")

    /**
     * The saved recipe's ingredient lines, always grams whatever the display unit, with no digit
     * grouping and no locale, so [IngredientParser] reads back the table's grams: "1545 g bread
     * flour". A row that rounds to 0 is left out rather than saved as "0 g water". English in
     * every language, so it takes no [DoughWords]: the parser reads these lines back, and the
     * aisle table and the food search match their words.
     */
    fun recipeLines(input: DoughInput): List<String> = rows(input).mapNotNull { row ->
        val number = DecimalText.rounded(row.grams, if (row.isYeast) 1 else 0)
        if (number == "0") null else "$number g ${row.ingredient}"
    }

    /** Mix, knead, divide (or shape, for one piece), the fermentation's step, bake. */
    fun steps(input: DoughInput, words: DoughWords = DoughWords()): List<String> = listOf(
        words.mix,
        words.knead,
        if (input.pieces == 1) words.shapeOne else words.divide(input.pieces),
        words.fermentationStep(input.fermentation),
        words.bake
    )

    /** A blank (NaN), infinite or negative percent reads as 0. */
    private fun readable(percent: Double): Double = if (percent.isFinite() && percent > 0) percent else 0.0
}
