package com.dugcanlift.kit

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The preparation recipe, from the numbers plan 1 states. Mirrors `photo-text.test.mjs`. */
class PhotoPreparationTest {

    @Test
    fun scaledSizes() {
        assertEquals(1800 to 1200, PhotoPreparation.scaledSize(600, 400))
        assertEquals(1200 to 2597, PhotoPreparation.scaledSize(1170, 2532))
        assertEquals(3000 to 2250, PhotoPreparation.scaledSize(4000, 3000))
        assertEquals(1200 to 2400, PhotoPreparation.scaledSize(1000, 2000))
        // The cap wins when both cannot hold.
        assertEquals(3000 to 1091, PhotoPreparation.scaledSize(1100, 400))
    }

    @Test
    fun aTallScreenshotIsReadInStrips() {
        assertEquals(1200 to 6154, PhotoPreparation.scaledSize(1170, 6000))
        assertEquals(listOf(0 until 3000, 2900 until 5900, 5800 until 6154), PhotoPreparation.strips(1200, 6154))
        assertEquals(listOf(0 until 2597), PhotoPreparation.strips(1200, 2597))
    }

    @Test
    fun invertsOnlyBelowTheMean() {
        assertTrue(PhotoPreparation.shouldInvert(intArrayOf(127, 127)))
        assertFalse(PhotoPreparation.shouldInvert(intArrayOf(128, 128)))
        assertFalse(PhotoPreparation.shouldInvert(intArrayOf(127, 128)))
        assertArrayEquals(intArrayOf(255, 0, 128), PhotoPreparation.invert(intArrayOf(0, 255, 127)))
    }

    @Test
    fun grayIsRec601() {
        assertArrayEquals(intArrayOf(76, 150, 29, 255, 0), PhotoPreparation.gray(intArrayOf(
            0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFF0000FF.toInt(), 0xFFFFFFFF.toInt(), 0xFF000000.toInt())))
    }

    @Test
    fun stretchMapsThePercentilesToTheEnds() {
        // n = 100: lo is index floor(99 / 100) = 0, hi is index ceil(9801 / 100) = 99.
        val ramp = IntArray(100) { 100 + it } // 100..199
        assertEquals(100 to 199, PhotoPreparation.stretchBounds(ramp))
        val out = PhotoPreparation.stretch(ramp)
        assertEquals(0, out[0])
        assertEquals(252, out[98]) // round(98 * 255 / 99)
        assertEquals(255, out[99])
        // n = 201: lo is index 2, hi is index 198.
        val longer = IntArray(201) { it }
        assertEquals(2 to 198, PhotoPreparation.stretchBounds(longer))
        assertArrayEquals(intArrayOf(9, 9, 9), PhotoPreparation.stretch(intArrayOf(9, 9, 9)))
    }

    @Test
    fun prepareKeepsTheTextDarkOnLight() {
        // A dark picture with one light pixel comes out light with one dark pixel.
        val w = 4
        val h = 4
        val argb = IntArray(w * h) { 0xFF101010.toInt() }.also { it[5] = 0xFFF0F0F0.toInt() }
        val strips = PhotoPreparation.prepare(argb, w, h)
        assertEquals(1, strips.size)
        val s = strips[0]
        assertEquals(1200, s.width)
        assertEquals(1200, s.height)
        assertTrue(s.gray.count { it > 200 } > s.gray.size * 0.8)
        assertTrue(s.gray.any { it < 50 })
    }

    @Test
    fun scaleKeepsAFlatPictureFlat() {
        val out = PhotoPreparation.scale(IntArray(6) { 77 }, 3, 2, 7, 5)
        assertEquals(35, out.size)
        assertTrue(out.all { it == 77 })
    }
}
