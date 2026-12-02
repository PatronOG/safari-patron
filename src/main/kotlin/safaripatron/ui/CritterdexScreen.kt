package safaripatron.ui

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import safaripatron.cinematic.CritterGallery
import safaripatron.cinematic.CritterTweaks
import safaripatron.cinematic.SparklingCinematic
import safaripatron.config.Config
import safaripatron.data.Biome
import safaripatron.data.Critter
import safaripatron.data.Critters
import safaripatron.history.History
import java.util.Locale

/**
 * /sp critterdex: every critter as a 3D model, biome by biome. Sparklings you have registered are in color
 * with a star, the others are dark silhouettes. Click one for its stats on the right.
 */
class CritterdexScreen(private val parent: Screen? = null) : Screen(Component.literal("Critterdex")) {
    private val hits = ArrayList<Ui.Hit>()
    /** Biome tab; null = All. */
    private var biome: Biome? = null
    private var selected: Critter = Critters.all.first()
    private var scroll = 0
    private var maxScroll = 0
    private val bar = Ui.ScrollBar({ scroll }) { scroll = it }
    private var gridRect = intArrayOf(0, 0, 0, 0)
    private var modelRect = intArrayOf(0, 0, 0, 0)
    private var turning = false
    private var handTurn = 0f
    /** Each tile's turn, in degrees: it turns only while the mouse is on it and stays where it was left. */
    private val turns = HashMap<String, Float>()
    private var lastFrame = System.currentTimeMillis()
    private var frameSeconds = 0f
    /** When the selected critter was picked, so its model starts facing ahead. */
    private var selectedAt = System.currentTimeMillis()
    private val models = HashMap<String, CritterGallery.Model>()

    private val tileH = 72
    private val headH = 14

    private fun owned() = Config.s.sparklingCollection
    private fun has(c: Critter) = c.name in owned()
    private fun list() = biome?.let { Critters.inBiome(it) } ?: Critters.all
    private fun model(c: Critter) = models.getOrPut(c.name) { runCatching { CritterGallery.model(c) }.getOrElse { CritterGallery.Model(emptyList(), "no model") } }
    private fun n(v: Long) = "%,d".format(Locale.ROOT, v)

    override fun init() {
        super.init()
        // Start on your rarest registered sparkling, or the first critter
        if (selected == Critters.all.first()) Critters.all.filter { has(it) }.maxByOrNull { it.rarity.ordinal }?.let { selected = it }
    }

    override fun extractRenderState(g: GuiGraphicsExtractor, mx: Int, my: Int, delta: Float) {
        super.extractRenderState(g, mx, my, delta)
        hits.clear()
        bar.hide()
        val now = System.currentTimeMillis()
        frameSeconds = ((now - lastFrame) / 1000f).coerceIn(0f, .1f)
        lastFrame = now
        val w = minOf(width - 16, 760)
        val h = minOf(height - 12, 360)
        val x0 = (width - w) / 2
        val y0 = ((height - h) / 2).coerceAtLeast(4)
        Ui.rounded(g, x0, y0, w, h, Ui.WINDOW)
        val ix = x0 + 6
        val iw = w - 12
        var y = y0 + 6

        // Header: title, biome tabs, sparkling progress, close
        Ui.box(g, ix, y, iw, 20, Ui.HEADER, Ui.HEADER_BORDER)
        val title = "✦ Critterdex"
        Ui.text(g, font, title, ix + 6, y + 6, Ui.GREEN)
        var tx = ix + 12 + font.width(title) + 10
        val tabs = listOf<Pair<String, Biome?>>("All" to null) + Biome.entries.map { b ->
            "${b.label} ${b.critters.count { has(it) }}/${b.critters.size}" to b
        }
        for ((label, target) in tabs) {
            val tw = font.width(label)
            val on = target == biome
            val hover = Ui.inside(mx, my, tx - 2, y + 2, tw + 4, 16)
            val color = when {
                on -> target?.color ?: Ui.WHITE
                hover -> Ui.TEXT
                target != null -> dim(target.color)
                else -> Ui.MUTED
            }
            g.text(font, label, tx, y + 6, color, false)
            if (on) g.fill(tx, y + 16, tx + tw, y + 17, target?.color ?: Ui.GREEN)
            hits.add(Ui.Hit(tx - 2, y + 2, tw + 4, 16) { if (biome != target) { biome = target; scroll = 0 } })
            tx += tw + 10
        }
        // Sparklings registered, as a bar
        val total = Critters.all.size
        val mine = Critters.all.count { has(it) }
        val count = "$mine / $total"
        val closeX = ix + iw - 16
        val cx = closeX - 6 - font.width(count)
        g.text(font, count, cx, y + 6, Ui.GREEN, false)
        val barW = 70
        val bx = cx - 6 - barW
        if (bx > tx) {
            g.fill(bx, y + 8, bx + barW, y + 12, Ui.TRACK)
            g.fill(bx, y + 8, bx + barW * mine / total, y + 12, Ui.GREEN)
            val label = "Sparklings"
            if (bx - 6 - font.width(label) > tx) g.text(font, label, bx - 6 - font.width(label), y + 6, Ui.DIM, false)
        }
        val closeHover = Ui.inside(mx, my, closeX, y + 3, 14, 14)
        g.text(font, "✕", closeX + 4, y + 6, if (closeHover) Ui.WHITE else Ui.FAINT, false)
        hits.add(Ui.Hit(closeX, y + 3, 14, 14) { onClose() })
        y += 26

        val bottom = y0 + h - 6
        val gw = iw * 62 / 100
        drawGrid(g, mx, my, ix, y, gw, bottom - 12)
        g.text(font, Ui.fit(font, "Your sparklings sync when you open the Sparkling Critterdex in game", gw), ix, bottom - 9, Ui.FAINT, false)
        drawDetail(g, mx, my, ix + gw + 6, y, iw - gw - 6, bottom - y)
    }

