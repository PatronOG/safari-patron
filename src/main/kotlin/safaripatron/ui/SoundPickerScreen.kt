package safaripatron.ui

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import safaripatron.config.Config
import safaripatron.sound.Sounds

/** Sound picker for one sound event: Default, Off, Minecraft sounds and your own .ogg files, with volume and pitch. */
class SoundPickerScreen(private val cue: Sounds.Cue, private val parent: Screen?) : Screen(Component.literal(cue.label)) {
    private val hits = ArrayList<Ui.Hit>()
    private var x0 = 0; private var y0 = 0; private var w = 0; private var h = 0
    private var scroll = 0
    private var maxScroll = 0
    private val bar = Ui.ScrollBar({ scroll }) { scroll = it }
    private var dragging = -1
    private var all: List<String> = emptyList()
    private var options: List<String> = emptyList()
    private lateinit var search: EditBox
    private val lineH = 12
    private val sliderW = 120

    override fun init() {
        w = minOf(width - 20, 320)
        h = minOf(height - 16, 240)
        x0 = (width - w) / 2
        y0 = ((height - h) / 2).coerceAtLeast(4)
        all = listOf("default", "off") + Sounds.files() + Sounds.MINECRAFT.map { it.id }
        val old = if (::search.isInitialized) search.value else ""
        search = EditBox(font, x0 + w - 122, y0 + 8, 112, 10, Component.literal("Search sounds"))
        search.setBordered(false)
        search.setMaxLength(40)
        search.value = old
        search.setResponder { filter() }
        addRenderableWidget(search)
        filter()
    }

    private fun filter() {
        val q = if (::search.isInitialized) search.value.trim() else ""
        options = if (q.isEmpty()) all else all.filter { label(it).contains(q, true) || group(it).contains(q, true) }
        scroll = 0
    }

    private fun group(id: String) = when {
        id == "default" || id == "off" -> ""
        id.startsWith("file:") -> "Your file"
        else -> Sounds.MINECRAFT.firstOrNull { it.id == id }?.group ?: ""
    }

    private fun label(id: String) = when (id) {
        "default" -> "Default" + (cue.sound?.let { " (${Sounds.pretty(it)})" } ?: " (Off)")
        "off" -> "Off"
        else -> Sounds.pretty(id)
    }

    private val listTop get() = y0 + 26
    private val listBottom get() = y0 + h - 78

    private fun sliderY(i: Int) = y0 + h - 58 + i * 16

