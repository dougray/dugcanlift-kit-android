package com.dugcanlift.kit

/**
 * The warm-up ramp before a working weight: the bar for 10, then 40% x 5, 60% x 3 and 80% x 2,
 * each rounded down to a load the gym can make. The Kotlin twin of the iOS kit's `WarmupRamp`,
 * checked against dugcanlift-kit's `data/warmup-cases.json`. Spec: LIFT superproject
 * `docs/superpowers/specs/2026-12-02-train-from-alpha-progression-design.md`, rule 1.
 */
object WarmupRamp {

    data class Step(val weight: Double, val reps: Int)

    /** The steps after the bar: tenths of the working weight, and reps (40% x 5, 60% x 3, 80% x 2). */
    private val RAMP = listOf(4 to 5, 6 to 3, 8 to 2)

    private const val BAR_REPS = 10

    /**
     * The ramp to [working]. [barWeight] is the bar's weight for a bar lift, null otherwise;
     * [roundDown] is the heaviest load the gym can make at or under a weight (plate math for a bar,
     * the dumbbells owned, or whole steps for a machine). A bar lift at or under the bar gets no
     * ramp. A step is kept only when its weight is above 0, above the last kept step and below
     * [working], so a light weight gets fewer steps and never a repeat.
     */
    fun sets(working: Double, barWeight: Double?, roundDown: (Double) -> Double): List<Step> {
        if (!working.isFinite() || working <= 0) return emptyList()
        if (barWeight != null && working <= barWeight) return emptyList()
        val steps = ArrayList<Step>()
        fun keep(weight: Double, reps: Int) {
            if (!weight.isFinite() || weight <= 0 || weight >= working) return
            if (steps.isNotEmpty() && weight <= steps.last().weight) return
            steps += Step(weight, reps)
        }
        if (barWeight != null) keep(barWeight, BAR_REPS)
        // working x tenths / 10, in that order, as every build computes it: 0.4 is not exact.
        for ((tenths, reps) in RAMP) keep(roundDown(working * tenths / 10), reps)
        return steps
    }

    /** "Warmups for 225 lb: 45 x 10 · 95 x 5 · 135 x 3 · 185 x 2", or null for an empty ramp. */
    fun line(steps: List<Step>, working: Double, unit: String, words: WarmupWords = WarmupWords()): String? {
        if (steps.isEmpty()) return null
        val list = steps.joinToString(" · ") { "${TrainText.number(it.weight)} x ${it.reps}" }
        return words.line("${TrainText.number(working)} $unit", list)
    }
}
