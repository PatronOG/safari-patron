package safaripatron.sparkling

import safaripatron.data.Critters

/**
 * The critter in a "SPARKLING <name>" label. Matched against the known critter names, so anything
 * the game adds after the name ("SPARKLING Wumpa zZz", a distance...) doesn't end up in it.
 */
object SparklingName {
    private val label = Regex("""\bSPARKLING\s+(.+)""", RegexOption.IGNORE_CASE)
    private val firstWord = Regex("""^[A-Za-z]+""")
    /** Longest first, so a two-word name wins over a one-word name it starts with. */
    private val names by lazy { Critters.all.map { it.name }.sortedByDescending { it.length } }

    /** [clean] = the label without color codes. Null = not a sparkling label (or it's being captured). */
    fun parse(clean: String): String? {
        if (clean.startsWith("CAPTURING", ignoreCase = true)) return null
        val rest = label.find(clean)?.groupValues?.get(1)?.trim() ?: return null
        names.firstOrNull { n ->
            rest.startsWith(n, ignoreCase = true) && (rest.length == n.length || !rest[n.length].isLetter())
        }?.let { return it }
        // A critter we don't know yet: its first word
        return firstWord.find(rest)?.value
    }
}
