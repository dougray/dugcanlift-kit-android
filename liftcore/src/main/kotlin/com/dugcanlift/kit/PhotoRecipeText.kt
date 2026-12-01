package com.dugcanlift.kit

/**
 * How the text read from up to four pictures becomes the one text the caption editor's box
 * receives. The Kotlin twin of the iOS kit's `PhotoRecipeText` and the web's
 * `ocr/web/photo-text.js`; every build ends in this step, so a picture reads the same everywhere
 * once its lines are known.
 *
 * A picture is a list of blocks, a block a list of lines. Each line is trimmed (the parser's
 * whitespace set, as in every build) and an empty one
 * dropped; a block's lines are joined by "\n"; blocks, and pictures, are separated by one blank
 * line; an empty block or picture is dropped. No cleaning beyond that: the person checks the
 * split, and `IngredientParser` reads every number from the approved text.
 */
object PhotoRecipeText {
    const val MAX_PICTURES = 4

    /** The box's text: every non-empty block of every picture, in order, a blank line apart. */
    fun join(pictures: List<List<List<String>>>): String =
        pictures.flatMap { picture -> cleaned(picture) }
            .joinToString("\n\n") { it.joinToString("\n") }

    /**
     * One tall picture read in strips, back into its blocks. A strip's first line equal to the
     * previous strip's last line is the same line seen twice across the overlap: it is kept once,
     * and the two blocks it joins become one. Otherwise the strips' blocks follow each other.
     */
    fun joinStrips(strips: List<List<List<String>>>): List<List<String>> {
        val out = ArrayList<MutableList<String>>()
        for (strip in strips) {
            val blocks = cleaned(strip)
            if (blocks.isEmpty()) continue
            val last = out.lastOrNull()
            val first = blocks.first()
            if (last != null && last.last() == first.first()) {
                last += first.drop(1)
                blocks.drop(1).forEach { out += it.toMutableList() }
            } else {
                blocks.forEach { out += it.toMutableList() }
            }
        }
        return out
    }

    /**
     * 1 − (word-level edit distance ÷ the reference's word count), words split on whitespace and
     * compared lowercase; never below 0. The quality bar the Android and web readers are held to.
     */
    fun wordAccuracy(reference: String, read: String): Double {
        val ref = words(reference)
        val got = words(read)
        if (ref.isEmpty()) return if (got.isEmpty()) 1.0 else 0.0
        var previous = IntArray(got.size + 1) { it }
        for (i in 1..ref.size) {
            val current = IntArray(got.size + 1)
            current[0] = i
            for (j in 1..got.size) {
                val substitution = previous[j - 1] + if (ref[i - 1] == got[j - 1]) 0 else 1
                current[j] = minOf(substitution, previous[j] + 1, current[j - 1] + 1)
            }
            previous = current
        }
        return maxOf(0.0, 1.0 - previous[got.size].toDouble() / ref.size)
    }

    /** Split on the parser's whitespace set, as every build splits. */
    private fun words(text: String): List<String> =
        IngredientParser.normalizeWhitespace(text).lowercase().split(' ').filter { it.isNotEmpty() }

    /** Lines trimmed, empty lines and then empty blocks dropped. */
    private fun cleaned(blocks: List<List<String>>): List<List<String>> =
        blocks.map { block -> block.map(IngredientParser::trimmedOfWhitespace).filter { it.isNotEmpty() } }
            .filter { it.isNotEmpty() }
}
