package safaripatron.ui

import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.resources.Identifier
import safaripatron.SafariPatron
import kotlin.math.roundToInt

/** Safari Patron menu palette (forest green + gold, recolored by the menu [Theme]) and small drawing helpers. */
object Ui {
    val WINDOW get() = Theme.current.tint(0xF212170F.toInt())
    val CARD get() = Theme.current.tint(0xFF1A2115.toInt())
    val CARD_HOVER get() = Theme.current.tint(0xFF212B1B.toInt())
    val BORDER get() = Theme.current.tint(0xFF33402B.toInt())
    val BORDER_HOVER get() = Theme.current.tint(0xFF5A7048.toInt())
    val HEADER get() = Theme.current.tint(0xFF1B2416.toInt())
    val HEADER_BORDER get() = Theme.current.tint(0xFF2F4A22.toInt())
    val FEATURE get() = Theme.current.tint(0xFF1F3317.toInt())
    val FEATURE_BORDER get() = Theme.current.tint(0xFF5FA63A.toInt())
    val DIVIDER get() = Theme.current.tint(0xFF26301F.toInt())
    val SELECTED get() = Theme.current.tint(0xFF24371A.toInt())

    const val WHITE = 0xFFFFFFFF.toInt()
    val TEXT get() = Theme.current.tint(0xFFE8EFE0.toInt())
    val MUTED get() = Theme.current.tint(0xFFA9B8A0.toInt())
    val DIM get() = Theme.current.tint(0xFF8F9A88.toInt())
    val FAINT get() = Theme.current.tint(0xFF6F7F66.toInt())
    val GREEN get() = Theme.current.tint(0xFF8FD16A.toInt())
    val GOLD get() = Theme.current.gold

    const val PILL_GOLD = 0xFFC9A43A.toInt()
    const val PILL_GOLD_TEXT = 0xFF2A1F05.toInt()
    val PILL_ON get() = Theme.current.tint(0xFF2B4A1D.toInt())
    val PILL_ON_TEXT get() = Theme.current.tint(0xFF9FE07A.toInt())
    val PILL_OFF get() = Theme.current.tint(0xFF2A2F27.toInt())
    val PILL_OFF_TEXT get() = DIM
    val SWITCH_ON get() = Theme.current.tint(0xFF5FA63A.toInt())
    val SWITCH_OFF get() = Theme.current.tint(0xFF3A4234.toInt())

    /** Smaller backgrounds that used to be written out in the screens. */
    val FEATURE_HOVER get() = Theme.current.tint(0xFF26401C.toInt())
    val INPUT get() = Theme.current.tint(0xFF0F140C.toInt())
    val POPUP get() = Theme.current.tint(0xFF10160D.toInt())
    val INSET get() = Theme.current.tint(0xFF161C12.toInt())
    val TRACK get() = Theme.current.tint(0xFF2A3324.toInt())
    val SOON get() = Theme.current.tint(0xFF4F5C48.toInt())

    /** The Capsule Dawn emblem, one per menu theme. */
    private val LOGOS = HashMap<String, Identifier>()
    private fun logoFor(theme: Theme) = LOGOS.getOrPut(theme.id) {
        Identifier.fromNamespaceAndPath(SafariPatron.MOD_ID, "textures/gui/logo_${theme.id}.png")
    }

    /** Rectangle with 1px cut corners (reads as slightly rounded at GUI scale). */
    fun rounded(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int, color: Int) {
        if (w <= 2 || h <= 2) { g.fill(x, y, x + w, y + h, color); return }
        g.fill(x + 1, y, x + w - 1, y + h, color)
        g.fill(x, y + 1, x + w, y + h - 1, color)
    }

    fun box(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int, fill: Int, border: Int) {
        rounded(g, x, y, w, h, border)
        rounded(g, x + 1, y + 1, w - 2, h - 2, fill)
    }

