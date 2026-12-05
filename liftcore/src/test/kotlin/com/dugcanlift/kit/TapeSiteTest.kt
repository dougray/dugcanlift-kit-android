package com.dugcanlift.kit

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tape sites and a day's `tm` on the wire. The shared site table is checked in the fixture test. */
class TapeSiteTest {

    @Test
    fun `thirteen sites in order with their codes`() {
        assertEquals(13, TapeSite.entries.size)
        assertEquals(listOf("n", "sh", "ch", "wa", "hi", "la", "ra", "lf", "rf", "lt", "rt", "lc", "rc"), TapeSite.entries.map { it.wireCode })
        assertEquals(TapeSite.LEFT_FOREARM, TapeSite.fromWireCode("lf"))
        assertEquals(TapeSite.RIGHT_CALF, TapeSite.fromBackupName("rightCalf"))
        assertEquals("Left arm", TapeSite.LEFT_ARM.label)
    }

    @Test
    fun `inches are rounded to a hundredth and survive a centimeter round trip`() {
        assertEquals(32.5, TapeSite.inches(82.55), 0.0)
        assertEquals(14.17, TapeSite.inches(36.0), 0.0)
        for (tenths in 300..1500) {
            val cm = tenths / 10.0
            assertEquals(cm, Math.round(TapeSite.centimeters(TapeSite.inches(cm)) * 10) / 10.0, 0.0)
        }
    }

    private fun payload(days: List<ShareDay>) = SharePayload(
        ShareClient("c1", "Jordan", null, null, null, "lb", null), null, "2026-12-01", "2026-12-02", 1L, days)

    private fun decode(json: String): SharePayload =
        (ShareLinkCodec.decode("1u" + CompactEncoding.base64Url(json.toByteArray())) as ShareDecodeResult.Success).payload

    @Test
    fun `tm round trips and a tm-only day is a day`() {
        val tape = mapOf(TapeSite.WAIST to 32.5, TapeSite.LEFT_ARM to 14.75, TapeSite.RIGHT_ARM to 15.0)
        val day = ShareDay(1, null, null, null, null, emptyList(), null, null, tape = tape)
        val json = ShareLinkCodec.buildJson(payload(listOf(day)))
        val tm = json.getJSONArray("d").getJSONObject(0).getJSONObject("tm")
        assertEquals(32.5, tm.getDouble("wa"), 0.0)
        val back = (ShareLinkCodec.decode(ShareLinkCodec.encodeFragment(payload(listOf(day)))) as ShareDecodeResult.Success).payload
        assertEquals(tape, back.days.single().tape)
    }

    @Test
    fun `a day without tape writes no tm`() {
        val day = ShareDay(0, null, null, 180.0, null, emptyList(), null, null)
        assertTrue(!ShareLinkCodec.buildJson(payload(listOf(day))).getJSONArray("d").getJSONObject(0).has("tm"))
        val empty = ShareDay(0, null, null, null, null, emptyList(), null, null, tape = emptyMap())
        assertEquals(0, ShareLinkCodec.buildJson(payload(listOf(empty))).getJSONArray("d").length())
    }

    @Test
    fun `a malformed tm drops only itself`() {
        val base = """{"v":1,"c":{"i":"c1","n":"J","u":"lb"},"r":"2026-12-01","t":"2026-12-02","z":1,"x":[],"d":[%s]}"""
        val notObject = decode(base.format("""{"k":0,"bw":180,"tm":[1,2]}""")).days.single()
        assertNull(notObject.tape)
        assertEquals(180.0, notObject.bodyweightLb!!, 0.0)
        val mixed = decode(base.format("""{"k":0,"tm":{"wa":32.5,"zz":10,"la":0,"ra":-1,"hi":"40","n":15}}""")).days.single()
        assertEquals(mapOf(TapeSite.NECK to 15.0, TapeSite.WAIST to 32.5), mixed.tape)
        val allBad = decode(base.format("""{"k":0,"bw":180,"tm":{"zz":10}}""")).days.single()
        assertNull(allBad.tape)
    }

    @Test
    fun `parseTape ignores anything but an object`() {
        assertNull(ShareLinkCodec.parseTape("wa"))
        assertNull(ShareLinkCodec.parseTape(JSONObject()))
    }
}
