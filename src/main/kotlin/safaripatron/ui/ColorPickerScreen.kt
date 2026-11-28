package safaripatron.ui

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import safaripatron.config.Config

/** Color picker for a Customizations color row: palette, hex code, and hue / saturation / brightness sliders. */
class ColorPickerScreen(private val item: SettingsModel.ColorPick, private val parent: Screen?) :
    Screen(Component.literal(item.name)) {

    private var hue = 0f
    private var sat = 0f
    private var bri = 0f
    private lateinit var hex: EditBox
    private var dragging = -1
    private val hits = ArrayList<Ui.Hit>()
    private var x0 = 0; private var y0 = 0
    private val w = 260; private val h = 196
    private var settingHex = false

    companion object {
        val PALETTE = listOf(
            0xFFFFFF, 0xC0C0C0, 0x808080, 0x404040, 0xFF5555, 0xAA0000, 0xFFAA00, 0xFFD54F,
            0xFFFF55, 0xC6FF00, 0x55FF55, 0x00AA00, 0x00FFAA, 0x55FFFF, 0x00AAAA, 0x40C4FF,
            0x5555FF, 0x0000AA, 0xB04CFF, 0xAA00AA, 0xFF55FF, 0xFF4FA3, 0xFF8A65, 0x8D6E63,
        )
        private const val SLIDER_W = 150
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
        hex = EditBox(font, x0 + 64, y0 + 33, 60, 10, Component.literal("Hex"))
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

    private fun sliderY(i: Int) = y0 + 122 + i * 18

    override fun extractRenderState(g: GuiGraphicsExtractor, mx: Int, my: Int, delta: Float) {
        hits.clear()
        Ui.rounded(g, x0, y0, w, h, Ui.WINDOW)
        Ui.text(g, font, item.name, x0 + 10, y0 + 8, Ui.WHITE, 1f, true)

        // Preview: the color now, and the default under it
        val now = rgb
        Ui.box(g, x0 + 10, y0 + 24, 44, 28, now or (0xFF shl 24), Ui.BORDER_HOVER)
        g.text(font, "Default", x0 + 10, y0 + 56, Ui.DIM, false)
        Ui.box(g, x0 + 50, y0 + 56, 8, 8, item.default or (0xFF shl 24), Ui.BORDER)

        // Hex field
        g.text(font, "Hex", x0 + 64, y0 + 22, Ui.DIM, false)
        Ui.box(g, x0 + 60, y0 + 30, 70, 14, Ui.INPUT, if (hex.isFocused) Ui.GREEN else Ui.FEATURE_BORDER)

        // Palette
        val px = x0 + 140; val py = y0 + 22
        PALETTE.forEachIndexed { i, c ->
            val cx = px + (i % 8) * 14; val cy = py + (i / 8) * 14
            val on = c == now
            Ui.box(g, cx, cy, 12, 12, c or (0xFF shl 24), if (on) Ui.WHITE else Ui.BORDER)
            hits.add(Ui.Hit(cx, cy, 12, 12) { load(c); commit() })
        }

        // Sliders
        val labels = listOf("Hue", "Saturation", "Brightness")
        val sx = x0 + 80
        for (i in 0 until 3) {
            val y = sliderY(i)
            g.text(font, labels[i], x0 + 10, y + 1, Ui.MUTED, false)
            for (k in 0 until SLIDER_W) {
                val t = k / (SLIDER_W - 1f)
                val c = when (i) {
                    0 -> hsb(t, 1f, 1f)
                    1 -> hsb(hue, t, bri.coerceAtLeast(.25f))
                    else -> hsb(hue, sat, t)
                }
                g.fill(sx + k, y, sx + k + 1, y + 10, c or (0xFF shl 24))
            }
            val v = when (i) { 0 -> hue; 1 -> sat; else -> bri }
            val kx = sx + (v * (SLIDER_W - 1)).toInt()
            g.fill(kx - 1, y - 2, kx + 2, y + 12, Ui.WHITE)
            g.fill(kx, y - 1, kx + 1, y + 11, 0xFF000000.toInt())
        }
        g.text(font, hexText(now), x0 + 10, y0 + 80, Ui.WHITE, false)
        g.text(font, "Drag the sliders or click a color", x0 + 10, y0 + 96, Ui.FAINT, false)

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

    private fun dragTo(mx: Double) {
        val t = ((mx - (x0 + 80)) / (SLIDER_W - 1)).toFloat().coerceIn(0f, 1f)
        when (dragging) { 0 -> hue = t; 1 -> sat = t; 2 -> bri = t }
        commit()
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            for (i in 0 until 3) {
                val y = sliderY(i)
                if (event.x() >= x0 + 78 && event.x() < x0 + 82 + SLIDER_W && event.y() >= y - 2 && event.y() < y + 12) {
                    dragging = i; dragTo(event.x()); return true
                }
            }
            hits.lastOrNull { it.contains(event.x(), event.y()) }?.let { it.action(); return true }
        }
        return super.mouseClicked(event, doubleClick)
    }

    override fun mouseDragged(event: MouseButtonEvent, dx: Double, dy: Double): Boolean {
        if (dragging >= 0) { dragTo(event.x()); return true }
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
