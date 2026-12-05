package com.dugcanlift.kit

import com.dugcanlift.kit.PersonalBests.Lift
import com.dugcanlift.kit.PersonalBests.LoggedSet
import com.dugcanlift.kit.PersonalBests.Result
import org.junit.Assert.assertEquals
import org.junit.Test

/** The records rules from the spec. The shared cases are in the fixture test. */
class PersonalBestsTest {

    private fun s(w: Double, r: Int) = LoggedSet(w, r)

    @Test
    fun `a first session says nothing`() {
        assertEquals(emptyList<Result>(), PersonalBests.results(listOf(Lift("Bench", listOf(s(225.0, 5)), emptyList())), "lb"))
    }

    @Test
    fun `all three records, in order`() {
        val lift = Lift("Bench Press", listOf(s(225.0, 5), s(185.0, 8), s(185.0, 8)), listOf(listOf(s(215.0, 3), s(185.0, 6), s(185.0, 6))))
        assertEquals(
            listOf(Result("Bench Press", listOf(
                "Heaviest: 225 lb (was 215 lb)",
                "Most reps at 185 lb: 8 (was 6)",
                "Most volume: 4,085 lb (was 2,865 lb)"
            ))),
            PersonalBests.results(listOf(lift), "lb")
        )
    }

    @Test
    fun `a tie is not a record`() {
        val lift = Lift("Squat", listOf(s(300.0, 5)), listOf(listOf(s(300.0, 5))))
        assertEquals(emptyList<Result>(), PersonalBests.results(listOf(lift), "lb"))
    }

    @Test
    fun `a new weight with fewer reps is heaviest only`() {
        val lift = Lift("Press", listOf(s(140.0, 2)), listOf(listOf(s(135.0, 5))))
        assertEquals(listOf(Result("Press", listOf("Heaviest: 140 lb (was 135 lb)"))), PersonalBests.results(listOf(lift), "lb"))
    }

    @Test
    fun `bodyweight reps read without a weight`() {
        val lift = Lift("Pullups", listOf(s(0.0, 12)), listOf(listOf(s(0.0, 10))))
        assertEquals(listOf(Result("Pullups", listOf("Most reps: 12 (was 10)"))), PersonalBests.results(listOf(lift), "lb"))
    }

    @Test
    fun `zero reps are not read and weights compare at a quarter`() {
        val lift = Lift("Curl", listOf(s(40.1, 8), s(60.0, 0)), listOf(listOf(s(40.0, 8))))
        assertEquals(emptyList<Result>(), PersonalBests.results(listOf(lift), "kg"))
    }
}