    override fun extractRenderState(g: GuiGraphicsExtractor, mx: Int, my: Int, delta: Float) {
        hits.clear()
        bar.hide()
        val choice = Sounds.choice(cue)
        Ui.rounded(g, x0, y0, w, h, Ui.WINDOW)
        Ui.text(g, font, cue.label, x0 + 10, y0 + 8, Ui.WHITE, 1f, true)
        Ui.box(g, x0 + w - 128, y0 + 4, 120, 16, Ui.INPUT, if (search.isFocused) Ui.GREEN else Ui.FEATURE_BORDER)
        if (search.value.isEmpty() && !search.isFocused) g.text(font, "Search sounds", x0 + w - 122, y0 + 8, Ui.FAINT, false)

        // The list of sounds, scrolled
        Ui.box(g, x0 + 8, listTop - 2, w - 16, listBottom - listTop + 4, Ui.INPUT, Ui.FEATURE_BORDER)
        val visible = (listBottom - listTop) / lineH
        maxScroll = (options.size - visible).coerceAtLeast(0)
        scroll = scroll.coerceIn(0, maxScroll)
        for (k in 0 until visible) {
            val i = scroll + k
            if (i >= options.size) break
            val id = options[i]
            val y = listTop + k * lineH
            val on = choice.sound == id
            val over = Ui.inside(mx, my, x0 + 9, y, w - 18, lineH)
            if (over || on) g.fill(x0 + 9, y, x0 + w - 9, y + lineH, if (on) Ui.FEATURE_HOVER else Ui.CARD_HOVER)
            val color = when {
                on -> Ui.WHITE
                id.startsWith("file:") -> Ui.GOLD
                id == "default" || id == "off" -> Ui.GREEN
                else -> Ui.MUTED
            }
            val grp = group(id)
            g.text(font, Ui.fit(font, label(id), w - 110), x0 + 14, y + 2, color, false)
            if (grp.isNotEmpty()) g.text(font, grp, x0 + w - 30 - font.width(grp), y + 2, Ui.FAINT, false)
            if (on) g.text(font, "✔", x0 + w - 22, y + 2, Ui.GREEN, false)
            hits.add(Ui.Hit(x0 + 9, y, w - 18, lineH) { choice.sound = id; Config.save(); Sounds.preview(cue) })
        }
        if (maxScroll > 0) {
            val bar = listBottom - listTop
            val knob = maxOf(10, bar * visible / options.size)
            this.bar.draw(g, x0 + w - 11, listTop, listBottom, knob, maxScroll, Ui.BORDER_HOVER)
        }

        // Volume and pitch
        val labels = listOf("Volume", "Pitch")
        val values = listOf(choice.volume / 100f, (choice.pitch - 50) / 150f)
        val texts = listOf("${choice.volume}%", "${choice.pitch}%")
        val sx = x0 + 70
        for (i in 0 until 2) {
            val y = sliderY(i)
            g.text(font, labels[i], x0 + 10, y + 1, Ui.MUTED, false)
            Ui.box(g, sx, y + 3, sliderW, 4, Ui.TRACK, Ui.TRACK)
            val kx = sx + (values[i].coerceIn(0f, 1f) * (sliderW - 1)).toInt()
            g.fill(sx, y + 3, kx, y + 7, Ui.GREEN)
            g.fill(kx - 2, y, kx + 3, y + 10, Ui.WHITE)
            g.text(font, texts[i], sx + sliderW + 8, y + 1, Ui.WHITE, false)
        }

        fun button(label: String, bx: Int, action: () -> Unit) {
            val bw = font.width(label) + 14
            val by = y0 + h - 20
            val over = Ui.inside(mx, my, bx, by, bw, 14)
            Ui.box(g, bx, by, bw, 14, if (over) Ui.FEATURE_HOVER else Ui.CARD, Ui.FEATURE_BORDER)
            g.text(font, label, bx + 7, by + 3, Ui.PILL_ON_TEXT, false)
            hits.add(Ui.Hit(bx, by, bw, 14, action))
        }
        button("▶ Play", x0 + 10) { Sounds.preview(cue) }
        // Opens the folder your own .ogg files go in (made if it isn't there yet)
        button("Open Folder", x0 + 70) { Sounds.openFolder() }
        button("Reload files", x0 + 70 + font.width("Open Folder") + 20) {
            all = listOf("default", "off") + Sounds.files() + Sounds.MINECRAFT.map { it.id }
            filter()
        }
        button("Done", x0 + w - 10 - font.width("Done") - 14) { onClose() }
        if (options.isEmpty()) g.text(font, "No sound matches", x0 + 14, listTop + 2, Ui.FAINT, false)
        g.text(font, Ui.fit(font, "Your .ogg files: config/safari-patron/sounds", w - 20), x0 + 10, listBottom + 5, Ui.FAINT, false)
        super.extractRenderState(g, mx, my, delta)
    }

    private fun dragTo(mx: Double) {
        val t = ((mx - (x0 + 70)) / (sliderW - 1)).toFloat().coerceIn(0f, 1f)
        val c = Sounds.choice(cue)
        when (dragging) {
            0 -> c.volume = (t * 20).toInt() * 5
            1 -> c.pitch = 50 + (t * 30).toInt() * 5
        }
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            for (i in 0 until 2) {
                val y = sliderY(i)
                if (event.x() >= x0 + 66 && event.x() < x0 + 74 + sliderW && event.y() >= y - 1 && event.y() < y + 11) {
                    dragging = i; dragTo(event.x()); return true
                }
            }
            if (bar.press(event.x(), event.y())) return true
            hits.lastOrNull { it.contains(event.x(), event.y()) }?.let { it.action(); return true }
        }
        return super.mouseClicked(event, doubleClick)
    }

    override fun mouseDragged(event: MouseButtonEvent, dx: Double, dy: Double): Boolean {
        if (dragging >= 0) { dragTo(event.x()); return true }
        if (bar.drag(event.y())) return true
        return super.mouseDragged(event, dx, dy)
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        bar.release()
        if (dragging >= 0) { dragging = -1; Config.save(); Sounds.preview(cue) }
        return super.mouseReleased(event)
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        scroll = (scroll - scrollY.toInt()).coerceIn(0, maxScroll)
        return true
    }

    override fun isPauseScreen() = false

    override fun keyPressed(event: net.minecraft.client.input.KeyEvent): Boolean {
        val step = Ui.scrollKey(event.key())
        if (step == null || search.isFocused && step !in listOf(-1, 1)) return super.keyPressed(event)
        scroll = (scroll + step).coerceIn(0, maxScroll)
        return true
    }

    override fun onClose() {
        Sounds.stopPreview()
        Config.save()
        if (parent != null) minecraft.gui.setScreen(parent) else super.onClose()
    }
}
