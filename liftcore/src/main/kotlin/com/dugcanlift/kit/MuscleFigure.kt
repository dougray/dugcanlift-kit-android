package com.dugcanlift.kit

import org.json.JSONObject

/**
 * One of the 17 muscles the exercise dictionary names as an exercise's `primaryMuscle`. [id] is
 * that dictionary string, lowercase, with spaces: an identity, not a label. [title] is the plain
 * English name; an app that speaks another language maps the enum to its own string, as it does
 * for [ShoppingAisle] and [TapeSite]. First-pass Spanish, every entry needing review, copied from
 * the iOS kit's catalog:
 *
 * abdominals Abdominales, abductors Abductores, adductors Aductores, biceps Bíceps, calves
 * Pantorrillas, chest Pecho, forearms Antebrazos, glutes Glúteos, hamstrings Isquiotibiales, lats
 * Dorsales, lower back Espalda baja, middle back Espalda media, neck Cuello, quadriceps
 * Cuádriceps, shoulders Hombros, traps Trapecios, triceps Tríceps.
 *
 * The Kotlin twin of the iOS kit's `MuscleRegion`.
 */
enum class MuscleRegion(val id: String, val title: String) {
    ABDOMINALS("abdominals", "Abdominals"),
    ABDUCTORS("abductors", "Abductors"),
    ADDUCTORS("adductors", "Adductors"),
    BICEPS("biceps", "Biceps"),
    CALVES("calves", "Calves"),
    CHEST("chest", "Chest"),
    FOREARMS("forearms", "Forearms"),
    GLUTES("glutes", "Glutes"),
    HAMSTRINGS("hamstrings", "Hamstrings"),
    LATS("lats", "Lats"),
    LOWER_BACK("lower back", "Lower back"),
    MIDDLE_BACK("middle back", "Middle back"),
    NECK("neck", "Neck"),
    QUADRICEPS("quadriceps", "Quadriceps"),
    SHOULDERS("shoulders", "Shoulders"),
    TRAPS("traps", "Traps"),
    TRICEPS("triceps", "Triceps");

    companion object {
        /**
         * The region a dictionary string names, or null. Case, surrounding spaces, and `_` or `-`
         * between words are forgiven; anything else is null, so a muscle added to the data later
         * never crashes a screen.
         */
        fun resolve(raw: String?): MuscleRegion? {
            if (raw == null) return null
            val cleaned = raw.replace('_', ' ').replace('-', ' ').trim().lowercase()
            return entries.firstOrNull { it.id == cleaned }
        }
    }
}

/**
 * How dark each region is drawn, 0..1. A region with no entry is not worked. Depth means "more
 * sets", never good or bad.
 */
data class MuscleShading(val tints: Map<MuscleRegion, Double> = emptyMap()) {
    companion object {
        /**
         * Every named muscle, fully shaded. Names the figure has no region for are left out of the
         * shading (the text still names them).
         */
        fun ofWorked(worked: List<String>): MuscleShading {
            val tints = LinkedHashMap<MuscleRegion, Double>()
            for (name in worked) {
                val region = MuscleRegion.resolve(name) ?: continue
                tints[region] = 1.0
            }
            return MuscleShading(tints)
        }

        /**
         * Shaded by how many sets each muscle had, the busiest at 1.0. A worked muscle never fades
         * below [floor], so one set is still visible. Names the figure has no region for, and
         * counts of zero or less, are ignored.
         */
        fun ofSets(setsByMuscle: Map<String, Int>, floor: Double = 0.25): MuscleShading {
            val counts = LinkedHashMap<MuscleRegion, Int>()
            for ((name, sets) in setsByMuscle) {
                if (sets <= 0) continue
                val region = MuscleRegion.resolve(name) ?: continue
                counts[region] = (counts[region] ?: 0) + sets
            }
            val top = (counts.values.maxOrNull() ?: 0).toDouble()
            val tints = LinkedHashMap<MuscleRegion, Double>()
            for ((region, sets) in counts) tints[region] = maxOf(floor, sets.toDouble() / top)
            return MuscleShading(tints)
        }
    }
}

/**
 * The words [MuscleFigure.describeWorked] writes. [title] names a region and [worked] is given the
 * already-joined list ("glutes, quadriceps"). First-pass Spanish, needing review: "Trabajados: %s"
 * (region names in [MuscleRegion]'s doc comment).
 */
