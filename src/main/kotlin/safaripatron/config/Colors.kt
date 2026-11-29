package safaripatron.config

import safaripatron.data.Critter
import safaripatron.resources.DropKind

/** ESP and floor drop colors, with your own picks from Customizations on top of the defaults. */
object Colors {
    const val NEEDED = 0xFFB04CFF.toInt()
    const val COIN = 0xFFFFAA00.toInt()
    const val BERRY = 0xFF66CCFF.toInt()
    const val WORM = 0xFFFF8C1A.toInt()
    const val SEEDS = 0xFFF2D7A0.toInt()
    const val NOT_NEEDED = 0xFF00FF00.toInt()
    const val UNKNOWN = 0xFFFF5555.toInt()

    private fun opaque(rgb: Int) = rgb or (0xFF shl 24)

    fun critter(c: Critter): Int = Config.s.critterColors[c.name]?.let(::opaque) ?: c.espColor

    /** notNeeded (Other Floor Drops) / unknown. */
    fun drop(key: String): Int = Config.s.dropColors[key]?.let(::opaque) ?: when (key) {
        "unknown" -> UNKNOWN
        else -> NOT_NEEDED
    }

    /** A priority drop's default color: foods and the coin have their own, the rest purple. */
    fun neededDefault(kind: DropKind?): Int = when (kind) {
        DropKind.BERRY -> BERRY
        DropKind.WORM -> WORM
        DropKind.SEEDS -> SEEDS
        DropKind.COIN -> COIN
        else -> NEEDED
    }

    /** A drop you still need (priority), in its own color. */
    fun dropNeeded(kind: DropKind?): Int =
        kind?.let { Config.s.dropColors["need_" + it.name] }?.let(::opaque) ?: neededDefault(kind)

    /** Your own color for [key] (Customizations, World and Sparkling), or [default]. */
    fun custom(key: String, default: Int): Int = Config.s.customColors[key]?.let(::opaque) ?: default

    /** A drop you don't need: always the Other Floor Drops color. */
    @Suppress("UNUSED_PARAMETER")
    fun dropNotNeeded(kind: DropKind?): Int = drop("notNeeded")
}
