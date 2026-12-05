package com.dugcanlift.kit

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import java.security.MessageDigest

/**
 * [PhotoPreparation] against dugcanlift-kit's `ocr/preparation.json` and the hand-worked vectors
 * in `ocr/preparation-cases.json`, copied byte for byte into `fixtures/ocr/` with the matching
 * lines of `ocr/ocr-files.sha256`. The web's `photo-text.js` runs the same vectors. Never edit
 * these copies here, and never regenerate them from this code.
 */
class PhotoPreparationCasesTest {
    private fun bytes(name: String) = javaClass.getResourceAsStream("/fixtures/ocr/$name")!!.readBytes()
    private fun json(name: String) = JSONObject(String(bytes(name), Charsets.UTF_8))
    private fun ints(a: JSONArray) = IntArray(a.length()) { a.getInt(it) }

    @Test
    fun theCopiesAreTheKitsBytes() {
        val lines = String(bytes("ocr-files.sha256"), Charsets.UTF_8).lines()
            .mapNotNull { Regex("""^([0-9a-f]{64}) {2}(.+)$""").find(it)?.destructured }
            .associate { (sum, path) -> path to sum }
        for (name in listOf("preparation.json", "preparation-cases.json")) {
            val actual = MessageDigest.getInstance("SHA-256").digest(bytes(name)).joinToString("") { "%02x".format(it) }
            assertEquals("$name: copy dugcanlift-kit/ocr/$name and ocr-files.sha256 over together", lines[name], actual)
        }
    }

    @Test
    fun theConstantsArePreparationJson() {
        val p = json("preparation.json")
        val luma = p.getJSONArray("lumaWeights")
        assertEquals(PhotoPreparation.LUMA_WEIGHTS.toList(), (0 until luma.length()).map { luma.getDouble(it) })
        assertEquals(PhotoPreparation.INVERT_BELOW_MEAN, p.getDouble("invertBelowMean"), 0.0)
        assertEquals(PhotoPreparation.MIN_SHORT_SIDE_PX, p.getInt("minShortSidePx"))
        assertEquals(PhotoPreparation.MAX_LONG_SIDE_PX, p.getInt("maxLongSidePx"))
        assertEquals(PhotoPreparation.STRIP_ASPECT, p.getDouble("stripAspect"), 0.0)
        assertEquals(PhotoPreparation.STRIP_OVERLAP_PX, p.getInt("stripOverlapPx"))
        assertEquals(PhotoPreparation.STRETCH_LOW_PERCENTILE, p.getInt("stretchLowPercentile"))
        assertEquals(PhotoPreparation.STRETCH_HIGH_PERCENTILE, p.getInt("stretchHighPercentile"))
        assertEquals(8, p.length())
    }

    @Test
    fun everyVector() {
        val cases = json("preparation-cases.json")
        cases.getJSONArray("gray").forEachObject { c ->
            val rgb = c.getJSONArray("rgb")
            val argb = (0xFF shl 24) or (rgb.getInt(0) shl 16) or (rgb.getInt(1) shl 8) or rgb.getInt(2)
            assertEquals("gray $rgb", c.getInt("gray"), PhotoPreparation.gray(intArrayOf(argb))[0])
        }
        cases.getJSONArray("invert").forEachObject { c ->
            assertEquals("invert ${c.getJSONArray("gray")}", c.getBoolean("inverts"), PhotoPreparation.shouldInvert(ints(c.getJSONArray("gray"))))
        }
        cases.getJSONArray("scale").forEachObject { c ->
            val w = c.getInt("w")
            val h = c.getInt("h")
            val (outW, outH) = PhotoPreparation.scaledSize(w, h)
            assertEquals("scale $w x $h", c.getInt("outW") to c.getInt("outH"), outW to outH)
            val strips = c.getJSONArray("strips")
            val expected = (0 until strips.length()).map { strips.getJSONArray(it).let { s -> s.getInt(0) until s.getInt(1) } }
            assertEquals("strips $w x $h", expected, PhotoPreparation.strips(outW, outH))
        }
        cases.getJSONArray("stretch").forEachObject { c ->
            val gray = ints(c.getJSONArray("gray"))
            val out = PhotoPreparation.stretch(gray)
            if (c.has("out")) {
                assertEquals("stretch ${c.getJSONArray("gray")}", ints(c.getJSONArray("out")).toList(), out.toList())
            } else {
                // A long input pins only some values: each picked gray value and what it becomes.
                val picked = ints(c.getJSONArray("picked"))
                val expected = ints(c.getJSONArray("pickedOut"))
                assertEquals("stretch picked $picked", expected.toList(), picked.map { out[gray.indexOf(it)] })
            }
        }
    }

    private fun JSONArray.forEachObject(block: (JSONObject) -> Unit) = (0 until length()).forEach { block(getJSONObject(it)) }
}
