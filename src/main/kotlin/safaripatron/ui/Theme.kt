package safaripatron.ui

import safaripatron.config.Config

/**
 * Menu color themes, named like the chat prefix styles. The Safari palette is the base; every other theme
 * turns its hues by [shift] degrees, so the menu keeps the same light and dark steps in another color.
 */
enum class Theme(val id: String, val label: String, val shift: Float, val gold: Int) {
    SAFARI("safari", "Safari", 0f, 0xFFE3C35A.toInt()),
    GOLD("gold", "Gold", -52f, 0xFFFFE9A8.toInt()),
    EMERALD("emerald", "Emerald", 45f, 0xFFE3C35A.toInt()),
    SUNSET("sunset", "Sunset", -78f, 0xFFFFD166.toInt()),
    AURORA("aurora", "Aurora", 78f, 0xFFC4A7F5.toInt()),
    ;

    private val cache = HashMap<Int, Int>()

    /** [argb] in this theme (Safari returns it unchanged). Gray and white stay as they are. */
    fun tint(argb: Int): Int {
        if (shift == 0f) return argb
        return cache.getOrPut(argb) { rotate(argb, shift) }
    }

    companion object {
        fun of(id: String?) = entries.firstOrNull { it.id.equals(id, true) } ?: SAFARI
        val current get() = of(Config.s.menuTheme)

        private fun rotate(argb: Int, degrees: Float): Int {
            val a = argb ushr 24
            val r = (argb shr 16 and 0xFF) / 255f
            val g = (argb shr 8 and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f
            val max = maxOf(r, g, b)
            val min = minOf(r, g, b)
            val l = (max + min) / 2
            val d = max - min
            if (d < 1e-4f) return argb
            val s = if (l > 0.5f) d / (2 - max - min) else d / (max + min)
            var h = when (max) {
                r -> ((g - b) / d + (if (g < b) 6 else 0))
                g -> ((b - r) / d + 2)
                else -> ((r - g) / d + 4)
            } * 60f
            h = ((h + degrees) % 360f + 360f) % 360f
            val q = if (l < 0.5f) l * (1 + s) else l + s - l * s
            val p = 2 * l - q
            fun channel(t0: Float): Int {
                var t = t0 / 360f
                if (t < 0) t += 1f
                if (t > 1) t -= 1f
                val v = when {
                    t < 1f / 6 -> p + (q - p) * 6 * t
                    t < 1f / 2 -> q
                    t < 2f / 3 -> p + (q - p) * (2f / 3 - t) * 6
                    else -> p
                }
                return (v * 255f + 0.5f).toInt().coerceIn(0, 255)
            }
            return (a shl 24) or (channel(h + 120) shl 16) or (channel(h) shl 8) or channel(h - 120)
        }
    }
}
