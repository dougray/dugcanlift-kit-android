package com.dugcanlift.kit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Mirrors the iOS kit's `StretchFinderTests` name for name. */
class StretchFinderTest {

    private val records = listOf(
        StretchFinder.Record("a", "Standing Hamstring Stretch", "stretching", "hamstrings"),
        StretchFinder.Record("b", "Ankle Circles", "Stretching", "calves"),
        StretchFinder.Record("c", "Barbell Curl", "strength", "biceps"),
        StretchFinder.Record("d", "Cat Stretch", "stretching", "lower back"),
        StretchFinder.Record("e", "Mystery Stretch", "stretching", null),
        StretchFinder.Record("f", "Hip Flexor Stretch", "stretching", "hip flexors")
    )

    @Test
    fun `filters by region and category`() {
        assertEquals(listOf("a"), StretchFinder.stretches(records, MuscleRegion.HAMSTRINGS).map { it.id })
        assertEquals("a curl is not a stretch", emptyList<StretchFinder.Item>(), StretchFinder.stretches(records, MuscleRegion.BICEPS))
    }

    @Test
    fun `category is compared ignoring case`() {
        assertEquals(listOf("b"), StretchFinder.stretches(records, MuscleRegion.CALVES).map { it.id })
    }

    @Test
    fun `nil region returns every stretch sorted by name`() {
        assertEquals(
            listOf("Ankle Circles", "Cat Stretch", "Hip Flexor Stretch", "Mystery Stretch", "Standing Hamstring Stretch"),
            StretchFinder.stretches(records, null).map { it.name }
        )
    }

    @Test
    fun `a stretch with an unknown or missing muscle still lists under all`() {
        val all = StretchFinder.stretches(records, null)
        assertNotNull(all.firstOrNull { it.id == "e" })
        assertNotNull(all.firstOrNull { it.id == "f" })
        assertNull(all.first { it.id == "e" }.region)
        assertNull(all.first { it.id == "f" }.region)
    }

    @Test
    fun `each item carries its resolved region`() {
        val item = StretchFinder.stretches(records, null).firstOrNull { it.id == "d" }
        assertEquals(MuscleRegion.LOWER_BACK, item?.region)
    }
}
