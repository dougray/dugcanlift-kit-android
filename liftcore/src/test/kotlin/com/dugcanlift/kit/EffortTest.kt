package com.dugcanlift.kit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Effort text from the spec. The shared cases are in the fixture test. */
class EffortTest {

    private val rpe = EffortScale.RPE
    private val rir = EffortScale.RIR

    @Test
    fun `labels and text`() {
        assertEquals("RPE", Effort.label(rpe))
        assertEquals("RIR", Effort.label(rir))
        assertEquals("8.5", Effort.text(8.5, rpe))
        assertEquals("1.5", Effort.text(8.5, rir))
        assertEquals("2.7", Effort.text(7.3, rir))
        assertEquals("0", Effort.text(10.0, rir))
        assertEquals("10", Effort.text(0.0, rir))
    }

    @Test
    fun `inline and labeled`() {
        assertEquals("@8", Effort.inline(8.0, rpe))
        assertEquals("RIR 2", Effort.inline(8.0, rir))
        assertEquals("RPE 8", Effort.labeled(8.0, rpe))
        assertEquals("RIR 2", Effort.labeled(8.0, rir))
    }

    @Test
    fun `outside 0 to 10 keeps its RPE text and label`() {
        assertEquals("10.5", Effort.text(10.5, rir))
        assertEquals("@10.5", Effort.inline(10.5, rir))
        assertEquals("RPE -1", Effort.labeled(-1.0, rir))
    }

    @Test
    fun `typed values store RPE`() {
        assertEquals(8.0, Effort.rpe(2.0, rir)!!, 0.0)
        assertEquals(7.5, Effort.rpe(2.5, rir)!!, 0.0)
        assertEquals(10.0, Effort.rpe(0.0, rir)!!, 0.0)
        assertEquals(8.0, Effort.rpe(8.0, rpe)!!, 0.0)
        assertNull(Effort.rpe(11.0, rir))
        assertNull(Effort.rpe(-1.0, rpe))
        assertNull(Effort.rpe(Double.NaN, rpe))
    }
}
