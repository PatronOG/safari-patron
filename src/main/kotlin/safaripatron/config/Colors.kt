package safaripatron.config

import safaripatron.data.Critter
import safaripatron.resources.DropKind

/** ESP and floor drop colors, with your own picks from Customizations on top of the defaults. */
object Colors {
    const val NEEDED = 0xFFB04CFF.toInt()
    const val COIN = 0xFFFFAA00.toInt()
    const val NOT_NEEDED = 0xFF00FF00.toInt()
    const val UNKNOWN = 0xFFFF5555.toInt()

    private fun opaque(rgb: Int) = rgb or (0xFF shl 24)

    fun critter(c: Critter): Int = Config.s.critterColors[c.name]?.let(::opaque) ?: c.espColor

    /** needed / coin / notNeeded / unknown. */
    fun drop(key: String): Int = Config.s.dropColors[key]?.let(::opaque) ?: when (key) {
        "needed" -> NEEDED
        "coin" -> COIN
        "unknown" -> UNKNOWN
        else -> NOT_NEEDED
    }

    /** Your own color for [key] (Customizations, World and Sparkling), or [default]. */
    fun custom(key: String, default: Int): Int = Config.s.customColors[key]?.let(::opaque) ?: default

    /** A drop you don't need: its own color if you picked one, else the Not Needed color. */
    fun dropNotNeeded(kind: DropKind?): Int =
        kind?.let { Config.s.dropColors[it.name] }?.let(::opaque) ?: drop("notNeeded")
}