    private fun dim(color: Int) = (color and 0xFFFFFF) or (0xA0 shl 24)

    // ---------- grid ----------

    private fun drawGrid(g: GuiGraphicsExtractor, mx: Int, my: Int, x: Int, top: Int, w: Int, bottom: Int) {
        gridRect = intArrayOf(x, top, w, bottom - top)
        val cols = if (w >= 300) 5 else 4
        val gap = 4
        val usable = w - 6
        val tw = (usable - gap * (cols - 1)) / cols

        // Rows: a heading per biome in All, then its critters
        class Row(val y: Int, val biome: Biome?, val critters: List<Critter>)
        val rows = ArrayList<Row>()
        var cy = 0
        val groups = if (biome == null) Biome.entries.map { it to it.critters } else listOf(null to list())
        for ((b, critters) in groups) {
            if (b != null) { rows.add(Row(cy, b, emptyList())); cy += headH }
            for (chunk in critters.chunked(cols)) { rows.add(Row(cy, null, chunk)); cy += tileH + gap }
        }
        maxScroll = (cy - gap - (bottom - top)).coerceAtLeast(0)
        scroll = scroll.coerceIn(0, maxScroll)

        g.enableScissor(x, top, x + w, bottom)
        for (row in rows) {
            val ry = top + row.y - scroll
            val rh = if (row.biome != null) headH else tileH
            if (ry + rh < top || ry > bottom) continue
            if (row.biome != null) {
                val b = row.biome
                val label = b.label
                g.text(font, label, x + 1, ry + 3, b.color, true)
                val have = "${b.critters.count { has(it) }}/${b.critters.size}"
                g.text(font, have, x + 1 + font.width(label) + 6, ry + 3, Ui.DIM, false)
                continue
            }
            for ((i, c) in row.critters.withIndex()) {
                val tx = x + i * (tw + gap)
                drawTile(g, mx, my, c, tx, ry, tw, top, bottom)
            }
        }
        g.disableScissor()
        if (maxScroll > 0) {
            val trackH = bottom - top
            bar.draw(g, x + w - 2, top, bottom, (trackH * trackH / (trackH + maxScroll)).coerceAtLeast(10), maxScroll, Ui.BORDER_HOVER)
        }
    }

