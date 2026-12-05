package com.dugcanlift.kit

import com.dugcanlift.kit.DeloadRule.Lift
import com.dugcanlift.kit.DeloadRule.Session
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** The lighter-week rules from the spec. The shared cases are in the fixture test. */
class DeloadRuleTest {

    private val today = "2026-12-02"

    /** Sessions every other day back from today, newest first. */
    private fun lift(name: String, vararg e1rm: Double, newestDaysAgo: Int = 0) =
        Lift(name, e1rm.mapIndexed { i, v -> Session(DayKey.adding(-(newestDaysAgo + 2 * i), today), v) })

    private val stalledA = lift("Bench Press (Barbell)", 200.0, 205.0, 200.0, 210.0)
    private val stalledB = lift("Barbell Squat", 300.0, 300.0, 290.0, 300.0)
    private val climbing = lift("Barbell Deadlift", 400.0, 390.0, 380.0, 370.0)

    @Test
    fun `two stalled of three suggests a lighter week, with the reason`() {
        val s = DeloadRule.suggestion(listOf(stalledA, stalledB, climbing), today, null, null)
        assertEquals(listOf("Bench Press (Barbell)", "Barbell Squat"), s!!.stalled)
        assertEquals(
            listOf(
                "Bench Press (Barbell) and Barbell Squat haven't beaten their best in 3 sessions.",
                "A lighter week is about 10% less weight and half the sets, for 7 days."
            ),
            s.lines
        )
    }

    @Test
    fun `one stalled lift or under half is not enough`() {
        assertNull(DeloadRule.suggestion(listOf(stalledA, climbing), today, null, null))
        val more = listOf(stalledA, stalledB, climbing, lift("Row", 200.0, 190.0, 180.0, 170.0), lift("Press", 100.0, 99.0, 98.0, 97.0))
        assertNull(DeloadRule.suggestion(more, today, null, null))
    }

    @Test
    fun `three sessions, or none in 14 days, is not eligible`() {
        val short = lift("Short", 100.0, 100.0, 100.0)
        val idle = lift("Idle", 100.0, 100.0, 100.0, 110.0, newestDaysAgo = 15)
        assertNull(DeloadRule.suggestion(listOf(stalledA, short, idle), today, null, null))
    }

    @Test
    fun `snoozed until a later day says nothing`() {
        val lifts = listOf(stalledA, stalledB)
        assertNull(DeloadRule.suggestion(lifts, today, null, "2026-12-03"))
        assertNotNull(DeloadRule.suggestion(lifts, today, null, today))
    }

    @Test
    fun `a lighter week that ended inside 28 days says nothing`() {
        val lifts = listOf(stalledA, stalledB)
        assertNull(DeloadRule.suggestion(lifts, today, DayKey.adding(-27, today), null))
        assertNotNull(DeloadRule.suggestion(lifts, today, DayKey.adding(-29, today), null))
    }

    @Test
    fun `names read as a sentence`() {
        assertEquals("A, B and C", DeloadRule.names(listOf("A", "B", "C")))
        assertEquals("A, B and 2 more", DeloadRule.names(listOf("A", "B", "C", "D")))
    }

    @Test
    fun `the lighter weight, sets and line`() {
        assertEquals(165.0, DeloadRule.weight(185.0, 5.0)!!, 0.0)
        assertEquals(90.0, DeloadRule.weight(100.0, 2.5)!!, 0.0)
        assertNull(DeloadRule.weight(5.0, 5.0))
        assertEquals(2, DeloadRule.sets(3))
        assertEquals(2, DeloadRule.sets(4))
        assertEquals(1, DeloadRule.sets(1))
        assertEquals("Lighter week: 165 lb, 2 sets of 8. About 10% under 185 lb.", DeloadRule.line(165.0, 185.0, 2, 8, "lb"))
        assertEquals("Lighter week: 90 kg, 1 set of 5. About 10% under 100 kg.", DeloadRule.line(90.0, 100.0, 1, 5, "kg"))
    }
}
