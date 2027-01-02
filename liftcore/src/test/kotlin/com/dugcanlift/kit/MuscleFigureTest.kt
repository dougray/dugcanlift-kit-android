package com.dugcanlift.kit

import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mirrors the iOS kit's `MuscleFigureTests` name for name. */
class MuscleFigureTest {

    @Test
    fun `resolve handles case spacing and junk`() {
        assertEquals(MuscleRegion.LOWER_BACK, MuscleRegion.resolve("Lower Back"))
        assertEquals(MuscleRegion.LOWER_BACK, MuscleRegion.resolve("lower_back"))
        assertEquals(MuscleRegion.LOWER_BACK, MuscleRegion.resolve("lower-back"))
        assertEquals(MuscleRegion.LATS, MuscleRegion.resolve(" lats "))
        assertNull(MuscleRegion.resolve(""))
        assertNull(MuscleRegion.resolve(null))
        assertNull(MuscleRegion.resolve("hip flexors"))
    }

    @Test
    fun `the seventeen regions are the dictionary's own`() {
        assertEquals(17, MuscleRegion.entries.size)
        assertEquals(
            setOf(
                "abdominals", "abductors", "adductors", "biceps", "calves", "chest", "forearms",
                "glutes", "hamstrings", "lats", "lower back", "middle back", "neck",
                "quadriceps", "shoulders", "traps", "triceps"
            ),
            MuscleRegion.entries.map { it.id }.toSet()
        )
    }

    @Test
    fun `every region is drawn in at least one view`() {
        val figure = MuscleFigure.shared
        for (region in MuscleRegion.entries) {
            assertFalse("$region is not drawn", figure.facings(region).isEmpty())
            for (facing in figure.facings(region)) assertFalse(figure.paths(facing, region).isEmpty())
        }
    }

    @Test
    fun `chest is front only and lats back only`() {
        assertEquals(listOf(MuscleFacing.FRONT), MuscleFigure.shared.facings(MuscleRegion.CHEST))
        assertEquals(listOf(MuscleFacing.BACK), MuscleFigure.shared.facings(MuscleRegion.LATS))
    }

    @Test
    fun `both views have an outline`() {
        for (facing in MuscleFacing.entries) assertTrue(MuscleFigure.shared.outline(facing).startsWith("M"))
    }

    @Test
    fun `description names worked muscles sorted and keeps unknown ones`() {
        assertEquals("Worked: glutes, quadriceps", MuscleFigure.describeWorked(listOf("glutes", "quadriceps")))
        assertEquals("Worked: lower back", MuscleFigure.describeWorked(listOf("Lower Back")))
        // Review focus 1: a muscle the figure has no region for is still named.
        assertEquals("Worked: hip flexors", MuscleFigure.describeWorked(listOf("hip flexors")))
        assertTrue(MuscleShading.ofWorked(listOf("hip flexors")).tints.isEmpty())
    }

    @Test
    fun `nil or empty muscle gives no description`() {
        assertNull(MuscleFigure.describeWorked(emptyList()))
        assertNull(MuscleFigure.describeWorked(listOf("", "  ")))
        assertNull(MuscleFigure.describePrimary(null))
    }

    @Test
    fun `the caller's words replace the English`() {
        val words = MuscleFigureWords(title = { if (it == MuscleRegion.GLUTES) "Glúteos" else it.title }, worked = { "Trabajados: $it" })
        assertEquals("Trabajados: glúteos, quadriceps", MuscleFigure.describeWorked(listOf("quadriceps", "glutes"), words))
    }

    @Test
    fun `worked shading is full tint`() {
        val shading = MuscleShading.ofWorked(listOf("quadriceps", "glutes", "Quadriceps"))
        assertEquals(mapOf(MuscleRegion.QUADRICEPS to 1.0, MuscleRegion.GLUTES to 1.0), shading.tints)
    }

    @Test
    fun `shading scales by sets with a floor`() {
        val shading = MuscleShading.ofSets(mapOf("chest" to 10, "triceps" to 5, "biceps" to 1, "unknown" to 9))
        assertEquals(1.0, shading.tints[MuscleRegion.CHEST]!!, 0.0)
        assertEquals(0.5, shading.tints[MuscleRegion.TRICEPS]!!, 0.0001)
        assertEquals("a worked region never fades out", 0.25, shading.tints[MuscleRegion.BICEPS]!!, 0.0001)
        assertNull(shading.tints[MuscleRegion.ABDOMINALS])
    }

    @Test
    fun `titles are readable and distinct`() {
        val titles = MuscleRegion.entries.map { it.title }
        assertEquals(17, titles.toSet().size)
        assertEquals("Lower back", MuscleRegion.LOWER_BACK.title)
    }

    @Test
    fun `the bundled figure is the kit's bytes`() {
        val expected = String(javaClass.getResourceAsStream("/muscle-figure.sha256")!!.readBytes(), Charsets.UTF_8).trim()
        assertTrue("muscle-figure.sha256 should be one bare sha256", expected.matches(Regex("[0-9a-f]{64}")))
        val bundled = MuscleFigure.bundledBytes()!!
        val hash = MessageDigest.getInstance("SHA-256").digest(bundled).joinToString("") { "%02x".format(it) }
        assertEquals("muscle-figure.json is not the kit's bytes. Copy dugcanlift-kit/data/muscle-figure.json AND .sha256 over together; never edit either here.", expected, hash)
    }
}
