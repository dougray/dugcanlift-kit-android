package com.dugcanlift.kit

import kotlin.math.ceil
import kotlin.math.floor

/**
 * When to suggest a lighter week, and what one is. The Kotlin twin of the iOS kit's `DeloadRule`,
 * checked against dugcanlift-kit's `data/deload-cases.json`. Spec: LIFT superproject
 * `docs/superpowers/specs/2026-12-02-train-from-alpha-progression-design.md`, rule 2.
 *
 * The reason is always said. Never for a routine a coach scheduled: the app leaves those lifts out
 * before calling, as it leaves out sessions inside a lighter week.
 */
object DeloadRule {

    /** One session of a lift: its day and the Epley estimate of the day's best working set. */
    data class Session(val dayKey: String, val bestE1RM: Double)

    /** A lift by its shown name, its sessions newest first. */
    data class Lift(val name: String, val sessions: List<Session>)

    data class Suggestion(val stalled: List<String>, val lines: List<String>)

    const val LENGTH_DAYS = 7
    const val SNOOZE_DAYS = 14
    const val GAP_DAYS = 28
    const val STALL_SESSIONS = 3

    /** A lift needs this many sessions to be read, one of them in the [RECENT_DAYS] ending today. */
    const val MIN_SESSIONS = 4
    const val RECENT_DAYS = 14

    private const val EXPLAINER = "A lighter week is about 10% less weight and half the sets, for 7 days."

    /**
     * A lighter week when at least two eligible lifts are stalled and they are at least half the
     * eligible ones, today is not before [snoozedUntil], and no lighter week ended in the
     * [GAP_DAYS] days before today. Otherwise null.
     */
    fun suggestion(lifts: List<Lift>, today: String, lastDeloadEnd: String?, snoozedUntil: String?): Suggestion? {
        if (snoozedUntil != null && today < snoozedUntil) return null
        if (lastDeloadEnd != null && lastDeloadEnd >= DayKey.adding(-GAP_DAYS, today)) return null
        val recentFrom = DayKey.adding(-(RECENT_DAYS - 1), today)
        val eligible = lifts.filter { lift ->
            lift.sessions.size >= MIN_SESSIONS && lift.sessions.any { it.dayKey in recentFrom..today }
        }
        val stalled = eligible.filter(::isStalled).map { it.name }
        if (stalled.size < 2 || stalled.size * 2 < eligible.size) return null
        return Suggestion(stalled, listOf("${names(stalled)} haven't beaten their best in $STALL_SESSIONS sessions.", EXPLAINER))
    }

    /** The newest [STALL_SESSIONS] sessions' best is not above every earlier one's, at 0.01. */
    private fun isStalled(lift: Lift): Boolean {
        val newest = lift.sessions.take(STALL_SESSIONS).maxOf { hundredths(it.bestE1RM) }
        val earlier = lift.sessions.drop(STALL_SESSIONS).maxOf { hundredths(it.bestE1RM) }
        return newest <= earlier
    }

    private fun hundredths(v: Double): Long = Math.round(if (v.isFinite()) v * 100 else 0.0)

    /** "A and B", "A, B and C", "A, B and 2 more". */
    internal fun names(list: List<String>): String = when {
        list.size <= 1 -> list.firstOrNull() ?: ""
        list.size == 2 -> "${list[0]} and ${list[1]}"
        list.size == 3 -> "${list[0]}, ${list[1]} and ${list[2]}"
        else -> "${list[0]}, ${list[1]} and ${list.size - 2} more"
    }

    /** `floor(top x 0.9 / step) x step`, only when above 0 and below [top]. */
    fun weight(top: Double, step: Double): Double? {
        if (!top.isFinite() || !step.isFinite() || step <= 0) return null
        val w = floor(top * 0.9 / step) * step
        return if (w > 0 && w < top) w else null
    }

    /** Half the routine's straight sets, rounded up. */
    fun sets(straightSets: Int): Int = ceil(straightSets / 2.0).toInt()

    /** "Lighter week: 165 lb, 2 sets of 8. About 10% under 185 lb." */
    fun line(weight: Double, from: Double, sets: Int, reps: Int, unit: String): String =
        "Lighter week: ${TrainText.number(weight)} $unit, $sets ${if (sets == 1) "set" else "sets"} of $reps. " +
            "About 10% under ${TrainText.number(from)} $unit."
}
