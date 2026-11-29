package safaripatron.ui

import safaripatron.config.Config

/**
 * Menu color themes, named like the chat prefix styles. The Safari palette is the base; every other theme
 * turns its hues by [shift] degrees, so the menu keeps the same light and dark steps in another color.
 */
enum class Theme(val id: String, val label: String, val shift: Float, val gold: Int,
                 /** Hand-picked colors for the Safari base colors; turning the hue made warm themes look brown. */
                 private val palette: Map<Int, Long> = emptyMap()) {
    SAFARI("safari", "Safari", 0f, 0xFFE3C35A.toInt()),
    /** Warm black with yellow gold, like the Gold chat prefix. */
    GOLD("gold", "Gold", 0f, 0xFFFFE066.toInt(), mapOf(
        Base.WINDOW to 0xF2100E08,
        Base.CARD to 0xFF18150C,
        Base.CARD_HOVER to 0xFF201C10,
        Base.BORDER to 0xFF3A3218,
        Base.BORDER_HOVER to 0xFF6B5A22,
        Base.HEADER to 0xFF1A170C,
        Base.HEADER_BORDER to 0xFF4A3E14,
        Base.FEATURE to 0xFF221D0C,
        Base.FEATURE_BORDER to 0xFFF5C518,
        Base.DIVIDER to 0xFF2A2412,
        Base.SELECTED to 0xFF2C250E,
        Base.TEXT to 0xFFFBF3DA,
        Base.MUTED to 0xFFC2B78F,
        Base.DIM to 0xFF9C9478,
        Base.FAINT to 0xFF7A735C,
        Base.GREEN to 0xFFFFE066,
        Base.PILL_ON to 0xFF463A0E,
        Base.PILL_ON_TEXT to 0xFFFFE066,
        Base.PILL_OFF to 0xFF2A2720,
        Base.SWITCH_OFF to 0xFF3E3826,
        Base.FEATURE_HOVER to 0xFF2B2410,
        Base.INPUT to 0xFF0C0A05,
        Base.POPUP to 0xFF0E0C07,
        Base.INSET to 0xFF15120A,
        Base.TRACK to 0xFF2E2816,
        Base.SOON to 0xFF5A5340,
    )),
    EMERALD("emerald", "Emerald", 45f, 0xFFE3C35A.toInt()),
    /** Dusk purple with red, orange and yellow, like the Sunset chat prefix. */
    SUNSET("sunset", "Sunset", 0f, 0xFFFFE066.toInt(), mapOf(
        Base.WINDOW to 0xF216111A,
        Base.CARD to 0xFF1F1720,
        Base.CARD_HOVER to 0xFF271D29,
        Base.BORDER to 0xFF3D2C3C,
        Base.BORDER_HOVER to 0xFF6A4A66,
        Base.HEADER to 0xFF201722,
        Base.HEADER_BORDER to 0xFF4A2F48,
        Base.FEATURE to 0xFF2B1A26,
        Base.FEATURE_BORDER to 0xFFFF5E57,
        Base.DIVIDER to 0xFF2A1F2B,
        Base.SELECTED to 0xFF32203A,
        Base.TEXT to 0xFFF7E4E2,
        Base.MUTED to 0xFFC6A8B2,
        Base.DIM to 0xFFA38A97,
        Base.FAINT to 0xFF7D6676,
        Base.GREEN to 0xFFFF9A3D,
        Base.PILL_ON to 0xFF4A2520,
        Base.PILL_ON_TEXT to 0xFFFF9A3D,
        Base.PILL_OFF to 0xFF2A2230,
        Base.SWITCH_OFF to 0xFF43334A,
        Base.FEATURE_HOVER to 0xFF33202E,
        Base.INPUT to 0xFF0F0B12,
        Base.POPUP to 0xFF120D15,
        Base.INSET to 0xFF1A131C,
        Base.TRACK to 0xFF33263A,
        Base.SOON to 0xFF5E4C5E,
    )),
    AURORA("aurora", "Aurora", 78f, 0xFFC4A7F5.toInt()),
    ;

    private val cache = HashMap<Int, Int>()

    /** [argb] in this theme (Safari returns it unchanged). Gray and white stay as they are. */
    fun tint(argb: Int): Int {
        palette[argb]?.let { return it.toInt() }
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

/** The Safari base colors (the values in [Ui]), so a theme can give each its own color. */
internal object Base {
    const val WINDOW = 0xF212170F.toInt()
    const val CARD = 0xFF1A2115.toInt()
    const val CARD_HOVER = 0xFF212B1B.toInt()
    const val BORDER = 0xFF33402B.toInt()
    const val BORDER_HOVER = 0xFF5A7048.toInt()
    const val HEADER = 0xFF1B2416.toInt()
    const val HEADER_BORDER = 0xFF2F4A22.toInt()
    const val FEATURE = 0xFF1F3317.toInt()
    const val FEATURE_BORDER = 0xFF5FA63A.toInt()
    const val DIVIDER = 0xFF26301F.toInt()
    const val SELECTED = 0xFF24371A.toInt()
    const val TEXT = 0xFFE8EFE0.toInt()
    const val MUTED = 0xFFA9B8A0.toInt()
    const val DIM = 0xFF8F9A88.toInt()
    const val FAINT = 0xFF6F7F66.toInt()
    const val GREEN = 0xFF8FD16A.toInt()
    const val PILL_ON = 0xFF2B4A1D.toInt()
    const val PILL_ON_TEXT = 0xFF9FE07A.toInt()
    const val PILL_OFF = 0xFF2A2F27.toInt()
    /** Same color as FEATURE_BORDER, so it follows that one. */
    const val SWITCH_OFF = 0xFF3A4234.toInt()
    const val FEATURE_HOVER = 0xFF26401C.toInt()
    const val INPUT = 0xFF0F140C.toInt()
    const val POPUP = 0xFF10160D.toInt()
    const val INSET = 0xFF161C12.toInt()
    const val TRACK = 0xFF2A3324.toInt()
    const val SOON = 0xFF4F5C48.toInt()
}
