package safaripatron.hud

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import safaripatron.config.Config
import safaripatron.config.Settings
import safaripatron.data.Biome
import safaripatron.safari.Run
import safaripatron.safari.Safari

/** Alpha (0..255) of a panel background, from the Panel Background Opacity setting. [base] = the alpha at the default 55%. */
fun backgroundAlpha(base: Int = 0x90): Int =
    (base * Config.s.panelOpacity.coerceIn(0, 100) / 55.0).toInt().coerceIn(0, 255)

/** Black panel background with the chosen opacity. */
fun background(): Int = backgroundAlpha() shl 24

/** The 30 second wait after "... entered Critter Safari!" before the next entry. */
object EntryCooldown {
    const val LENGTH_MS = 30_000L
    /** "Ready!" stays on the panel this long after the wait is over. */
    const val READY_MS = 3_000L

    var startedAt = 0L
        private set
    private var dinged = true

    fun start() {
        startedAt = System.currentTimeMillis()
        dinged = false
    }

    /** Milliseconds left, 0 when over; null = no cooldown at all. */
    fun leftMs(now: Long = System.currentTimeMillis()): Long? {
        if (startedAt <= 0L) return null
        val passed = now - startedAt
        if (passed > LENGTH_MS + READY_MS || passed < 0) return null
        return (LENGTH_MS - passed).coerceAtLeast(0L)
    }

    fun tick(client: Minecraft) {
        if (dinged || startedAt <= 0L) return
        if (System.currentTimeMillis() - startedAt < LENGTH_MS) return
        dinged = true
        safaripatron.sound.Sounds.play(safaripatron.sound.Sounds.Cue.ENTRY_COOLDOWN)
    }
}

private const val PAD = 4
private const val LINE = 10
private const val WHITE = 0xFFFFFFFF.toInt()
private const val GRAY = 0xFF777777.toInt()
private const val GOLD = 0xFFFFCC66.toInt()
private const val GREEN = 0xFF55FF55.toInt()
private const val RED = 0xFFFF5555.toInt()

/** Safari Entry Cooldown: 23.4s, then Ready! for a moment. */
object EntryCooldownElement : HudElement {
    override val name = "Entry cooldown panel"
    override val pos get() = Config.s.entryCooldownPanel
    override val defaultPos get() = Settings.DEFAULT_ENTRY_COOLDOWN
    override val centered get() = true
    override fun visible() = Config.s.entryCooldownHud && EntryCooldown.leftMs() != null
    override fun enabled() = Config.s.entryCooldownHud

    override fun draw(g: GuiGraphicsExtractor?, font: Font, preview: Boolean): Panels.Size {
        val left = if (preview && !visible()) 23_400L else EntryCooldown.leftMs() ?: 0L
        val title = "Safari Entry Cooldown"
        val value = if (left <= 0L) "Ready!" else String.format(java.util.Locale.ROOT, "%.1fs", left / 1000.0)
        val w = PAD + maxOf(font.width(title), font.width("00.0s"), font.width("Ready!")) + PAD
        val h = PAD + LINE + LINE + PAD
        if (g == null) return Panels.Size(w, h)
        g.fill(0, 0, w, h, background())
        g.text(font, title, PAD, PAD, GOLD, true)
        g.text(font, value, PAD, PAD + LINE, if (left <= 0L) GREEN else WHITE, true)
        return Panels.Size(w, h)
    }
}

/** Each biome's time as soon as it is done, empty (–:––.–) until then. */
object BiomeSplitsElement : HudElement {
    override val name = "Biome splits panel"
    override val pos get() = Config.s.splitsPanel
    override val defaultPos get() = Settings.DEFAULT_SPLITS
    override fun visible() = Config.s.biomeSplitsHud && Safari.inSafari && (Run.running || Run.finalMs > 0)
    override fun enabled() = Config.s.biomeSplitsHud

    private const val EMPTY = "-:--.-"

    /** [biome] null = the Everything row (capsule icon). */
    private class Row(val label: String, val color: Int, val ms: Long?, val pb: Long?, val biome: Biome? = null)

    private fun rows(preview: Boolean): List<Row> {
        if (preview && !visible()) return listOf(
            Row("Forest", Biome.FOREST.color, 151_400, 148_200, Biome.FOREST),
            Row("Cavern", Biome.CAVERN.color, 203_900, 210_000, Biome.CAVERN),
            Row("Icy", Biome.ICY.color, null, null, Biome.ICY),
            Row("Haunted", Biome.HAUNTED.color, null, null, Biome.HAUNTED),
            Row("Everything", GOLD, null, null),
        )
        val pb = Run.pbAtStart
        val list = Biome.entries.map { Row(it.label, it.color, Run.doneMs[it.name], pb["biome:${it.name}"], it) }
        val all = Run.doneMs["all"]
        return list + Row("Everything", GOLD, all, pb["all"])
    }

    private fun delta(ms: Long, pb: Long): Pair<String, Int> {
        val d = ms - pb
        val abs = kotlin.math.abs(d)
        // A minute or more reads like a time (+2:43.2) instead of +163.2
        val body = if (abs >= 60_000) Run.timeTenths(abs)
            else String.format(java.util.Locale.ROOT, "%.1f", abs / 1000.0)
        val text = (if (d < 0) "-" else "+") + body
        return text to if (d < 0) GREEN else RED
    }

