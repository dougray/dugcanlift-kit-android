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

    private const val MIN_SESSIONS = 4
    private const val RECENT_DAYS = 14

    /** The card's title. */
    const val TITLE = "A lighter week?"

    /**
     * A lighter week when at least two eligible lifts are stalled and they are at least half the
     * eligible ones, today is not before [snoozedUntil], and today is at least [GAP_DAYS] days
     * after [lastDeloadEnd] (a lighter week ending after today is too soon). A lift is eligible
     * with at least 4 sessions and one in the 14 days ending today (today and the 13 before).
     * Otherwise null.
     */
    fun suggestion(
        lifts: List<Lift>,
        today: String,
        lastDeloadEnd: String?,
        snoozedUntil: String?,
        words: DeloadWords = DeloadWords()
    ): Suggestion? {
        if (snoozedUntil != null && today < snoozedUntil) return null
        if (lastDeloadEnd != null && DayKey.daysBetween(lastDeloadEnd, today) < GAP_DAYS) return null
        val eligible = lifts.filter { lift ->
            lift.sessions.size >= MIN_SESSIONS &&
                lift.sessions.any { DayKey.daysBetween(it.dayKey, today).let { d -> d in 0 until RECENT_DAYS } }
        }
        val stalled = eligible.filter(::isStalled).map { it.name }
        if (stalled.size < 2 || stalled.size * 2 < eligible.size) return null
        return Suggestion(stalled, listOf(words.stalled(names(stalled, words), STALL_SESSIONS), words.explainer))
    }

    /** The newest [STALL_SESSIONS] sessions' best is not above every earlier one's, at 0.01. */
    private fun isStalled(lift: Lift): Boolean {
        val newest = lift.sessions.take(STALL_SESSIONS).maxOf { hundredths(it.bestE1RM) }
        val earlier = lift.sessions.drop(STALL_SESSIONS).maxOf { hundredths(it.bestE1RM) }
        return newest <= earlier
    }

    /** Hundredths, half away from zero. */
    private fun hundredths(v: Double): Long =
        if (!v.isFinite()) 0 else Math.round(Math.abs(v) * 100) * (if (v < 0) -1 else 1)

    /** "A and B", "A, B and C", "A, B and 2 more". */
    internal fun names(list: List<String>, words: DeloadWords = DeloadWords()): String = when {
        list.size < 2 -> list.joinToString("")
        list.size == 2 -> words.twoNames(list[0], list[1])
        list.size == 3 -> words.threeNames(list[0], list[1], list[2])
        else -> words.moreNames(list[0], list[1], list.size - 2)
    }

    /** `floor(top x 9 / 10 / step) x step`, only when above 0 and below [top]. */
    fun weight(top: Double, step: Double): Double? {
        if (!top.isFinite() || !step.isFinite() || top <= 0 || step <= 0) return null
        // top x 9 / 10, in that order, as every build computes it: 0.9 is not exact.
        val w = floor(top * 9 / 10 / step) * step
        return if (w > 0 && w < top) w else null
    }

    /** Half the routine's straight sets, rounded up. */
    fun sets(straightSets: Int): Int = ceil(straightSets / 2.0).toInt()

    /** "Lighter week: 165 lb, 2 sets of 8. About 10% under 185 lb." */
    fun line(weight: Double, from: Double, sets: Int, reps: Int, unit: String, words: DeloadWords = DeloadWords()): String =
        words.line("${TrainText.number(weight)} $unit", words.sets(sets), reps, "${TrainText.number(from)} $unit")
}
