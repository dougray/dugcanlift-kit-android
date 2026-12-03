package com.dugcanlift.kit

/**
 * The name a duplicated recipe or routine gets: "Turkey chili copy", then "Turkey chili copy 2",
 * the Finder's rule, compared ignoring case. The Kotlin twin of the iOS kit's `CopyName` and the
 * web's `cook/web/copy-name.js` (`LiftCopyName`); all three are checked against dugcanlift-kit's
 * `data/copy-name-cases.json`. Spec: LIFT superproject
 * `docs/superpowers/specs/2026-12-02-cook-fill-week-drag-collections-duplicate-design.md`, "31".
 */
object CopyName {

    /** What a blank name is read as. */
    const val UNTITLED = "Untitled"

    /** A trailing " copy" or " copy N" (any case, N ASCII digits): what a copy of a copy drops. */
    private val copySuffix = Regex("^(.*) [Cc][Oo][Pp][Yy](?: [0-9]+)?$", RegexOption.DOT_MATCHES_ALL)

    /**
     * The first of "base copy", "base copy 2", "base copy 3", ... that no name in [existing] equals,
     * both trimmed and lowercased. The base is [name] trimmed (the parser's whitespace set; blank
     * reads [UNTITLED]) with a trailing " copy" or " copy N" dropped and trimmed again, so a copy of "Chili copy" is
     * "Chili copy 2", never "Chili copy copy". [existing] is every name of the same kind: every
     * recipe for a recipe, every routine (all folders) for a routine.
     */
    fun next(name: String, existing: List<String>): String {
        val trimmed = IngredientParser.trimmedOfWhitespace(name).ifEmpty { UNTITLED }
        val base = copySuffix.matchEntire(trimmed)?.groupValues?.get(1)?.let(IngredientParser::trimmedOfWhitespace) ?: trimmed
        val taken = existing.mapTo(HashSet()) { key(it) }
        var n = 1
        while (true) {
            val candidate = if (n == 1) "$base copy" else "$base copy $n"
            if (key(candidate) !in taken) return candidate
            n++
        }
    }

    private fun key(name: String) = IngredientParser.trimmedOfWhitespace(name).lowercase()
}
