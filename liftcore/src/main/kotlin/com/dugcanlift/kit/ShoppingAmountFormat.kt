package com.dugcanlift.kit

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * How the shopping list prints an amount: at most two decimals, trailing zeros dropped, a whole
 * number bare -- "416.67 g", "1.67", "3", "2.5". Ported from LIFT Android's `cookDisplay` /
 * `shoppingAmountLabel`, and prints exactly what LIFT iPhone's `ShoppingAmountFormat` and LIFT
 * web's `trimNum` print. Scaling a recipe by planned servings rarely divides evenly (one serving
 * of a three-serving recipe with five eggs is 1.6666666666666665 of them).
 *
 * **Display only.** [trimZeros] is not this and must not become it: it writes numbers back into
 * text that [IngredientParser] reads again, where rounding would alter a recipe. The amount given
 * here is never rounded in place, so adding lines together stays exact.
 *
 * Pinned by `shopping-text-cases.json` through [ShoppingListText], and by `CookTextTest`.
 */
object ShoppingAmountFormat {

    /**
     * Rounded half away from zero on the value's shortest decimal form, so 1.005 is "1.01" where
     * rounding the binary value would give "1". Always a `.` decimal and no grouping, in every
     * locale.
     */
    fun amount(value: Double): String = DecimalText.rounded(value, 2)

    /**
     * Units sorted, joined with " + ", and a count ([IngredientParser.COUNT_UNIT]) printed bare --
     * "2", not "2 x banana". An empty unit is a count too, as LiftKit's Swift `isCount` reads it:
     * Android stores JSON and keeps the sentinel, but SwiftData reads it back as "", and the
     * formatters on both platforms give the same answer for the same map. An empty map is an empty
     * string.
     */
    fun label(amounts: Map<String, Double>): String =
        amounts.entries
            .sortedBy { it.key }
            .joinToString(" + ") { (unit, value) ->
                if (unit == IngredientParser.COUNT_UNIT || unit.isEmpty()) amount(value) else "${amount(value)} $unit"
            }
}

/**
 * The one rounding rule the Cook text shares across Swift, Kotlin and JavaScript: half away from
 * zero on the value's shortest decimal string (`BigDecimal.valueOf`), so an exact binary tie
 * rounds the same in all three. The JS reference is `roundText` in dugcanlift-kit's
 * `data/dough-reference.mjs`.
 */
internal object DecimalText {

    /** `value` to at most [places] decimals, trailing zeros dropped: "2.8", "100", "0". */
    fun rounded(value: Double, places: Int): String {
        if (!value.isFinite()) return value.toString()
        val scaled = BigDecimal.valueOf(value).setScale(places, RoundingMode.HALF_UP)
        // Zero is checked apart: stripTrailingZeros has left "0.00" as it was on some runtimes,
        // and a negative that rounds to zero must not print "-0".
        if (scaled.signum() == 0) return "0"
        return scaled.stripTrailingZeros().toPlainString()
    }

    /**
     * "1545" -> "1,545"; "2550.6" -> "2,550.6". A comma every three digits in every locale, by
     * hand rather than through a locale-aware formatter, so the fixtures are locale-free.
     */
    fun grouped(text: String): String {
        val point = text.indexOf('.')
        val whole = if (point < 0) text else text.substring(0, point)
        val fraction = if (point < 0) "" else text.substring(point)
        val sign = if (whole.startsWith("-")) "-" else ""
        val digits = whole.removePrefix("-")
        val out = StringBuilder()
        digits.forEachIndexed { i, ch ->
            if (i > 0 && (digits.length - i) % 3 == 0) out.append(',')
            out.append(ch)
        }
        return sign + out + fraction
    }
}
