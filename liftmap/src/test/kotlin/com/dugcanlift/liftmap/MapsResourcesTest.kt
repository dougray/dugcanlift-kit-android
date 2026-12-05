package com.dugcanlift.liftmap

import android.content.res.Resources
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import java.util.UUID

/**
 * The screens read their words from the string table. In English the table
 * must say exactly what [MapsText] says, so moving the words there changed no
 * screen; under `es` it says them in Spanish.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MapsResourcesTest {
    private val res: Resources get() = RuntimeEnvironment.getApplication().resources

    private val area = StreetArea(
        UUID.randomUUID(), "Home", MapBounds(39.0, -105.0, 40.0, -104.0), 10,
        Instant.parse("2026-11-10T12:00:00Z"), 24_800_000,
    )

    @Test @Config(qualifiers = "en-rUS")
    fun theEnglishTableIsMapsTextWordForWord() {
        val pairs = mapOf(
            R.string.liftmap_title to MapsText.TITLE,
            R.string.liftmap_footer to MapsText.FOOTER,
            R.string.liftmap_none to MapsText.NONE,
            R.string.liftmap_not_finished to MapsText.NOT_FINISHED,
            R.string.liftmap_around_here to MapsText.AROUND_HERE,
            R.string.liftmap_around_last_run to MapsText.AROUND_LAST_RUN,
            R.string.liftmap_for_route to MapsText.FOR_ROUTE,
            R.string.liftmap_route_area_name to MapsText.ROUTE_AREA_NAME,
            R.string.liftmap_update to MapsText.UPDATE,
            R.string.liftmap_delete to MapsText.DELETE,
            R.string.liftmap_try_again to MapsText.TRY_AGAIN,
            R.string.liftmap_cancel to MapsText.CANCEL,
            R.string.liftmap_delete_message to MapsText.DELETE_MESSAGE,
            R.string.liftmap_sheet_title to MapsText.SHEET_TITLE,
            R.string.liftmap_download to MapsText.DOWNLOAD,
            R.string.liftmap_streets_within to MapsText.STREETS_WITHIN,
            R.string.liftmap_downloading to MapsText.DOWNLOADING,
            R.string.liftmap_source to MapsText.SOURCE,
            R.string.liftmap_server_learns to MapsText.SERVER_LEARNS,
            R.string.liftmap_failure to MapsText.FAILURE,
        )
        for ((id, english) in pairs) assertEquals(english, res.getString(id))
        assertEquals("Route", res.getString(R.string.liftmap_route))

        val words = MapsWords(res)
        val us = Locale.US
        for (bytes in listOf(0L, 1L, 2L, 999L, 25_000L, 24_800_000L, 1_234_000_000L)) {
            assertEquals(MapsText.fileSize(bytes, us), words.fileSize(bytes))
        }
        assertEquals(MapsText.sizeText(40_000_000), words.sizeText(40_000_000))
        assertEquals(MapsText.nameAround(39.7392 to -104.9903), words.nameAround(39.7392 to -104.9903))
        assertEquals(MapsText.deleteTitle(area), words.deleteTitle(area))
        assertEquals(MapsText.detailLine(area, ZoneId.systemDefault(), us), words.detailLine(area))
    }

    @Test @Config(qualifiers = "es")
    fun theMapsCardReadsSpanishUnderEs() {
        assertEquals("Mapas", res.getString(R.string.liftmap_title))
        assertEquals("Descargar las calles de esta ruta", res.getString(R.string.liftmap_for_route))
        val words = MapsWords(res)
        assertEquals("¿Eliminar Home?", words.deleteTitle(area))
        assertEquals("Calles alrededor de 39.74, -104.99", words.nameAround(39.7392 to -104.9903))
        assertEquals("1 byte", words.fileSize(1))
        assertEquals("Aproximadamente 24,8 MB", words.sizeText(24_800_000))
    }
}
