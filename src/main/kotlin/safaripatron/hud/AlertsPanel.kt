package safaripatron.hud

import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import safaripatron.config.Config
import safaripatron.config.Settings
import safaripatron.data.Biome
import safaripatron.safari.HideyhoGuide
import safaripatron.safari.LakeClear
import safaripatron.safari.Run
import safaripatron.safari.TicketReminder

/**
 * Every alert in one panel, each in its own box with a timer line, the newest on top:
 * Give your ticket!, Hideyho, Lake Clear!, the warp check and biome / hotspot announcements.
 */
object AlertsElement : HudElement {
    override val name = "Alerts"
    override val pos get() = Config.s.alertsPanel
    override val defaultPos get() = Settings.DEFAULT_ALERTS
    override val centered get() = true

    override fun visible() = alerts().isNotEmpty()
    override fun enabled() = Config.s.ticketReminder || Config.s.lakeClear || Config.s.warpScreen ||
        Config.s.biomeScreen || Config.s.hotspotScreen || (Config.s.hideyhoInside && Config.s.hideyhoDisplay != "above")

    private const val PAD = 4
    private const val LINE = 10
    private const val GAP = 3

    /** One box: [parts] are (text, color) pieces on one line; [progress] 1 → 0 is its timer line. */
    private class Alert(val start: Long, val parts: List<Pair<String, Int>>, val lineColor: Int, val progress: Float)

    private fun alerts(): List<Alert> {
        val out = ArrayList<Alert>()
        if (TicketReminder.active)
            out.add(Alert(Run.startedAt + Config.s.ticketReminderAt * 1000L, listOf("Give your ticket!" to RED), RED, TicketReminder.left))
        if (Config.s.hideyhoInside && Config.s.hideyhoDisplay != "above" && HideyhoGuide.alertLeft() > 0f) {
            val inside = HideyhoGuide.state ?: true
            out.add(Alert(HideyhoGuide.alertAt, listOf("Hideyho: " to HideyhoGuide.LABEL,
                (if (inside) "Inside" else "Outside") to HideyhoGuide.color(inside)), HideyhoGuide.LABEL, HideyhoGuide.alertProgress()))
        }
        if (Config.s.lakeClear && LakeClear.left() > 0f)
            out.add(Alert(LakeClear.alertAt, listOf("Lake Clear!" to Biome.ICY.color), Biome.ICY.color, LakeClear.left()))
        val now = System.currentTimeMillis()
        for (kind in Toasts.Kind.entries) for (t in Toasts.active(kind)) {
            val span = (t.until - t.start).coerceAtLeast(1)
            out.add(Alert(t.start, listOf(t.text to t.color), t.color, ((t.until - now).toFloat() / span).coerceIn(0f, 1f)))
        }
        return out.sortedByDescending { it.start }
    }

    private fun sample() = listOf(
        Alert(3, listOf("Give your ticket!" to RED), RED, .7f),
        Alert(2, listOf("Hideyho: " to HideyhoGuide.LABEL, "Inside" to HideyhoGuide.color(true)), HideyhoGuide.LABEL, .5f),
        Alert(1, listOf("Lake Clear!" to Biome.ICY.color), Biome.ICY.color, .3f),
    )

    override fun draw(g: GuiGraphicsExtractor?, font: Font, preview: Boolean): Panels.Size {
        val list = if (preview && !visible()) sample() else alerts()
        if (list.isEmpty()) return Panels.Size(0, 0)
        fun textW(a: Alert) = a.parts.sumOf { font.width(it.first) }
        val boxH = PAD + LINE + PAD
        val w = list.maxOf { textW(it) } + PAD * 2
        val h = list.size * boxH + (list.size - 1) * GAP
        if (g == null) return Panels.Size(w, h)
        var y = 0
        for (a in list) {
            val bw = textW(a) + PAD * 2
            val x0 = (w - bw) / 2
            g.fill(x0, y, x0 + bw, y + boxH, background())
            var x = x0 + PAD
            for ((text, color) in a.parts) { g.text(font, text, x, y + PAD, color, true); x += font.width(text) }
            g.fill(x0, y + boxH - 2, x0 + (bw * a.progress).toInt(), y + boxH, a.lineColor)
            y += boxH + GAP
        }
        return Panels.Size(w, h)
    }

    private const val RED = 0xFFFF5555.toInt()
}
