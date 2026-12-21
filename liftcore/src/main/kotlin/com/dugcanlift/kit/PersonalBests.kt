package com.dugcanlift.kit

/**
 * New records on a day's training: heaviest, most reps at a weight already lifted, and most
 * volume, each against every earlier day. Worked out when shown and never stored. The Kotlin twin
 * of the iOS kit's `PersonalBests`, checked against dugcanlift-kit's
 * `data/personal-bests-cases.json`. Spec: LIFT superproject
 * `docs/superpowers/specs/2026-12-02-train-from-alpha-progression-design.md`, rule 3.
 *
 * The app keys lifts by name | equipment | side; a day's own sessions are pooled. Warm-ups and
 * sets with fewer than 1 rep are not read. Weights compare in the
 * lifter's unit rounded to 0.25. A first-ever session says nothing, and a tie is not a record.
 */
object PersonalBests {

    /** A logged set. A warm-up is not read, so an app may pass a day's sets as logged. */
    data class LoggedSet(val weight: Double, val reps: Int, val isWarmup: Boolean = false)

    /** [title] as shown (with " · Left" / " · Right" for a side), today's sets, each earlier day's. */
    data class Lift(val title: String, val today: List<LoggedSet>, val earlierDays: List<List<LoggedSet>>)

    data class Result(val title: String, val lines: List<String>)

    /** The lifts with at least one record, in the order given, each with its lines. */
    fun results(lifts: List<Lift>, unit: String, words: PersonalBestsWords = PersonalBestsWords()): List<Result> =
        lifts.mapNotNull { lift ->
            lines(lift, unit, words).takeIf { it.isNotEmpty() }?.let { Result(lift.title, it) }
        }

    private class Set(val weight: Double, val reps: Int)

    private fun read(sets: List<LoggedSet>): List<Set> =
        sets.filter { !it.isWarmup && it.reps >= 1 && it.weight.isFinite() }.map { Set(quarter(it.weight), it.reps) }

    /** To 0.25, half away from zero. */
    private fun quarter(w: Double): Double = Math.round(Math.abs(w) * 4) / 4.0 * (if (w < 0) -1 else 1)

    /** Σ weight x reps over weights above 0, whole, half away from zero: days compare as shown. */
    private fun volume(sets: List<Set>): Long {
        var total = 0.0
        for (s in sets) if (s.weight > 0) total += s.weight * s.reps
        return Math.round(Math.abs(total)) * (if (total < 0) -1 else 1)
    }

    private fun lines(lift: Lift, unit: String, words: PersonalBestsWords): List<String> {
        val today = read(lift.today)
        val earlierDays = lift.earlierDays.map(::read)
        if (today.isEmpty() || earlierDays.isEmpty()) return emptyList()
        val earlier = earlierDays.flatten()
        val out = ArrayList<String>()

        // Heaviest.
        val top = today.maxOf { it.weight }
        val earlierTop = earlier.maxOfOrNull { it.weight } ?: Double.NEGATIVE_INFINITY
        if (earlierTop > 0 && top > earlierTop) out += words.heaviest(weight(top, unit), weight(earlierTop, unit))

        // Most reps at a weight lifted today and before; the heaviest such weight only.
        val repsLine = today.map { it.weight }.distinct().sortedDescending().firstNotNullOfOrNull { w ->
            val now = today.filter { it.weight == w }.maxOf { it.reps }
            val before = earlier.filter { it.weight == w }.maxOfOrNull { it.reps }
            if (before != null && now > before) {
                if (w == 0.0) words.mostReps(now, before) else words.mostRepsAt(weight(w, unit), now, before)
            } else null
        }
        repsLine?.let { out += it }

        // Most volume.
        val todayVolume = volume(today)
        val earlierVolume = earlierDays.maxOf { volume(it) }
        if (earlierVolume > 0 && todayVolume > earlierVolume) {
            out += words.mostVolume(
                "${DecimalText.grouped(todayVolume.toString())} $unit",
                "${DecimalText.grouped(earlierVolume.toString())} $unit"
            )
        }
        return out
    }

    private fun weight(w: Double, unit: String) = "${TrainText.number(w)} $unit"
}
