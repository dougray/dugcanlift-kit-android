package com.dugcanlift.kit

import org.junit.Assert.assertEquals
import org.junit.Test

/** The split picker's rules from the spec. The shared cases are in the fixture test. */
class StarterSplitPickerTest {

    private val json = """
        {"v":1,"splits":[{"folder":"Full Body","days":[2,3]},{"folder":"Upper/Lower","days":[4,4]},{"folder":"Bodyweight","days":[2,6]}],
         "routines":[
          {"folder":"Full Body","name":"Full Body","exercises":[{"name":"Squat","equipment":"Barbell"},{"name":"Plank","equipment":"Body Only"}]},
          {"folder":"Upper/Lower","name":"Upper","exercises":[{"name":"Pulldown","equipment":"Cable"}]},
          {"folder":"Upper/Lower","name":"Lower","exercises":[{"name":"Leg Press","equipment":"Machine"},{"name":"Walk","equipment":""}]},
          {"folder":"Bodyweight","name":"A","exercises":[{"name":"Inverted Row","equipment":""}]},
          {"folder":"Running","name":"Easy","exercises":[{"name":"Run","equipment":""}]}
         ]}
    """.trimIndent()

    @Test
    fun `needs are derived from the exercises`() {
        val splits = StarterSplitPicker.splits(json)
        assertEquals(listOf("Full Body", "Upper/Lower", "Bodyweight"), splits.map { it.folder })
        assertEquals(setOf("barbell", "body only"), splits[0].needs)
        assertEquals(setOf("cable", "machine"), splits[1].needs)
        assertEquals(emptySet<String>(), splits[2].needs)
        assertEquals(4..4, splits[1].days)
    }

    @Test
    fun `fitting is the day range and nothing missing, in file order`() {
        val splits = StarterSplitPicker.splits(json)
        assertEquals(listOf("Full Body", "Bodyweight"), StarterSplitPicker.fitting(splits, 3, emptySet()).map { it.folder })
        assertEquals(listOf("Bodyweight"), StarterSplitPicker.fitting(splits, 4, setOf("Cable")).map { it.folder })
        assertEquals(listOf("Bodyweight"), StarterSplitPicker.fitting(splits, 2, setOf("barbell")).map { it.folder })
        assertEquals(emptyList<String>(), StarterSplitPicker.fitting(splits, 7, emptySet()).map { it.folder })
    }

    @Test
    fun `unreadable is no splits`() {
        assertEquals(emptyList<StarterSplitPicker.Split>(), StarterSplitPicker.splits("not json"))
        assertEquals(emptyList<StarterSplitPicker.Split>(), StarterSplitPicker.splits("""{"routines":[]}"""))
    }
}
