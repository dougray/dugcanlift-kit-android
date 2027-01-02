package com.dugcanlift.kit

/**
 * The stretches in the exercise dictionary, by the body region they work. Plain values in and
 * out, so the kit needs no database: an app reads its records from its own dictionary and hands
 * over the few fields this needs. The Kotlin twin of the iOS kit's `StretchFinder`.
 */
object StretchFinder {

    /** The fields of a dictionary record this needs. */
    data class Record(val id: String, val name: String, val category: String?, val primaryMuscle: String?)

    /** [region] is the one the figure has for the record's muscle, or null (it still lists under "all"). */
    data class Item(val id: String, val name: String, val region: MuscleRegion?)

    /**
     * Stretches (category "stretching", any case) sorted by name, ignoring case. A [region] keeps
     * only those that work it; null keeps them all.
     */
    fun stretches(records: List<Record>, region: MuscleRegion?): List<Item> =
        records
            .filter { (it.category ?: "").lowercase() == "stretching" }
            .map { Item(it.id, it.name, MuscleRegion.resolve(it.primaryMuscle)) }
            .filter { region == null || it.region == region }
            .sortedWith { a, b -> a.name.compareTo(b.name, ignoreCase = true) }
}
