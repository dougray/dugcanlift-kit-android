package com.dugcanlift.kit

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** One prepared piece of a picture: 8-bit gray, row-major, [width] × [height]. */
class PreparedStrip(val width: Int, val height: Int, val gray: IntArray)

/**
 * The written recipe Android and the web prepare a picture with before Tesseract reads it
 * (dugcanlift-kit `ocr/PREPARATION.md`; the numbers are `ocr/preparation.json`, which
 * `PhotoPreparationTest` checks these constants against). iPhone's Vision gets the picture as it
 * is. Pure: pixels in, pixels out, so the same vectors check this file and `photo-text.js`.
 *
 * 1. Grayscale by Rec. 601 luma (0.299 R + 0.587 G + 0.114 B), rounded half up.
 * 2. Invert when the mean gray is below 127.5: stock Tesseract reads white-on-dark text badly.
 * 3. Scale (bilinear) so the short side is at least 1200 px, then so the long side is at most
 *    3000 px; the cap wins when both cannot hold. A picture taller than 2.5 : 1 is not capped on
 *    its long side: it is read in horizontal strips of at most 3000 px, 100 px overlapping, so a
 *    long scrolling screenshot keeps text Tesseract can read.
 * 4. Contrast-stretch so the 1st percentile maps to 0 and the 99th to 255.
 */
object PhotoPreparation {
    val LUMA_WEIGHTS = doubleArrayOf(0.299, 0.587, 0.114)
    const val INVERT_BELOW_MEAN = 127.5
    const val MIN_SHORT_SIDE_PX = 1200
    const val MAX_LONG_SIDE_PX = 3000
    const val STRIP_ASPECT = 2.5
    const val STRIP_OVERLAP_PX = 100
    const val STRETCH_LOW_PERCENTILE = 1
    const val STRETCH_HIGH_PERCENTILE = 99

    /** ARGB pixels to 0-255 gray. Alpha is ignored. */
    fun gray(argb: IntArray): IntArray = IntArray(argb.size) { i ->
        val p = argb[i]
        val r = (p shr 16) and 0xFF
        val g = (p shr 8) and 0xFF
        val b = p and 0xFF
        floor(LUMA_WEIGHTS[0] * r + LUMA_WEIGHTS[1] * g + LUMA_WEIGHTS[2] * b + 0.5).toInt().coerceIn(0, 255)
    }

    fun shouldInvert(gray: IntArray): Boolean =
        gray.isNotEmpty() && gray.sumOf { it.toLong() }.toDouble() / gray.size < INVERT_BELOW_MEAN

    fun invert(gray: IntArray): IntArray = IntArray(gray.size) { 255 - gray[it] }

    /** Whether a picture this shape is read in strips rather than capped on its long side. */
    fun isTall(w: Int, h: Int): Boolean = w > 0 && h.toDouble() / w > STRIP_ASPECT

    /** The size a [w] × [h] picture is scaled to before reading. */
    fun scaledSize(w: Int, h: Int): Pair<Int, Int> {
        if (w <= 0 || h <= 0) return w to h
        val short = min(w, h).toDouble()
        val long = max(w, h).toDouble()
        var scale = max(1.0, MIN_SHORT_SIDE_PX / short)
        // A tall picture keeps its long side and is cut into strips instead; only a short side
        // past the cap is brought down.
        val capped = if (isTall(w, h)) short else long
        if (capped * scale > MAX_LONG_SIDE_PX) scale = MAX_LONG_SIDE_PX / capped
        return (w * scale).roundToInt().coerceAtLeast(1) to (h * scale).roundToInt().coerceAtLeast(1)
    }

