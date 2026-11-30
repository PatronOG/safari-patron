package safaripatron.hud

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import safaripatron.config.Config
import safaripatron.config.Settings
import safaripatron.data.Biome
import safaripatron.data.Critters
import safaripatron.esp.CritterId
import safaripatron.profit.Bazaar
import safaripatron.profit.Profit
import safaripatron.profit.TopShards
import safaripatron.safari.Safari

/** How many of each critter are in render right now (counted twice a second). */
object RenderCounts {
    private const val RANGE_SQ = 128.0 * 128.0
    var counts: Map<String, Int> = emptyMap()
        private set
    /** Critters seen in render since you entered the Safari. */
    val seen = HashSet<String>()
    private var tick = 0

    fun tick(client: Minecraft) {
        if (++tick % 10 != 0) return
        val level = client.level
        val player = client.player
        if (level == null || player == null || !Safari.inSafari) { counts = emptyMap(); seen.clear(); return }
        val out = HashMap<String, Int>()
        for (e in level.entitiesForRendering()) {
            if (e === player || e.distanceToSqr(player) > RANGE_SQ) continue
            val c = CritterId.identify(e) ?: continue
            if (CritterId.hidden(e)) continue
            out.merge(c.name, 1, Int::plus)
        }
        counts = out
        seen.addAll(out.keys)
    }
}

/** Best Profit Shards: the current biome's best shards (Top Shards or your own picks), each with its price and how many are in render. */
object ShardPanelElement : HudElement {
    override val name = "Best Profit Shards panel"
    override val pos get() = Config.s.shardPanelPos
    override val defaultPos get() = Settings.DEFAULT_SHARDS
    override fun visible() = Config.s.shardPanel && Safari.inSafari && Safari.biome != null && rows(Safari.biome!!).isNotEmpty()
    override fun enabled() = Config.s.shardPanel

    private const val PAD = 4
    private const val LINE = 10
    private const val GOLD = 0xFFFFAA00.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val GRAY = 0xFF777777.toInt()

    private const val HINT = 0xFFAAAAAA.toInt()

    /** Critters that don't show up on their own: what to do instead of "×0". */
    private val HINTS = mapOf(
        "Honeybug" to "Check Beehives",
        "Rockmite" to "Check Mounds",
        "Snoozle" to "Check Walls",
        "Gemzie" to "Place Gems",
        "Gazer" to "Check Beds",
        "Gimmiegold" to "Drop Coins",
        "Doomspiral" to "Place Incenses",
    )

    private class Row(val name: String, val color: Int, val price: Double, val count: Int) {
        /** What to do until the first one shows up this run; after that just the count. */
        val hint get() = count == 0 && name in HINTS && name !in RenderCounts.seen && name !in safaripatron.safari.Run.caught
        val right get() = if (hint) HINTS.getValue(name) else "×$count"
    }

    private fun rows(biome: Biome): List<Row> {
        val s = Config.s
        val names = when (s.shardPanelModes[biome.name]) {
            "none" -> emptyList()
            "custom" -> biome.critters.map { it.name }.filter { it in s.shardPanelCustom }
            else -> TopShards.top(biome).map { it.name }
        }
        val counts = RenderCounts.counts
        return names.mapNotNull { n ->
            val c = Critters.named(n) ?: return@mapNotNull null
            Row(n, c.rarity.color, Bazaar.price(Bazaar.shardId(n), s.profitSellOffer), counts[n] ?: 0)
        }.sortedByDescending { it.price } // most expensive on top
    }

    override fun draw(g: GuiGraphicsExtractor?, font: Font, preview: Boolean): Panels.Size {
        val live = Safari.biome
        val sample = preview && (live == null || !visible())
        val biome = if (sample) Biome.HAUNTED else live ?: return Panels.Size(0, 0)
        val list = if (sample) listOf(
            Row("Hideonwall", 0xFF5555FF.toInt(), 124_000.0, 2), Row("Hideyho", 0xFF5555FF.toInt(), 98_500.0, 1),
            Row("Doomspiral", 0xFFFFAA00.toInt(), 61_200.0, 0)) else rows(biome)
        val title = "Best Profit Shards · ${biome.label}"
        val nameW = list.maxOfOrNull { font.width(it.name) } ?: 0
        val priceW = list.maxOfOrNull { font.width(Profit.coins(it.price)) } ?: 0
        val countW = maxOf(font.width("×00"), list.maxOfOrNull { font.width(it.right) } ?: 0)
        val w = maxOf(PAD + font.width(title) + PAD, PAD + nameW + 8 + priceW + 8 + countW + PAD)
        val h = PAD + LINE + list.size * LINE + PAD
        if (g == null) return Panels.Size(w, h)
        g.fill(0, 0, w, h, background())
        g.text(font, title, PAD, PAD, biome.color, true)
        var y = PAD + LINE
        for (r in list) {
            g.text(font, r.name, PAD, y, r.color, true)
            val count = r.right
            val color = when { r.count > 0 -> WHITE; r.hint -> HINT; else -> GRAY }
            g.text(font, count, w - PAD - font.width(count), y, color, true)
            val price = Profit.coins(r.price)
            g.text(font, price, w - PAD - countW - 8 - font.width(price), y, GOLD, true)
            y += LINE
        }
        return Panels.Size(w, h)
    }
}