    private fun drawTile(g: GuiGraphicsExtractor, mx: Int, my: Int, c: Critter, x: Int, y: Int, w: Int, top: Int, bottom: Int) {
        val got = has(c)
        val on = c == selected
        val hover = my in top until bottom && Ui.inside(mx, my, x, y, w, tileH)
        Ui.box(g, x, y, w, tileH,
            when { on -> Ui.SELECTED; hover -> Ui.CARD_HOVER; else -> Ui.CARD },
            when { on -> Ui.FEATURE_BORDER; hover -> Ui.BORDER_HOVER; else -> Ui.BORDER })
        // Rarity in its color at the top left, the star when the sparkling is registered
        g.fill(x + 3, y + 3, x + 6, y + 6, if (got) c.rarity.color else (c.rarity.color and 0xFFFFFF) or 0x50000000)
        if (got) Ui.wave(g, font, "✦", (x + w - 9).toFloat(), (y + 2).toFloat())

        val modelH = tileH - 14
        val size = minOf(w - 8, modelH - 4) * .6f
        val mx0 = x + w / 2
        val my0 = y + 2 + modelH / 2
        // Turns from where it stands while the mouse is on it
        if (hover) turns[c.name] = (turns[c.name] ?: 0f) + frameSeconds * SPIN
        val spin = turns[c.name] ?: 0f
        val m = model(c)
        // Each piece's drawing box as wide as the tile (as in the model gallery, where every critter shows)
        val drawn = SparklingCinematic.drawPieces(g, m.pieces, mx0, my0, size, spin, maxOf(w, modelH) / 2,
            CritterTweaks.dexTiles.get(c.name), c.name, dark = !got)
        if (!drawn) icon(g, c, mx0, my0, 2f, !got)

        val name = Ui.fit(font, c.name, w - 4)
        // Registered sparklings in the theme's colors, waving like the Sparkling panel's title
        if (got) Ui.wave(g, font, name, (x + (w - font.width(name)) / 2).toFloat(), (y + tileH - 11).toFloat())
        else g.text(font, name, x + (w - font.width(name)) / 2, y + tileH - 11, Ui.DIM, false)
        val hy = maxOf(y, top)
        val hh = minOf(y + tileH, bottom) - hy
        if (hh > 0) hits.add(Ui.Hit(x, hy, w, hh) { select(c) })
    }

    /** The flat critter icon, when there is no 3D model to draw (not in a world). */
    private fun icon(g: GuiGraphicsExtractor, c: Critter, cx: Int, cy: Int, scale: Float, dark: Boolean) {
        g.pose().pushMatrix()
        g.pose().translate(cx.toFloat(), cy.toFloat())
        g.pose().scale(scale, scale)
        safaripatron.hud.CritterIcons.drawCentered(g, c.name)
        if (dark) g.fill(-8, -8, 8, 8, 0xD0101010.toInt())
        g.pose().popMatrix()
    }

    /** The selected critter's own turn, from facing ahead when it was picked. */
    private fun spin() = (System.currentTimeMillis() - selectedAt) / 1000f * SPIN

    private fun select(c: Critter) {
        if (selected != c) { selected = c; handTurn = 0f; selectedAt = System.currentTimeMillis() }
    }

    // ---------- details ----------