    override fun draw(g: GuiGraphicsExtractor?, font: Font, preview: Boolean): Panels.Size {
        val title = "Biome Splits"
        val list = rows(preview)
        val compare = Config.s.biomeSplitsCompare
        val labelW = list.maxOf { font.width(it.label) }
        val timeW = maxOf(font.width("0:00:00.0"), font.width(EMPTY))
        // Wide enough for the longest difference shown, with a gap before it
        val deltaW = if (!compare) 0 else maxOf(font.width("+00.0"),
            list.maxOfOrNull { r -> if (r.ms != null && r.pb != null) font.width(delta(r.ms, r.pb).first) else 0 } ?: 0) + 5
        val w = maxOf(PAD + font.width(title) + PAD, PAD + 11 + labelW + 8 + timeW + deltaW + PAD)
        val h = PAD + LINE + list.size * LINE + PAD
        if (g == null) return Panels.Size(w, h)
        g.fill(0, 0, w, h, background())
        g.text(font, title, PAD, PAD, GOLD, true)
        var y = PAD + LINE
        for (r in list) {
            if (r.biome != null) BiomeIcons.draw(g, r.biome, PAD, y - 1) else BiomeIcons.capsule(g, PAD, y - 1)
            g.text(font, r.label, PAD + 11, y, r.color, true)
            val time = r.ms?.let { Run.timeTenths(it) } ?: EMPTY
            val right = w - PAD - deltaW
            g.text(font, time, right - font.width(time), y, if (r.ms != null) WHITE else GRAY, true)
            if (compare && r.ms != null && r.pb != null) {
                val (t, c) = delta(r.ms, r.pb)
                g.text(font, t, w - PAD - font.width(t), y, c, true)
            }
            y += LINE
        }
        return Panels.Size(w, h)
    }
}

/** Hideyho: Inside / Outside, a short alert on screen. */
object HideyhoElement : HudElement {
    override val name = "Hideyho panel"
    override val pos get() = Config.s.hideyhoPanel
    override val defaultPos get() = Settings.DEFAULT_HIDEYHO
    override val centered get() = true
    override fun enabled() = Config.s.hideyhoInside && Config.s.hideyhoDisplay != "above"
    override fun visible() = Config.s.hideyhoInside && Config.s.hideyhoDisplay != "above" &&
        safaripatron.safari.HideyhoGuide.alertLeft() > 0f

    override fun draw(g: GuiGraphicsExtractor?, font: Font, preview: Boolean): Panels.Size {
        val inside = safaripatron.safari.HideyhoGuide.state ?: true
        val fade = if (preview && !visible()) 1f else safaripatron.safari.HideyhoGuide.alertLeft()
        fun a(c: Int) = ((((c ushr 24) * fade).toInt().coerceIn(4, 255)) shl 24) or (c and 0xFFFFFF)
        val label = "Hideyho: "
        val value = if (inside) "Inside" else "Outside"
        val w = PAD + font.width(label) + maxOf(font.width("Inside"), font.width("Outside")) + PAD
        val h = PAD + LINE + PAD
        if (g == null) return Panels.Size(w, h)
        g.fill(0, 0, w, h, ((backgroundAlpha() * fade).toInt() shl 24))
        // Timer line along the bottom, shrinking from the right as the alert runs out
        val progress = if (preview && !visible()) 1f else safaripatron.safari.HideyhoGuide.alertProgress()
        g.fill(0, h - 2, (w * progress).toInt(), h, a(safaripatron.safari.HideyhoGuide.LABEL))
        g.text(font, label, PAD, PAD, a(safaripatron.safari.HideyhoGuide.LABEL), true)
        g.text(font, value, PAD + font.width(label), PAD, a(safaripatron.safari.HideyhoGuide.color(inside)), true)
        return Panels.Size(w, h)
    }
}

/** "Give your ticket!" with a timer line, like the Hideyho alert (TicketReminder). */
object TicketElement : HudElement {
    override val name = "Ticket reminder"
    override val pos get() = Config.s.ticketPanel
    override val defaultPos get() = Settings.DEFAULT_TICKET
    override val centered get() = true
    override fun visible() = safaripatron.safari.TicketReminder.active
    override fun enabled() = Config.s.ticketReminder

    private const val TEXT = "Give your ticket!"
    private const val RED = 0xFFFF5555.toInt()

    override fun draw(g: GuiGraphicsExtractor?, font: Font, preview: Boolean): Panels.Size {
        val w = PAD + font.width(TEXT) + PAD
        val h = PAD + LINE + PAD
        if (g == null) return Panels.Size(w, h)
        g.fill(0, 0, w, h, background())
        g.text(font, TEXT, PAD, PAD, RED, true)
        // Timer line along the bottom, shrinking from the right until the end of the chosen time
        val progress = if (preview && !visible()) 1f else safaripatron.safari.TicketReminder.left
        g.fill(0, h - 2, (w * progress).toInt(), h, RED)
        return Panels.Size(w, h)
    }
}

/** Lake Clear!: the Icy lake's critters are caught, for the party's Icy player (LakeClear). */
object LakeElement : HudElement {
    override val name = "Lake Clear alert"
    override val pos get() = Config.s.lakePanel
    override val defaultPos get() = Settings.DEFAULT_LAKE
    override val centered get() = true
    override fun visible() = Config.s.lakeClear && safaripatron.safari.LakeClear.left() > 0f
    override fun enabled() = Config.s.lakeClear

    private const val TEXT = "Lake Clear!"

    override fun draw(g: GuiGraphicsExtractor?, font: Font, preview: Boolean): Panels.Size {
        val w = PAD + font.width(TEXT) + PAD
        val h = PAD + LINE + PAD
        if (g == null) return Panels.Size(w, h)
        g.fill(0, 0, w, h, background())
        g.text(font, TEXT, PAD, PAD, Biome.ICY.color, true)
        val progress = if (preview && !visible()) 1f else safaripatron.safari.LakeClear.left()
        g.fill(0, h - 2, (w * progress).toInt(), h, Biome.ICY.color)
        return Panels.Size(w, h)
    }
}
