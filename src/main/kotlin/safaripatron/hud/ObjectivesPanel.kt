package safaripatron.hud

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.core.BlockPos
import net.minecraft.resources.Identifier
import safaripatron.SafariPatron
import safaripatron.config.Config
import safaripatron.config.Settings
import safaripatron.data.Biome
import safaripatron.data.Critters
import safaripatron.esp.CritterId
import safaripatron.esp.Structures
import safaripatron.resources.DropKind
import safaripatron.resources.FloorDrops
import safaripatron.safari.ChatParser
import safaripatron.safari.Run
import safaripatron.safari.Safari

/** What the Biome Objectives panel needs that isn't kept anywhere else, counted twice a second. */
object Objectives {
    /** Gem podiums in the order the panel shows them. */
    val PODIUMS = listOf(
        BlockPos(-140, 61, 56) to DropKind.PURPLE,
        BlockPos(-137, 61, 51) to DropKind.LIME,
        BlockPos(-140, 61, 46) to DropKind.ORANGE,
    )

    var nestsLeft = 0
        private set
    var wallsLeft = 0
        private set
    var moundsLeft = 0
        private set
    /** Gems on their podium this run (seen on the podium, or "You placed the ... on its podium!"). */
    val placedGems = HashSet<DropKind>()
    private var runMarker = -1L
    private var tick = 0

    fun tick(client: Minecraft) {
        if (runMarker != Run.startStamp) { runMarker = Run.startStamp; placedGems.clear() }
        if (++tick % 10 != 0 || !Safari.inSafari) return
        val level = client.level ?: return
        val player = client.player ?: return
        when (Safari.biome) {
            Biome.FOREST -> nestsLeft = Structures.nestsLeft(level)
            Biome.CAVERN -> {
                wallsLeft = Structures.wallsLeft(level)
                moundsLeft = level.entitiesForRendering().count {
                    it !== player && CritterId.isMound(it) && !it.isRemoved && !CritterId.hidden(it) &&
                        Critters.biomeAt(it.x, it.z) == Biome.CAVERN
                }
                // A placed gem sits on top of its podium
                for ((pos, gem) in PODIUMS) if (level.isLoaded(pos) && !level.getBlockState(pos.above()).isAir) placedGems.add(gem)
            }
            else -> {}
        }
    }

    fun onMessage(raw: String) {
        if (!Safari.inSafari) return
        for (line in raw.lines().map(ChatParser::clean)) {
            for ((_, gem) in PODIUMS) if (line == "You placed the ${gem.label} on its podium!") placedGems.add(gem)
        }
    }

    fun allCaught(biome: Biome) = biome.critters.all { it.name in Run.caught }
}

/** The current biome's objectives: counts that tick off with a green ✔ when done. */
object ObjectivesElement : HudElement {
    override val name = "Biome objectives panel"
    override val pos get() = Config.s.objectivesPanel
    override val defaultPos get() = Settings.DEFAULT_OBJECTIVES
    override fun visible() = Config.s.objectivesHud && Safari.inSafari && Run.running && Safari.biome != null

    private const val PAD = 4
    private const val LINE = 10
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val GRAY = 0xFF777777.toInt()
    private const val GREEN = 0xFF55FF55.toInt()
    private const val EMPTY_GEM = 0xFF555555.toInt()
    private val FOODS = listOf(DropKind.WORM, DropKind.BERRY, DropKind.SEEDS)
    private const val ICON = 9

    /** [value] on the right, or ✔ when [done]; [foods] / [gems] add the Forest food icons or the three gem slots. */
    private class Row(val label: String, val value: String?, val done: Boolean,
                      val foods: Map<DropKind, Int>? = null, val gems: Set<DropKind>? = null)

    private fun rows(biome: Biome, sample: Boolean): List<Row> {
        val caught = Row("Capture all unique critters", null, sample || Objectives.allCaught(biome))
        fun capture(name: String) = Row("Capture $name", null, name in Run.caught)
        return when (biome) {
            Biome.FOREST -> {
                val left = if (sample) mapOf(DropKind.WORM to 2, DropKind.BERRY to 1, DropKind.SEEDS to 0)
                    else FloorDrops.remaining(Biome.FOREST).filterKeys { it in FOODS }.mapKeys { it.key!! }
                val food = left.values.sum()
                val nests = if (sample) 4 else Objectives.nestsLeft
                listOf(caught,
                    Row("Check Beehives", nests.toString(), nests == 0),
                    Row("Feed the birds", food.toString(), food == 0, foods = FOODS.associateWith { left[it] ?: 0 }))
            }
            Biome.CAVERN -> {
                val walls = if (sample) 2 else Objectives.wallsLeft
                val mounds = if (sample) 7 else Objectives.moundsLeft
                listOf(caught,
                    Row("Gemzie Gems", null, false, gems = if (sample) setOf(DropKind.LIME) else Objectives.placedGems),
                    Row("Snoozle Walls", walls.toString(), walls == 0),
                    Row("Rockmite Mounds", mounds.toString(), mounds == 0))
            }
            Biome.ICY -> listOf(caught, capture("Wumpa"))
            Biome.HAUNTED -> listOf(caught, capture("Doomspiral"))
        }
    }

    private fun icon(kind: DropKind) = Identifier.fromNamespaceAndPath(SafariPatron.MOD_ID, kind.texture)

    override fun draw(g: GuiGraphicsExtractor?, font: Font, preview: Boolean): Panels.Size {
        val live = Safari.biome
        val sample = preview && (live == null || !visible())
        val biome = if (sample) Biome.CAVERN else live ?: return Panels.Size(0, 0)
        val list = rows(biome, sample)
        val title = "${biome.label} Objectives"
        val rightW = maxOf(font.width("✔"), font.width("00"), 3 * 10)
        val w = maxOf(PAD + font.width(title) + PAD, PAD + list.maxOf { font.width(it.label) } + 10 + rightW + PAD)
        val h = PAD + LINE + list.sumOf { LINE + (if (it.foods != null) LINE + 1 else 0) } + PAD
        if (g == null) return Panels.Size(w, h)
        g.fill(0, 0, w, h, background())
        g.text(font, title, PAD, PAD, biome.color, true)
        var y = PAD + LINE
        for (r in list) {
            g.text(font, r.label, PAD, y, if (r.done) GRAY else WHITE, true)
            when {
                r.gems != null -> Objectives.PODIUMS.forEachIndexed { i, (_, gem) ->
                    val x = w - PAD - (3 - i) * 10 + 1
                    g.fill(x, y, x + 8, y + 8, if (gem in r.gems) gem.color else EMPTY_GEM)
                }
                r.done -> g.text(font, "✔", w - PAD - font.width("✔"), y, GREEN, true)
                r.value != null -> g.text(font, r.value, w - PAD - font.width(r.value), y, WHITE, true)
            }
            y += LINE
            if (r.foods != null) {
                var x = PAD + 6
                for ((kind, n) in r.foods) {
                    g.blit(RenderPipelines.GUI_TEXTURED, icon(kind), x, y, 0f, 0f, ICON, ICON, 42, 42, 42, 42)
                    g.text(font, n.toString(), x + ICON + 2, y + 1, if (n == 0) GRAY else WHITE, true)
                    x += ICON + 4 + font.width(n.toString()) + 6
                }
                y += LINE + 1
            }
        }
        return Panels.Size(w, h)
    }
}
