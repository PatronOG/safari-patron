package safaripatron.ui

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import safaripatron.config.Config

/** Color picker for a Customizations color row: a saturation / brightness square with a hue strip, hex code and palette. */
class ColorPickerScreen(private val item: SettingsModel.ColorPick, private val parent: Screen?) :
    Screen(Component.literal(item.name)) {

    private var hue = 0f
    private var sat = 0f
    private var bri = 0f
    private lateinit var hex: EditBox
    private var dragging = -1
    private val hits = ArrayList<Ui.Hit>()
    private var x0 = 0; private var y0 = 0
    private val w = 284; private val h = 148
    private var settingHex = false

    companion object {
        val PALETTE = listOf(
            0xFFFFFF, 0xC0C0C0, 0x808080, 0x404040, 0xFF5555, 0xAA0000, 0xFFAA00, 0xFFD54F,
            0xFFFF55, 0xC6FF00, 0x55FF55, 0x00AA00, 0x00FFAA, 0x55FFFF, 0x00AAAA, 0x40C4FF,
            0x5555FF, 0x0000AA, 0xB04CFF, 0xAA00AA, 0xFF55FF, 0xFF4FA3, 0xFF8A65, 0x8D6E63,
        )
        /** The saturation / brightness square and the hue strip next to it. */
        private const val SQ = 100
        private const val HUE_W = 10
    }

    private val rgb get() = hsb(hue, sat, bri)

    /** Hue, saturation, brightness (0..1) to 0xRRGGBB. */
    private fun hsb(h: Float, s: Float, v: Float): Int {
        val hh = (h - kotlin.math.floor(h)) * 6f
        val i = hh.toInt().coerceIn(0, 5)
        val f = hh - i
        val p = v * (1 - s); val q = v * (1 - s * f); val t = v * (1 - s * (1 - f))
        val (r, g, b) = when (i) {
            0 -> Triple(v, t, p); 1 -> Triple(q, v, p); 2 -> Triple(p, v, t)
            3 -> Triple(p, q, v); 4 -> Triple(t, p, v); else -> Triple(v, p, q)
        }
        return ((r * 255 + .5f).toInt() shl 16) or ((g * 255 + .5f).toInt() shl 8) or (b * 255 + .5f).toInt()
    }

    private fun load(rgb: Int) {
        val r = (rgb shr 16 and 0xFF) / 255f; val g = (rgb shr 8 and 0xFF) / 255f; val b = (rgb and 0xFF) / 255f
        val max = maxOf(r, g, b); val min = minOf(r, g, b); val d = max - min
        bri = max
        sat = if (max == 0f) 0f else d / max
        if (d == 0f) return // gray: keep the hue the slider was on
        var h = when (max) { r -> (g - b) / d % 6f; g -> (b - r) / d + 2f; else -> (r - g) / d + 4f } / 6f
        if (h < 0) h += 1f
        hue = h
    }

    private fun hexText(rgb: Int) = "#%06X".format(rgb)

    /** Saves the color and shows it in the hex field. */
    private fun commit(updateHex: Boolean = true) {
        item.set(rgb)
        if (updateHex && ::hex.isInitialized) { settingHex = true; hex.value = hexText(rgb); settingHex = false }
    }

    override fun init() {
        x0 = (width - w) / 2
        y0 = ((height - h) / 2).coerceAtLeast(4)
        load(item.get())
        hex = EditBox(font, rightX + 50, y0 + 37, 60, 10, Component.literal("Hex"))
        hex.setBordered(false)
        hex.setMaxLength(7)
        hex.value = hexText(item.get())
        hex.setResponder { v ->
            if (settingHex) return@setResponder
            val clean = v.removePrefix("#")
            if (clean.length == 6) clean.toIntOrNull(16)?.let { load(it); commit(updateHex = false) }
        }
        addRenderableWidget(hex)
    }

    private val sqX get() = x0 + 10
    private val sqY get() = y0 + 22
    private val hueX get() = sqX + SQ + 6
    private val rightX get() = hueX + HUE_W + 12

    override fun extractRenderState(g: GuiGraphicsExtractor, mx: Int, my: Int, delta: Float) {
        hits.clear()
        Ui.rounded(g, x0, y0, w, h, Ui.WINDOW)
        Ui.text(g, font, item.name, x0 + 10, y0 + 8, Ui.WHITE, 1f, true)
        val now = rgb

        // Saturation left to right, brightness top to bottom: each column fades from the bright color to black
        for (k in 0 until SQ) {
            val top = hsb(hue, k / (SQ - 1f), 1f) or (0xFF shl 24)
            g.fillGradient(sqX + k, sqY, sqX + k + 1, sqY + SQ, top, 0xFF000000.toInt())
        }
        outline(g, sqX - 1, sqY - 1, SQ + 2, SQ + 2)
        val cx = sqX + (sat * (SQ - 1)).toInt()
        val cy = sqY + ((1f - bri) * (SQ - 1)).toInt()
        val ring = if (bri > .6f && sat < .5f) 0xFF000000.toInt() else Ui.WHITE
        g.fill(cx - 3, cy - 3, cx + 4, cy - 2, ring); g.fill(cx - 3, cy + 3, cx + 4, cy + 4, ring)
        g.fill(cx - 3, cy - 2, cx - 2, cy + 3, ring); g.fill(cx + 3, cy - 2, cx + 4, cy + 3, ring)

        // Hue strip
        for (k in 0 until SQ) g.fill(hueX, sqY + k, hueX + HUE_W, sqY + k + 1, hsb(k / (SQ - 1f), 1f, 1f) or (0xFF shl 24))
        outline(g, hueX - 1, sqY - 1, HUE_W + 2, SQ + 2)
        val hy = sqY + (hue * (SQ - 1)).toInt()
        g.fill(hueX - 2, hy - 1, hueX + HUE_W + 2, hy + 2, Ui.WHITE)
        g.fill(hueX - 1, hy, hueX + HUE_W + 1, hy + 1, 0xFF000000.toInt())

        // Right side: preview, hex, default, palette
        val rx = rightX
        Ui.box(g, rx, sqY, 40, 26, now or (0xFF shl 24), Ui.BORDER_HOVER)
        g.text(font, "Hex", rx + 50, sqY, Ui.DIM, false)
        Ui.box(g, rx + 46, sqY + 11, 70, 14, Ui.INPUT, if (hex.isFocused) Ui.GREEN else Ui.FEATURE_BORDER)
        g.text(font, "Default", rx, sqY + 32, Ui.DIM, false)
        Ui.box(g, rx + font.width("Default") + 4, sqY + 32, 8, 8, item.default or (0xFF shl 24), Ui.BORDER)
        val py = sqY + 46
        PALETTE.forEachIndexed { i, c ->
            val px = rx + (i % 8) * 14; val y = py + (i / 8) * 14
            Ui.box(g, px, y, 12, 12, c or (0xFF shl 24), if (c == now) Ui.WHITE else Ui.BORDER)
            hits.add(Ui.Hit(px, y, 12, 12) { load(c); commit() })
        }

        // Buttons
        fun button(label: String, bx: Int, action: () -> Unit) {
            val bw = font.width(label) + 14
            val by = y0 + h - 22
            val over = Ui.inside(mx, my, bx, by, bw, 14)
            Ui.box(g, bx, by, bw, 14, if (over) Ui.FEATURE_HOVER else Ui.CARD, Ui.FEATURE_BORDER)
            g.text(font, label, bx + 7, by + 3, Ui.PILL_ON_TEXT, false)
            hits.add(Ui.Hit(bx, by, bw, 14, action))
        }
        button("Default", x0 + 10) {
            item.set(null)
            load(item.get())
            settingHex = true; hex.value = hexText(item.get()); settingHex = false
        }
        button("Done", x0 + w - 10 - font.width("Done") - 14) { onClose() }
        super.extractRenderState(g, mx, my, delta)
    }

    /** A 1 px frame only (Ui.box fills the inside with the border color first). */
    private fun outline(g: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int) {
        val c = Ui.BORDER_HOVER
        g.fill(x, y, x + w, y + 1, c); g.fill(x, y + h - 1, x + w, y + h, c)
        g.fill(x, y, x + 1, y + h, c); g.fill(x + w - 1, y, x + w, y + h, c)
    }

    /** 0 = the square, 1 = the hue strip. */
    private fun dragTo(mx: Double, my: Double) {
        when (dragging) {
            0 -> {
                sat = ((mx - sqX) / (SQ - 1)).toFloat().coerceIn(0f, 1f)
                bri = 1f - ((my - sqY) / (SQ - 1)).toFloat().coerceIn(0f, 1f)
            }
            1 -> hue = ((my - sqY) / (SQ - 1)).toFloat().coerceIn(0f, 1f)
        }
        commit()
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            val x = event.x(); val y = event.y()
            if (y >= sqY - 2 && y < sqY + SQ + 2) {
                if (x >= sqX - 2 && x < sqX + SQ + 2) { dragging = 0; dragTo(x, y); return true }
                if (x >= hueX - 3 && x < hueX + HUE_W + 3) { dragging = 1; dragTo(x, y); return true }
            }
            hits.lastOrNull { it.contains(x, y) }?.let { it.action(); return true }
        }
        return super.mouseClicked(event, doubleClick)
    }

    override fun mouseDragged(event: MouseButtonEvent, dx: Double, dy: Double): Boolean {
        if (dragging >= 0) { dragTo(event.x(), event.y()); return true }
        return super.mouseDragged(event, dx, dy)
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        dragging = -1
        return super.mouseReleased(event)
    }

    override fun isPauseScreen() = false

    override fun onClose() {
        Config.save()
        if (parent != null) minecraft.gui.setScreen(parent) else super.onClose()
    }
}
