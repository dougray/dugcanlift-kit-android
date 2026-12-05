package com.dugcanlift.liftmap

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import java.util.Locale

/**
 * [MapsText]'s sentences that carry a value, read from this module's string
 * table so they follow the app's language (a per-app language included). The
 * numbers keep [MapsText]'s own formatting: a size in the reader's locale, the
 * coordinates of a new area always with a decimal point.
 */
internal class MapsWords(private val resources: Resources) {
    private val locale: Locale get() = resources.configuration.locales[0] ?: Locale.getDefault()

    /** [MapsText.fileSize], with "Zero KB" and "999 bytes" from the table. */
    fun fileSize(bytes: Long): String = when {
        bytes <= 0L -> resources.getString(R.string.liftmap_size_zero)
        bytes < 1_000L -> resources.getQuantityString(R.plurals.liftmap_size_bytes, bytes.toInt(), bytes.toInt())
        else -> MapsText.fileSize(bytes, locale)
    }

    /** "About 40 MB". */
    fun sizeText(bytes: Long): String = resources.getString(R.string.liftmap_size_about, fileSize(bytes))

    /** "24.8 MB · Nov 10, 2026". */
    fun detailLine(area: StreetArea): String =
        fileSize(area.bytes) + " · " + MapsText.date(area.downloadedAt, locale = locale)

    /** "Streets around 39.74, -104.99". */
    fun nameAround(point: Pair<Double, Double>): String =
        resources.getString(R.string.liftmap_streets_around, MapsText.coordinates(point))

    fun deleteTitle(area: StreetArea): String = resources.getString(R.string.liftmap_delete_title, area.name)
}

@Composable
internal fun rememberMapsWords(): MapsWords {
    val resources = LocalResources.current
    val configuration = LocalConfiguration.current
    return remember(resources, configuration) { MapsWords(resources) }
}
