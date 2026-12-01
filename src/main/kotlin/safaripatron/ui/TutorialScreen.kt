package safaripatron.ui

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import safaripatron.config.Config
import safaripatron.config.Settings
import kotlin.reflect.KMutableProperty1

/**
 * The first-time tour (5 pages): welcome, theme, features, panels, commands.
 * Opens instead of the main menu the first time a new player types /sp; /sp tutorial opens it any time.
 * Skip, ESC or the last page's button go on to the main menu.
 */
class TutorialScreen(private var page: Int = 0) : Screen(Component.literal("Safari Patron Tour")) {
    private val hits = ArrayList<Ui.Hit>()
    private val pages = 5

    /** A feature on page 3: on puts its settings back to their defaults, off turns all of them off. */
    private class Feature(val icon: String, val color: Int, val title: String, val desc: String,
                          val note: String? = null, val flags: List<KMutableProperty1<Settings, Boolean>>,
                          val extraOn: () -> Boolean = { false }, val extraSet: (Boolean) -> Unit = {})

    private val features = listOf(
        Feature("✦", 0xFFFFB627.toInt(), "Sparkling", "Finder with waypoints and alerts", flags = listOf(Settings::sparklingFinder)),
        Feature("◈", 0xFF5DCAA5.toInt(), "ESP", "Highlights critters and floor drops", "(Use at your own risk)", listOf(Settings::esp)),
        Feature("⚑", 0xFFC9A0F0.toInt(), "Party", "Party chat alerts, hotspot, PBs",
            flags = listOf(Settings::warpCheck, Settings::hotspotAnnounce, Settings::hotspotAssign, Settings::biomeAnnouncements,
                Settings::warpScreen, Settings::hotspotScreen, Settings::biomeScreen)),
        Feature("➶", 0xFF85B7EB.toInt(), "Helpers", "Capsules, skips, gems and food",
            flags = listOf(Settings::capsuleTrajectory, Settings::masterfulTargetFilter, Settings::wumpaSkip, Settings::doomspiralTimer,
                Settings::scrappyFoodHints, Settings::hideyhoAutoSure, Settings::incenseCandleTarget, Settings::rockmiteHoldClick, Settings::clearWater),
            extraOn = { Config.s.cavernGemMode != "off" },
            extraSet = { on -> Config.s.cavernGemMode = if (on) Settings().cavernGemMode.takeIf { it != "off" } ?: "off" else "off" }),
        Feature("✪", 0xFFFFCC66.toInt(), "Miria's Contest", "Timer, ticket progress, honeyhives", flags = listOf(Settings::contest)),
        Feature("♦", 0xFF8FD16A.toInt(), "Profit", "Session and all-time profit", flags = listOf(Settings::profitTracker)),
    )

    private fun isOn(f: Feature) = f.flags.any { it.get(Config.s) } || f.extraOn()

    private fun set(f: Feature, on: Boolean) {
        val defaults = Settings()
        var any = false
        for (p in f.flags) { val v = on && p.get(defaults); p.set(Config.s, v); any = any || v }
        f.extraSet(on)
        // A feature whose defaults are all off: turn its first setting on so the switch follows the click
        if (on && !any && !f.extraOn()) f.flags.first().set(Config.s, true)
        Config.save()
    }

    private fun finish() {
        if (!Config.s.tutorialSeen) { Config.s.tutorialSeen = true; Config.save() }
        minecraft.gui.setScreen(MainMenuScreen())
    }