    fun text(g: GuiGraphicsExtractor, font: Font, s: String, x: Int, y: Int, color: Int, scale: Float = 1f, shadow: Boolean = false) {
        if (scale == 1f) { g.text(font, s, x, y, color, shadow); return }
        g.pose().pushMatrix()
        g.pose().translate(x.toFloat(), y.toFloat())
        g.pose().scale(scale, scale)
        g.text(font, s, 0, 0, color, shadow)
        g.pose().popMatrix()
    }

    /**
     * [text] one character at a time, each in the theme's gradient color at a point that keeps sliding along
     * (the Sparkling panel's title, registered sparklings in the Critterdex).
     */
    fun wave(g: GuiGraphicsExtractor, font: Font, text: String, x: Float, y: Float, scale: Float = 1f, alpha: Int = 0xFF,
             time: Double = System.currentTimeMillis() / 1000.0) {
        val style = safaripatron.Brand.Style.of(Theme.current.id)
        g.pose().pushMatrix()
        g.pose().translate(x, y)
        g.pose().scale(scale, scale)
        var cx = 0
        text.forEachIndexed { i, ch ->
            val s = ch.toString()
            // Back and forth along the colors, so the wave never jumps
            val p = ((i.toDouble() / text.length) * .8 + time * .45) % 2.0
            val t = if (p > 1.0) 2.0 - p else p
            g.text(font, s, cx, 0, (alpha shl 24) or safaripatron.Brand.colorAt(style, t), true)
            cx += font.width(s)
        }
        g.pose().popMatrix()
    }

    /** Cuts the text with "…" so it fits in maxW pixels. */
    fun fit(font: Font, s: String, maxW: Int): String {
        if (font.width(s) <= maxW) return s
        var t = s
        while (t.isNotEmpty() && font.width("$t…") > maxW) t = t.dropLast(1)
        return "$t…"
    }

    /** Splits text into lines of at most maxW pixels (by words); the last allowed line is cut with "…". */
    fun wrap(font: Font, s: String, maxW: Int, maxLines: Int): List<String> {
        val lines = ArrayList<String>()
        var cur = ""
        for (word in s.split(' ')) {
            val next = if (cur.isEmpty()) word else "$cur $word"
            if (font.width(next) <= maxW || cur.isEmpty()) cur = next
            else { lines.add(cur); cur = word }
        }
        if (cur.isNotEmpty()) lines.add(cur)
        // A color code keeps going on the next line, like it does in chat
        var carry = ""
        for (i in lines.indices) {
            lines[i] = carry + lines[i]
            carry = lastColor(lines[i])
        }
        if (lines.size <= maxLines) return lines.map { fit(font, it, maxW) }
        val kept = lines.take(maxLines).toMutableList()
        kept[maxLines - 1] = fit(font, lines.drop(maxLines - 1).joinToString(" "), maxW)
        return kept
    }

    /** The last color code in [s] ("§c"), or "" when there is none or it was reset with §r. */
    private fun lastColor(s: String): String {
        var i = s.length - 2
        while (i >= 0) {
            if (s[i] == '§') {
                val c = s[i + 1].lowercaseChar()
                if (c == 'r') return ""
                if (c in '0'..'9' || c in 'a'..'f') return "§$c"
            }
            i--
        }
        return ""
    }

    /** Small pill label; returns its width. */
    fun pill(g: GuiGraphicsExtractor, font: Font, s: String, x: Int, y: Int, bg: Int, fg: Int): Int {
        val w = font.width(s) + 8
        rounded(g, x, y, w, 11, bg)
        g.text(font, s, x + 4, y + 2, fg, false)
        return w
    }

    fun switch(g: GuiGraphicsExtractor, x: Int, y: Int, on: Boolean) {
        rounded(g, x, y, 20, 10, if (on) SWITCH_ON else SWITCH_OFF)
        val kx = if (on) x + 11 else x + 1
        rounded(g, kx, y + 1, 8, 8, WHITE)
    }