    /**
     * The rows of a scaled [w] × [h] picture each strip covers: the whole picture unless it is
     * tall, otherwise strips of at most [MAX_LONG_SIDE_PX] rows, each starting
     * [STRIP_OVERLAP_PX] rows before the previous one ends.
     */
    fun strips(w: Int, h: Int): List<IntRange> {
        if (h <= 0) return emptyList()
        if (!isTall(w, h) || h <= MAX_LONG_SIDE_PX) return listOf(0 until h)
        val out = ArrayList<IntRange>()
        var start = 0
        while (true) {
            val end = min(start + MAX_LONG_SIDE_PX, h)
            out += start until end
            if (end >= h) break
            start = end - STRIP_OVERLAP_PX
        }
        return out
    }

    /**
     * The stretch's two ends, from the sorted gray values (`n` of them): `lo` at index
     * ⌊(n − 1) · 1 / 100⌋ and `hi` at ⌈(n − 1) · 99 / 100⌉, both worked in integers
     * (PREPARATION.md step 5).
     */
    fun stretchBounds(gray: IntArray): Pair<Int, Int> {
        if (gray.isEmpty()) return 0 to 0
        val counts = IntArray(256)
        gray.forEach { counts[it.coerceIn(0, 255)]++ }
        val last = gray.size.toLong() - 1
        val low = STRETCH_LOW_PERCENTILE.toLong()
        val high = STRETCH_HIGH_PERCENTILE.toLong()
        return valueAt(counts, last * low / 100) to valueAt(counts, (last * high + 99) / 100)
    }

    /** The value at a 0-based index of the sorted values, read from their histogram. */
    private fun valueAt(counts: IntArray, index: Long): Int {
        var seen = 0L
        for (v in 0..255) {
            seen += counts[v]
            if (seen > index) return v
        }
        return 255
    }

    /** The 1st percentile to 0 and the 99th to 255, linearly, clamped; flat pictures unchanged. */
    fun stretch(gray: IntArray): IntArray {
        val (lo, hi) = stretchBounds(gray)
        if (hi <= lo) return gray.copyOf()
        val span = (hi - lo).toDouble()
        return IntArray(gray.size) { i ->
            floor((gray[i] - lo) * 255.0 / span + 0.5).toInt().coerceIn(0, 255)
        }
    }

    /** Bilinear resampling of a gray picture, pixel centres aligned. */
    fun scale(gray: IntArray, w: Int, h: Int, outW: Int, outH: Int): IntArray {
        if (outW == w && outH == h) return gray.copyOf()
        val out = IntArray(outW * outH)
        val sx = w.toDouble() / outW
        val sy = h.toDouble() / outH
        for (y in 0 until outH) {
            val fy = ((y + 0.5) * sy - 0.5).coerceIn(0.0, (h - 1).toDouble())
            val y0 = fy.toInt()
            val y1 = min(y0 + 1, h - 1)
            val ty = fy - y0
            for (x in 0 until outW) {
                val fx = ((x + 0.5) * sx - 0.5).coerceIn(0.0, (w - 1).toDouble())
                val x0 = fx.toInt()
                val x1 = min(x0 + 1, w - 1)
                val tx = fx - x0
                val top = gray[y0 * w + x0] * (1 - tx) + gray[y0 * w + x1] * tx
                val bottom = gray[y1 * w + x0] * (1 - tx) + gray[y1 * w + x1] * tx
                out[y * outW + x] = floor(top * (1 - ty) + bottom * ty + 0.5).toInt().coerceIn(0, 255)
            }
        }
        return out
    }

    /** The whole recipe: ARGB pixels to the strips Tesseract reads, top to bottom. */
    fun prepare(argb: IntArray, w: Int, h: Int): List<PreparedStrip> {
        require(argb.size == w * h) { "expected ${w * h} pixels, got ${argb.size}" }
        if (w <= 0 || h <= 0) return emptyList()
        var g = gray(argb)
        if (shouldInvert(g)) g = invert(g)
        val (outW, outH) = scaledSize(w, h)
        g = stretch(scale(g, w, h, outW, outH))
        return strips(outW, outH).map { rows ->
            val strip = g.copyOfRange(rows.first * outW, (rows.last + 1) * outW)
            PreparedStrip(outW, rows.last - rows.first + 1, strip)
        }
    }
}