    override fun extractRenderState(g: GuiGraphicsExtractor, mx: Int, my: Int, delta: Float) {
        super.extractRenderState(g, mx, my, delta)
        hits.clear()
        val w = minOf(width - 16, 440)
        val h = minOf(height - 12, 250)
        val x0 = (width - w) / 2
        val y0 = ((height - h) / 2).coerceAtLeast(4)
        Ui.rounded(g, x0, y0, w, h, Ui.WINDOW)
        val ix = x0 + 8
        val iw = w - 16

        // Header: title, page number, close
        val titles = listOf("Safari Patron", "Pick your theme", "Choose your features", "Place your panels", "You're all set!")
        Ui.box(g, ix, y0 + 6, iw, 20, Ui.HEADER, Ui.HEADER_BORDER)
        g.text(font, "✦ " + titles[page], ix + 6, y0 + 12, Ui.GOLD, false)
        val num = "${page + 1}/$pages"
        g.text(font, num, ix + iw - 22 - font.width(num), y0 + 12, Ui.DIM, false)
        val closeHover = Ui.inside(mx, my, ix + iw - 16, y0 + 9, 14, 14)
        g.text(font, "✕", ix + iw - 12, y0 + 12, if (closeHover) Ui.WHITE else Ui.FAINT, false)
        hits.add(Ui.Hit(ix + iw - 16, y0 + 9, 14, 14) { finish() })

        val top = y0 + 32
        val bottom = y0 + h - 26
        when (page) {
            0 -> welcome(g, ix, top, iw)
            1 -> themes(g, mx, my, ix, top, iw)
            2 -> featuresPage(g, mx, my, ix, top, iw)
            3 -> panels(g, mx, my, ix, top, iw, bottom)
            else -> done(g, ix, top, iw)
        }

        // Footer: progress dots, Back, Skip tour, Next
        val fy = y0 + h - 20
        val dotsW = pages * 8
        for (i in 0 until pages) g.text(font, if (i == page) "●" else "○", x0 + (w - dotsW) / 2 + i * 8, fy + 3,
            if (i == page) Ui.GOLD else Ui.FAINT, false)
        var bx = ix + iw
        val last = page == pages - 1
        bx = button(g, mx, my, bx, fy, if (last) "Let's go!" else "Next", true) { if (last) finish() else page++ }
        if (!last) bx = button(g, mx, my, bx - 4, fy, "Skip tour", false) { finish() }
        if (page > 0) button(g, mx, my, ix + font.width("Back") + 10, fy, "Back", false) { page-- }
    }

    /** A button whose right edge is at [right]; returns its left edge. */
    private fun button(g: GuiGraphicsExtractor, mx: Int, my: Int, right: Int, y: Int, label: String, main: Boolean, action: () -> Unit): Int {
        val bw = font.width(label) + 12
        val x = right - bw
        val hover = Ui.inside(mx, my, x, y, bw, 14)
        Ui.box(g, x, y, bw, 14, if (main) Ui.PILL_ON else if (hover) Ui.CARD_HOVER else Ui.CARD,
            if (main || hover) Ui.FEATURE_BORDER else Ui.BORDER)
        g.text(font, label, x + 6, y + 3, if (main) Ui.PILL_ON_TEXT else if (hover) Ui.WHITE else Ui.MUTED, false)
        hits.add(Ui.Hit(x, y, bw, 14, action))
        return x
    }

    private fun center(g: GuiGraphicsExtractor, s: String, cx: Int, y: Int, color: Int) =
        g.text(font, s, cx - font.width(s) / 2, y, color, false)

    private fun welcome(g: GuiGraphicsExtractor, ix: Int, top: Int, iw: Int) {
        val cx = ix + iw / 2
        Ui.logo(g, cx - 24, top + 4, 48)
        center(g, "Welcome to Safari Patron!", cx, top + 58, Ui.WHITE)
        center(g, "Your all-in-one helper for the Critter Safari.", cx, top + 70, Ui.MUTED)
        val items = listOf(
            "✦ Sparkling finder" to 0xFFFFB627.toInt(), "◈ ESP" to 0xFF5DCAA5.toInt(), "♦ Profit tracking" to 0xFF8FD16A.toInt(),
            "☰ Run history" to Ui.GREEN, "★ Achievements" to 0xFFFFAA00.toInt(), "⚑ Party tools" to 0xFFC9A0F0.toInt(),
        )
        val colW = iw / 3
        items.forEachIndexed { i, (label, color) ->
            val x = ix + (i % 3) * colW + (colW - font.width(label)) / 2
            g.text(font, label, x, top + 92 + (i / 3) * 13, color, false)
        }
        center(g, "This quick tour takes about 30 seconds.", cx, top + 128, Ui.DIM)
        center(g, "You can change everything later with /sp.", cx, top + 140, Ui.DIM)
    }