    fun logo(g: GuiGraphicsExtractor, x: Int, y: Int, size: Int, theme: Theme = Theme.current) {
        g.blit(RenderPipelines.GUI_TEXTURED, logoFor(theme), x, y, 0f, 0f, size, size, 128, 128, 128, 128, -1)
    }

    /** Up/Down scroll one step, Page Up/Page Down ten, Home/End to the ends; null for any other key. */
    fun scrollKey(key: Int): Int? = when (key) {
        com.mojang.blaze3d.platform.InputConstants.KEY_UP -> -1
        com.mojang.blaze3d.platform.InputConstants.KEY_DOWN -> 1
        com.mojang.blaze3d.platform.InputConstants.KEY_PAGEUP -> -10
        com.mojang.blaze3d.platform.InputConstants.KEY_PAGEDOWN -> 10
        com.mojang.blaze3d.platform.InputConstants.KEY_HOME -> -100_000
        com.mojang.blaze3d.platform.InputConstants.KEY_END -> 100_000
        else -> null
    }

    /**
     * A scroll bar whose knob can be dragged, or clicked anywhere along it to jump there.
     * Each frame the screen calls [draw] (or [hide]); its mouse events go to [press], [drag] and [release].
     */
    class ScrollBar(private val get: () -> Int, private val set: (Int) -> Unit) {
        private var x = 0; private var top = 0; private var track = 0; private var knob = 0; private var max = 0
        private var shown = false
        private var grab = -1

        fun hide() { shown = false }

        fun draw(g: GuiGraphicsExtractor, x: Int, top: Int, bottom: Int, knobH: Int, max: Int, color: Int, width: Int = 2) {
            this.x = x; this.top = top; track = bottom - top; this.max = max
            knob = knobH.coerceIn(4, track.coerceAtLeast(4))
            shown = max > 0 && track > knob
            if (!shown) return
            val ky = knobY()
            // Under the mouse (or held) the bar shows its track and the knob grows a pixel each side and lights up
            val hot = grab >= 0 || hovered()
            if (hot) {
                g.fill(x - 1, top, x + width + 1, top + track, 0x22FFFFFF)
                g.fill(x - 1, ky, x + width + 1, ky + knob, if (grab >= 0) WHITE else TEXT)
            } else g.fill(x, ky, x + width, ky + knob, color)
        }

        /** The mouse is over the bar (the same area that takes a click). */
        private fun hovered(): Boolean {
            val mc = net.minecraft.client.Minecraft.getInstance()
            val win = mc.window
            if (win.screenWidth <= 0 || win.screenHeight <= 0) return false
            val mx = mc.mouseHandler.xpos() * win.guiScaledWidth / win.screenWidth
            val my = mc.mouseHandler.ypos() * win.guiScaledHeight / win.screenHeight
            return mx >= x - 4 && mx <= x + 6 && my >= top && my <= top + track
        }

        private fun knobY() = top + (track - knob) * get().coerceIn(0, max) / max

        /** A click on the bar (a few pixels either side count): true if it took it. */
        fun press(mx: Double, my: Double): Boolean {
            if (!shown || mx < x - 4 || mx > x + 6 || my < top || my > top + track) return false
            val ky = knobY()
            grab = if (my >= ky && my <= ky + knob) (my - ky).toInt() else knob / 2
            drag(my)
            return true
        }

        fun drag(my: Double): Boolean {
            if (grab < 0) return false
            val t = ((my - grab - top) / (track - knob).coerceAtLeast(1)).coerceIn(0.0, 1.0)
            set((t * max).roundToInt())
            return true
        }

        fun release(): Boolean { val was = grab >= 0; grab = -1; return was }
    }

    class Hit(val x: Int, val y: Int, val w: Int, val h: Int, val action: () -> Unit) {
        fun contains(px: Double, py: Double) = px >= x && px < x + w && py >= y && py < y + h
    }

    fun inside(mx: Int, my: Int, x: Int, y: Int, w: Int, h: Int) = mx >= x && mx < x + w && my >= y && my < y + h
}
