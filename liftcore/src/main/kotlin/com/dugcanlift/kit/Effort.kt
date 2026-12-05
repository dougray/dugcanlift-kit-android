package com.dugcanlift.kit

/** How effort is shown: RPE as logged, or RIR (reps in reserve), 10 - RPE. Storage is always RPE. */
enum class EffortScale(val id: String) {
    RPE("rpe"), RIR("rir");

    companion object {
        fun fromId(id: String?): EffortScale? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Effort text under either scale. The Kotlin twin of the iOS kit's `Effort`, checked against
 * dugcanlift-kit's `data/effort-cases.json`. Spec: LIFT superproject
 * `docs/superpowers/specs/2026-12-02-train-from-alpha-progression-design.md`, rule 4.
 *
 * RIR is 10 - RPE, rounded to two decimals and trimmed. An RPE outside 0...10 keeps its RPE text
 * and label under either scale, so nothing is hidden or invented. Nothing here changes a stored or
 * sent value: a typed RIR is stored as the RPE it means.
 */
object Effort {

    /** "RPE" or "RIR": a field's label. */
    fun label(scale: EffortScale): String = if (scale == EffortScale.RIR) "RIR" else "RPE"

    /** The number alone: 8.5 reads "1.5" under RIR. */
    fun text(rpe: Double, scale: EffortScale): String =
        if (shownAsRir(rpe, scale)) TrainText.number(10 - rpe) else TrainText.number(rpe)

    /** Beside a set: "@8", or "RIR 2" (an "@2" would read as RPE). */
    fun inline(rpe: Double, scale: EffortScale): String =
        if (shownAsRir(rpe, scale)) "RIR ${text(rpe, scale)}" else "@${TrainText.number(rpe)}"

    /** With its label: "RPE 8" or "RIR 2". */
    fun labeled(rpe: Double, scale: EffortScale): String =
        if (shownAsRir(rpe, scale)) "RIR ${text(rpe, scale)}" else "RPE ${TrainText.number(rpe)}"

    /** The RPE to store for a typed value: RIR 2 stores RPE 8. Outside 0...10 is refused (null). */
    fun rpe(typed: Double, scale: EffortScale): Double? {
        if (!inRange(typed)) return null
        return if (scale == EffortScale.RIR) TrainText.number(10 - typed).toDouble() else typed
    }

    private fun inRange(v: Double) = v.isFinite() && v >= 0 && v <= 10

    private fun shownAsRir(rpe: Double, scale: EffortScale) = scale == EffortScale.RIR && inRange(rpe)
}