    private fun themes(g: GuiGraphicsExtractor, mx: Int, my: Int, ix: Int, top: Int, iw: Int) {
        g.text(font, "Choose the look of the menus and panels.", ix + 2, top + 2, Ui.MUTED, false)
        val all = Theme.entries
        val gap = 6
        val tw = (iw - gap * (all.size - 1)) / all.size
        val th = 62
        val ty = top + 16
        all.forEachIndexed { i, t ->
            val x = ix + i * (tw + gap)
            val on = t == Theme.current
            val hover = Ui.inside(mx, my, x, ty, tw, th)
            Ui.box(g, x, ty, tw, th, if (hover || on) Ui.CARD_HOVER else Ui.CARD, if (on) t.gold else if (hover) Ui.FEATURE_BORDER else Ui.BORDER)
            Ui.logo(g, x + (tw - 28) / 2, ty + 5, 28, t)
            // The theme's colors: green and gold
            g.fill(x + 8, ty + 37, x + tw / 2, ty + 40, t.tint(0xFF55FF55.toInt()))
            g.fill(x + tw / 2, ty + 37, x + tw - 8, ty + 40, t.gold)
            val label = if (on) "✔ ${t.label}" else t.label
            g.text(font, label, x + (tw - font.width(label)) / 2, ty + 47, if (on) t.gold else Ui.MUTED, false)
            hits.add(Ui.Hit(x, ty, tw, th) { Config.s.menuTheme = t.id; Config.save() })
        }
        // A small panel in the chosen theme
        val py = ty + th + 10
        val pw = 170
        Ui.box(g, ix + 2, py, pw, 38, Ui.CARD, Ui.BORDER)
        g.text(font, "Critter Safari 2:41", ix + 8, py + 5, Ui.WHITE, false)
        g.text(font, "Forest", ix + 8, py + 20, Ui.GREEN, false)
        val barX = ix + 50
        g.fill(barX, py + 23, barX + 80, py + 25, Ui.BORDER)
        g.fill(barX, py + 23, barX + 53, py + 25, Ui.GREEN)
        g.text(font, "6/9", ix + pw - 18, py + 20, Ui.GOLD, false)
        g.text(font, "Preview", ix + pw + 10, py + 5, Ui.DIM, false)
        g.text(font, "You can change it any time in", ix + pw + 10, py + 18, Ui.FAINT, false)
        g.text(font, "Customizations → Theme.", ix + pw + 10, py + 28, Ui.FAINT, false)
    }

    private fun featuresPage(g: GuiGraphicsExtractor, mx: Int, my: Int, ix: Int, top: Int, iw: Int) {
        g.text(font, "Turn on what you want. Every feature has more settings in /sp.", ix + 2, top + 2, Ui.MUTED, false)
        var y = top + 16
        for (f in features) {
            val rh = if (f.note != null) 26 else 18
            val on = isOn(f)
            val hover = Ui.inside(mx, my, ix, y, iw, rh - 2)
            Ui.box(g, ix, y, iw, rh - 2, if (hover) Ui.CARD_HOVER else Ui.CARD, Ui.BORDER)
            g.text(font, f.icon, ix + 6, y + 4, f.color, false)
            g.text(font, f.title, ix + 18, y + 4, Ui.WHITE, false)
            g.text(font, f.desc, ix + 110, y + 4, Ui.MUTED, false)
            f.note?.let { g.text(font, it, ix + 110, y + 14, 0xFFFF7777.toInt(), false) }
            Ui.switch(g, ix + iw - 28, y + 3, on)
            hits.add(Ui.Hit(ix, y, iw, rh - 2) { set(f, !on) })
            y += rh
        }
    }

