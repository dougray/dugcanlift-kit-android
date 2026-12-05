package com.dugcanlift.kit

import com.dugcanlift.kit.WarmupRamp.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.floor

/** The warm-up ramp's rules from the spec. The shared cases are in the fixture test. */
class WarmupRampTest {

    private fun steps(by: Double): (Double) -> Double = { floor(it / by) * by }

    @Test
    fun `a bar lift ramps from the bar`() {
        val ramp = WarmupRamp.sets(225.0, 45.0, steps(5.0))
        assertEquals(listOf(Step(45.0, 10), Step(90.0, 5), Step(135.0, 3), Step(180.0, 2)), ramp)
        assertEquals("Warmups for 225 lb: 45 x 10 · 90 x 5 · 135 x 3 · 180 x 2", WarmupRamp.line(ramp, 225.0, "lb"))
    }

    @Test
    fun `at or under the bar there is no ramp`() {
        assertEquals(emptyList<Step>(), WarmupRamp.sets(45.0, 45.0, steps(5.0)))
        assertEquals(emptyList<Step>(), WarmupRamp.sets(35.0, 45.0, steps(5.0)))
        assertNull(WarmupRamp.line(emptyList(), 45.0, "lb"))
    }

    @Test
    fun `a step at or under the last kept one is dropped`() {
        // 40% of 95 rounds to 35, under the bar: dropped. 60% is 55, 80% is 75.
        assertEquals(listOf(Step(45.0, 10), Step(55.0, 3), Step(75.0, 2)), WarmupRamp.sets(95.0, 45.0, steps(5.0)))
    }

    @Test
    fun `a light dumbbell gets fewer steps and never a repeat`() {
        // 15: 6 -> 5, 9 -> 5 (repeat), 12 -> 10.
        assertEquals(listOf(Step(5.0, 5), Step(10.0, 2)), WarmupRamp.sets(15.0, null, steps(5.0)))
    }

    @Test
    fun `nothing at zero and nothing at the working weight`() {
        assertEquals(emptyList<Step>(), WarmupRamp.sets(0.0, null, steps(5.0)))
        assertEquals(emptyList<Step>(), WarmupRamp.sets(4.0, null, steps(5.0)))
        assertEquals(listOf(Step(40.0, 5), Step(60.0, 3), Step(80.0, 2)), WarmupRamp.sets(100.0, null) { it })
    }

    @Test
    fun `decimals are trimmed in the line`() {
        val ramp = WarmupRamp.sets(102.5, 20.0, steps(2.5))
        assertEquals("Warmups for 102.5 kg: 20 x 10 · 40 x 5 · 60 x 3 · 80 x 2", WarmupRamp.line(ramp, 102.5, "kg"))
    }
}