    private fun drawDetail(g: GuiGraphicsExtractor, mx: Int, my: Int, x: Int, y: Int, w: Int, h: Int) {
        Ui.box(g, x, y, w, h, Ui.INSET, Ui.BORDER)
        val c = selected
        val got = has(c)
        val ix = x + 8
        val iw = w - 16

        // Model, turning by itself; drag it to turn it by hand
        val rowsH = 7 * 12 + 32 + 11
        val mh = (h - rowsH - 22).coerceIn(40, 130)
        // The name and the stats sit at the bottom of the panel; the model keeps its place above them
        val blockH = 15 + 14 + 7 * 12
        val blockTop = y + h - 6 - blockH
        modelRect = intArrayOf(x + 1, y + 1, w - 2, (blockTop - y - 2).coerceAtLeast(mh))
        // The model and "Drag to turn" in the middle of the room above the name
        val my0 = y + ((blockTop - y) - (mh + 14)).coerceAtLeast(0) / 2
        val m = model(c)
        val drawn = SparklingCinematic.drawPieces(g, m.pieces, x + w / 2, my0 + 4 + mh / 2, minOf(w - 20, mh - 10) * .6f,
            spin() + handTurn, maxOf(w, mh) / 2, CritterTweaks.dexDetail.get(c.name), c.name, dark = !got)
        if (!drawn) icon(g, c, x + w / 2, my0 + 4 + mh / 2, 4f, !got)
        if (drawn) {
            // Shyworm's model can't turn: it's just too shy
            val hint = if (c.name == "Shyworm") "Too shy to turn around" else "Drag to turn"
            g.text(font, hint, x + (w - font.width(hint)) / 2,
                minOf(my0 + mh + 6 + (HINT_DROP[c.name] ?: 0), blockTop - 11), Ui.FAINT, false)
        }
        var cy = maxOf(blockTop, my0 + mh + 16)

        val title = Ui.fit(font, c.name, ((iw - 2) / 1.5f).toInt())
        if (got) Ui.wave(g, font, title, ix.toFloat(), cy.toFloat(), 1.5f)
        else Ui.text(g, font, title, ix, cy, Ui.MUTED, 1.5f, true)
        cy += 15
        var lx = ix
        g.text(font, c.rarity.name, lx, cy, c.rarity.color, false)
        lx += font.width(c.rarity.name) + 4
        g.text(font, "·", lx, cy, Ui.FAINT, false)
        lx += font.width("·") + 4
        g.text(font, c.biome.label, lx, cy, c.biome.color, false)
        cy += 14

        val t = History.totals
        val last = t.critterLastSparkling[c.name] ?: 0
        fun row(label: String, value: String, color: Int, wave: Boolean = false, action: (() -> Unit)? = null) {
            g.fill(ix, cy + 10, ix + iw, cy + 11, Ui.DIVIDER)
            g.text(font, label, ix, cy + 1, Ui.DIM, false)
            val vw = font.width(value)
            val hover = action != null && Ui.inside(mx, my, ix + iw - vw - 2, cy - 1, vw + 4, 11)
            // Registered: in the theme's colors, waving like the names
            if (wave) Ui.wave(g, font, value, (ix + iw - vw).toFloat(), (cy + 1).toFloat())
            else g.text(font, value, ix + iw - vw, cy + 1, if (hover) Ui.WHITE else color, false)
            if (hover) g.fill(ix + iw - vw, cy + 9, ix + iw, cy + 10, Ui.WHITE)
            if (action != null) hits.add(Ui.Hit(ix + iw - vw - 2, cy - 1, vw + 4, 11, action))
            cy += 12
        }
        row("Sparkling", if (got) "✦ Registered" else "Not registered", Ui.FAINT, wave = got)
        row("Your Catches", n((t.critterCaptures[c.name] ?: 0).toLong()), Ui.TEXT)
        row("Party Catches", n((t.critterLootShares[c.name] ?: 0).toLong()), Ui.TEXT)
        // Both from Run History's items: everything you got of it (catches, loot shares, sparklings, floor drops)
        val shards = t.critterShards[c.name] ?: 0L
        row("Shards received", n(shards), Ui.TEXT)
        row("Avg shards (per run)", if (t.itemRuns > 0) String.format(Locale.ROOT, "%.2f", shards.toDouble() / t.itemRuns) else "—", Ui.TEXT)
        // Run History's sparklings of it (yours and your party's), plus one from before Run History
        val found = safaripatron.sparkling.SparklingCount.found(c.name)
        row("Sparklings found", n(found.toLong()), if (found > 0) Ui.GOLD else Ui.TEXT)
        if (last > 0) row("Last sparkling", "Run #$last", Ui.GREEN, action = { minecraft.gui.setScreen(HistoryScreen(this, "history", last)) })
        else row("Last sparkling", "Not in Run History", Ui.FAINT)
    }

    // ---------- input ----------

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (bar.press(event.x(), event.y())) return true
            hits.lastOrNull { it.contains(event.x(), event.y()) }?.let { it.action(); return true }
            val r = modelRect
            if (event.x() >= r[0] && event.x() < r[0] + r[2] && event.y() >= r[1] && event.y() < r[1] + r[3]) { turning = true; return true }
        }
        return super.mouseClicked(event, doubleClick)
    }

    override fun mouseDragged(event: MouseButtonEvent, dx: Double, dy: Double): Boolean {
        if (bar.drag(event.y())) return true
        if (turning) { handTurn += (dx * 1.5).toFloat(); return true }
        return super.mouseDragged(event, dx, dy)
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        bar.release()
        turning = false
        return super.mouseReleased(event)
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        scroll = (scroll - (scrollY * 24).toInt()).coerceIn(0, maxScroll)
        return true
    }

    override fun keyPressed(event: net.minecraft.client.input.KeyEvent): Boolean {
        // Left / Right: the critter before or after; Up / Down and the page keys scroll
        val key = event.key()
        if (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_RIGHT) {
            val l = list()
            val i = l.indexOf(selected)
            val next = if (i < 0) 0 else (i + if (key == InputConstants.KEY_RIGHT) 1 else -1).coerceIn(0, l.size - 1)
            select(l[next])
            return true
        }
        val step = Ui.scrollKey(key) ?: return super.keyPressed(event)
        scroll = (scroll + step * 12).coerceIn(0, maxScroll)
        return true
    }

    override fun isPauseScreen() = false

    override fun onClose() {
        if (parent != null) minecraft.gui.setScreen(parent) else super.onClose()
    }

    private companion object {
        /** "Drag to turn" this much lower for a tall model that reaches it (pixels). */
        val HINT_DROP = mapOf("Doomspiral" to 10)

        /** Degrees a second. */
        const val SPIN = 40f
    }
}
