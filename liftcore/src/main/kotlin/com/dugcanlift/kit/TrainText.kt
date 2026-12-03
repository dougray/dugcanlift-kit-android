package com.dugcanlift.kit

/**
 * The Train tools' number text, shared by [WarmupRamp], [DeloadRule], [PersonalBests] and
 * [Effort]: at most two decimals, trailing zeros and a bare point dropped ("185", "2.5", "1.25"),
 * and volume as a whole number grouped with "," in every locale ("4,050"). Rounding is the Cook
 * text's: half away from zero, once, last, on the shortest decimal string ([DecimalText]).
 */
internal object TrainText {
    fun number(value: Double): String = DecimalText.rounded(value, 2)
    fun volume(value: Double): String = DecimalText.grouped(DecimalText.rounded(value, 0))
}