    private fun panels(g: GuiGraphicsExtractor, mx: Int, my: Int, ix: Int, top: Int, iw: Int, bottom: Int) {
        // A small screen with three panels
        val sw = iw * 3 / 5
        val sh = 100
        val sx = ix + 2
        val sy = top + 2
        Ui.box(g, sx, sy, sw, sh, 0xFF0E120C.toInt(), Ui.BORDER)
        fun panel(x: Int, y: Int, w: Int, label: String, color: Int) {
            Ui.box(g, x, y, w, 18, Ui.CARD, color)
            g.text(font, label, x + 5, y + 5, color, false)
        }
        panel(sx + 10, sy + 12, 60, "Run", Ui.GREEN)
        panel(sx + sw - 74, sy + 12, 64, "Profit", Ui.GOLD)
        panel(sx + sw / 2 - 34, sy + 60, 68, "Alerts", 0xFFC9A0F0.toInt())
        g.text(font, "↔ drag", sx + 78, sy + 17, Ui.DIM, false)
        g.text(font, "⤡ scroll", sx + sw / 2 + 40, sy + 65, Ui.DIM, false)
        val tx = sx + sw + 12
        val tips = listOf("Drag a panel to move it." to Ui.TEXT, "Scroll on it to resize it." to Ui.TEXT, "Right-click to reset it." to Ui.TEXT)
        tips.forEachIndexed { i, (t, c) -> g.text(font, Ui.fit(font, t, ix + iw - tx), tx, sy + 12 + i * 16, c, false) }
        // The editor only lists panels that are on
        Ui.wrap(font, "Panels that are turned off don't show up in the editor.", ix + iw - tx, 3)
            .forEachIndexed { i, line -> g.text(font, line, tx, sy + 66 + i * 10, Ui.DIM, false) }
        // Open the editor; it comes back to this page
        val label = "Open the panel editor"
        val bw = font.width(label) + 16
        val bx = ix + (iw - bw) / 2
        val by = sy + sh + 12
        val hover = Ui.inside(mx, my, bx, by, bw, 16)
        Ui.box(g, bx, by, bw, 16, if (hover) Ui.PILL_ON else Ui.CARD, Ui.FEATURE_BORDER)
        g.text(font, label, bx + 8, by + 4, if (hover) Ui.PILL_ON_TEXT else Ui.WHITE, false)
        hits.add(Ui.Hit(bx, by, bw, 16) { minecraft.gui.setScreen(safaripatron.hud.HudEditScreen(this)) })
        center(g, "You can also use /sp hud or /sp gui any time.", ix + iw / 2, by + 22, Ui.FAINT)
    }

    private fun done(g: GuiGraphicsExtractor, ix: Int, top: Int, iw: Int) {
        val cx = ix + iw / 2
        Ui.logo(g, cx - 16, top, 32)
        center(g, "Head to the Critter Safari and have fun!", cx, top + 38, Ui.WHITE)
        val cmds = listOf(
            "/sp" to "Open the menu", "/sp hud, /sp gui" to "Move and resize panels",
            "/sp stats" to "Your stats and the Total Profit Tracker", "/sp history" to "Every run you've done",
            "/sp tutorial" to "Show this tour again", "/sp help" to "See every command",
        )
        val cmdW = cmds.maxOf { font.width(it.first) } + 12
        val blockW = cmdW + cmds.maxOf { font.width(it.second) }
        val bx = cx - blockW / 2
        cmds.forEachIndexed { i, (c, d) ->
            g.text(font, c, bx, top + 56 + i * 12, Ui.GOLD, false)
            g.text(font, d, bx + cmdW, top + 56 + i * 12, Ui.MUTED, false)
        }
        center(g, "More options are waiting in /sp → Customizations.", cx, top + 56 + cmds.size * 12 + 8, Ui.DIM)
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            hits.lastOrNull { it.contains(event.x(), event.y()) }?.let { it.action(); return true }
        }
        return super.mouseClicked(event, doubleClick)
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
            if (page == pages - 1) finish() else page++
            return true
        }
        return super.keyPressed(event)
    }

    /** ESC = Skip tour: on to the main menu. */
    override fun onClose() = finish()

    override fun isPauseScreen() = false
}