class MuscleFigureWords(
    val title: (MuscleRegion) -> String = { it.title },
    val worked: (list: String) -> String = { "Worked: $it" }
)

/** A drawn view of the body. [id] is the key the figure's JSON uses. */
enum class MuscleFacing(val id: String) { FRONT("front"), BACK("back") }

/**
 * The drawn body: a front and a back outline, and for each view the paths of the regions drawn in
 * it. Original artwork stored as dugcanlift-kit's `data/muscle-figure.json` and bundled here byte
 * for byte as the resource `/muscle-figure.json`; a test pins its checksum. Paths use only the
 * absolute commands M L C Z, in the [viewBox] coordinate space. Each app draws them with its own
 * platform's path type. The Kotlin twin of the iOS kit's `MuscleFigure`.
 */
class MuscleFigure private constructor(
    /** x, y, width, height of the drawing; all zero when the file could not be read. */
    val viewBox: List<Double>,
    private val outlines: Map<MuscleFacing, String>,
    private val regions: Map<MuscleFacing, Map<MuscleRegion, List<String>>>
) {
    fun outline(facing: MuscleFacing): String = outlines[facing] ?: ""

    fun paths(facing: MuscleFacing, region: MuscleRegion): List<String> = regions[facing]?.get(region) ?: emptyList()

    /** The views a region is drawn in: chest is front only, lats back only. */
    fun facings(showing: MuscleRegion): List<MuscleFacing> =
        MuscleFacing.entries.filter { paths(it, showing).isNotEmpty() }

    companion object {
        /**
         * The figure the kit ships. A file that cannot be read gives an empty figure that draws
         * nothing; the tests are what catch that.
         */
        val shared: MuscleFigure by lazy { parse(bundledBytes()) }

        /** The bundled file's bytes, for the checksum test. */
        fun bundledBytes(): ByteArray? =
            MuscleFigure::class.java.getResourceAsStream("/muscle-figure.json")?.use { it.readBytes() }

        private fun empty(): MuscleFigure = MuscleFigure(listOf(0.0, 0.0, 0.0, 0.0), emptyMap(), emptyMap())

        private fun parse(bytes: ByteArray?): MuscleFigure {
            if (bytes == null) return empty()
            return try {
                val root = JSONObject(String(bytes, Charsets.UTF_8))
                val box = root.getJSONArray("viewBox")
                if (box.length() != 4) return empty()
                val views = root.getJSONObject("views")
                val outlines = LinkedHashMap<MuscleFacing, String>()
                val regions = LinkedHashMap<MuscleFacing, Map<MuscleRegion, List<String>>>()
                for (facing in MuscleFacing.entries) {
                    val view = views.optJSONObject(facing.id) ?: continue
                    outlines[facing] = view.getString("outline")
                    val byRegion = LinkedHashMap<MuscleRegion, List<String>>()
                    val drawn = view.getJSONObject("regions")
                    for (name in drawn.keys()) {
                        val region = MuscleRegion.resolve(name) ?: continue
                        val array = drawn.getJSONArray(name)
                        byRegion[region] = List(array.length()) { array.getString(it) }
                    }
                    regions[facing] = byRegion
                }
                MuscleFigure(List(4) { box.getDouble(it) }, outlines, regions)
            } catch (e: org.json.JSONException) {
                empty()
            }
        }

        /**
         * "Worked: glutes, quadriceps": the text equivalent of the figure, read by TalkBack and
         * shown in a list row. Sorted, each muscle once; a name the figure has no region for is
         * still named, lowercased as given. Nothing worked, or blank names only, gives null.
         */
        fun describeWorked(worked: List<String>, words: MuscleFigureWords = MuscleFigureWords()): String? {
            val seen = HashSet<String>()
            val names = ArrayList<String>()
            for (raw in worked) {
                val trimmed = raw.trim()
                if (trimmed.isEmpty()) continue
                val region = MuscleRegion.resolve(trimmed)
                val shown = if (region != null) words.title(region).lowercase() else trimmed.lowercase()
                if (seen.add(shown)) names.add(shown)
            }
            if (names.isEmpty()) return null
            return words.worked(names.sorted().joinToString(", "))
        }

        /** The same, for one exercise's optional primary muscle. */
        fun describePrimary(primary: String?, words: MuscleFigureWords = MuscleFigureWords()): String? =
            describeWorked(if (primary == null) emptyList() else listOf(primary), words)
    }
}
