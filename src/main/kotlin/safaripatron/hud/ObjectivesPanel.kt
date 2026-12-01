package safaripatron.hud

import com.google.gson.JsonParser
import com.mojang.serialization.JsonOps
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.resources.Identifier
import net.minecraft.world.entity.Display
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.ResolvableProfile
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
import java.util.Base64

/** What the Biome Objectives panel needs that isn't kept anywhere else, counted twice a second. */
object Objectives {
    /** Gem podiums in the order the panel shows them. */
    val PODIUMS = listOf(
        BlockPos(-140, 61, 56) to DropKind.PURPLE,
        BlockPos(-137, 61, 51) to DropKind.LIME,
        BlockPos(-140, 61, 46) to DropKind.ORANGE,
    )
    val FOODS = listOf(DropKind.WORM, DropKind.BERRY, DropKind.SEEDS)
    private const val MOUND_TEXTURE = "5dbaab74d1acd0abe9d04abe9928725de5d4495fcb63b647228caf6944c20800"

    var nestsLeft = 0
        private set
    var wallsLeft = 0
        private set
    var moundsLeft = 0
        private set
    /** Gems on their podium this run (seen on the podium, or "You placed the ... on its podium!"). */
    private val gemMemory = HashSet<DropKind>()
    /** Clears itself when a new run starts, even when FloorDrops reads it before [tick] runs this tick. */
    val placedGems: HashSet<DropKind>
        get() { refreshRun(); return gemMemory }
    /** Whether food / Shining Coins were in the inventory or on the ground at some point this run. */
    var hadFood = false
        private set
    var hadCoins = false
        private set
    /** The look of a mound and of a Snoozle wall, taken from the world. */
    var moundStack: ItemStack? = null
        private set
    var wallStack: ItemStack? = null
        private set
    private var runMarker = -1L
    private var tick = 0

    private fun head(profileJson: String): ItemStack? = runCatching {
        val profile = ResolvableProfile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(profileJson)).result().orElse(null)
            ?: return null
        ItemStack(Items.PLAYER_HEAD).also { it.set(DataComponents.PROFILE, profile) }
    }.getOrNull()

    /** The mound head saved from a real mound, or one made from its texture until a mound has been seen. */
    val savedMound: ItemStack by lazy {
        Config.s.moundHead?.let(::head) ?: run {
            val skin = """{"textures":{"SKIN":{"url":"http://textures.minecraft.net/texture/$MOUND_TEXTURE"}}}"""
            val value = Base64.getEncoder().encodeToString(skin.toByteArray())
            head("""{"properties":[{"name":"textures","value":"$value"}]}""")
        } ?: ItemStack(Items.PLAYER_HEAD)
    }

    /** Keeps a real mound's head in the settings, once. */
    private fun saveMound(stack: ItemStack) {
        if (Config.s.moundHead != null) return
        val profile = stack.get(DataComponents.PROFILE) ?: return
        ResolvableProfile.CODEC.encodeStart(JsonOps.INSTANCE, profile).result().ifPresent {
            Config.s.moundHead = it.toString()
            Config.save()
        }
    }

    fun foodHeld() = FOODS.sumOf { FloorDrops.held(it) }
    fun foodOnGround() = FloorDrops.remaining(Biome.FOREST).filterKeys { it in FOODS }.values.sum()
    fun coinsHeld() = FloorDrops.held(DropKind.COIN)
    fun coinsOnGround() = FloorDrops.remaining(Biome.HAUNTED)[DropKind.COIN] ?: 0

    private fun refreshRun() {
        if (runMarker != Run.startStamp) {
            runMarker = Run.startStamp; gemMemory.clear(); hadFood = false; hadCoins = false
        }
    }

    fun tick(client: Minecraft) {
        refreshRun()
        if (++tick % 10 != 0 || !Safari.inSafari || !Run.running) return
        val level = client.level ?: return
        val player = client.player ?: return
        if (foodHeld() + foodOnGround() > 0) hadFood = true
        if (coinsHeld() + coinsOnGround() > 0) hadCoins = true
        when (Safari.biome) {
            Biome.FOREST -> nestsLeft = Structures.nestsLeft(level)
            Biome.CAVERN -> {
                wallsLeft = Structures.wallsLeft(level)
                Structures.wallBlock(level)?.block?.asItem()?.takeIf { it != Items.AIR }?.let { wallStack = ItemStack(it) }
                val mounds = level.entitiesForRendering().filter {
                    it !== player && CritterId.isMound(it) && !it.isRemoved && !CritterId.hidden(it) &&
                        Critters.biomeAt(it.x, it.z) == Biome.CAVERN
                }
                moundsLeft = mounds.size
                (mounds.firstOrNull() as? Display.ItemDisplay)?.let {
                    if (moundStack == null) { moundStack = it.itemStack.copy(); saveMound(it.itemStack) }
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
            if (line.startsWith("A Gimmiegold appeared out of nowhere and gobbled up your Shining Coin")) hadCoins = true
        }
    }

    fun allCaught(biome: Biome) = biome.critters.all { it.name in Run.caught }
}

/** The current biome's objectives, each with its icon, ticked off with a green ✔ when done. */
object ObjectivesElement : HudElement {
    override val name = "Biome objectives panel"
    override val pos get() = Config.s.objectivesPanel
    override val defaultPos get() = Settings.DEFAULT_OBJECTIVES
    override fun visible() = Config.s.objectivesHud && Safari.inSafari && Run.running && Safari.biome != null &&
        Safari.biome!!.name in Config.s.objectivesBiomes
    override fun enabled() = Config.s.objectivesHud

    private const val PAD = 4
    private const val LINE = 13
    private const val ICON = 11
    /** The gem slots are bigger, on a taller row. */
    private const val GEM = 15
    private const val GEM_LINE = 17
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val GRAY = 0xFF777777.toInt()
    private const val GREEN = 0xFF55FF55.toInt()

    private fun gui(name: String) = Identifier.fromNamespaceAndPath(SafariPatron.MOD_ID, "textures/gui/$name.png")
    private fun drop(kind: DropKind) = Identifier.fromNamespaceAndPath(SafariPatron.MOD_ID, kind.texture)

    /** How a row's icon is drawn. */
    private sealed interface Icon
    private class Texture(val id: Identifier, val size: Int) : Icon
    private class Item(val stack: () -> ItemStack?) : Icon
    private class CritterIcon(val name: String) : Icon

    private val CAPSULE = Texture(gui("capsule"), 16)

    /**
     * [value] on the right, or ✔ when [done]; [ground] adds a line with the food on the ground by kind,
     * [gems] shows the three gem slots instead of a value.
     */
    private class Row(val icon: Icon, val label: String, val value: String?, val done: Boolean,
                      val ground: Map<DropKind, Int>? = null, val gems: Set<DropKind>? = null)

    private fun rows(biome: Biome, sample: Boolean): List<Row> {
        val caught = Row(CAPSULE, "Capture all unique critters", null, sample || Objectives.allCaught(biome))
        fun capture(name: String) = Row(CritterIcon(name), "Capture $name", null, name in Run.caught)
        return when (biome) {
            Biome.FOREST -> {
                val ground = if (sample) mapOf(DropKind.WORM to 2, DropKind.BERRY to 1, DropKind.SEEDS to 0)
                    else Objectives.FOODS.associateWith { FloorDrops.remaining(Biome.FOREST)[it] ?: 0 }
                val held = if (sample) 3 else Objectives.foodHeld()
                val onGround = ground.values.sum()
                val nests = if (sample) 4 else Objectives.nestsLeft
                listOf(caught,
                    Row(Item { ItemStack(Items.BEE_NEST) }, "Check Beehives", nests.toString(), nests == 0),
                    Row(Texture(gui("birdfeeder"), 16), "Feed the birds", "$held ($onGround)",
                        !sample && Objectives.hadFood && held == 0 && onGround == 0, ground = ground))
            }
            Biome.CAVERN -> {
                val walls = if (sample) 2 else Objectives.wallsLeft
                val mounds = if (sample) 7 else Objectives.moundsLeft
                listOf(caught,
                    Row(Texture(gui("gem_empty"), 42), "Gemzie Gems", null, !sample && "Gemzie" in Run.caught,
                        gems = if (sample) setOf(DropKind.LIME) else Objectives.placedGems),
                    Row(Item { Objectives.wallStack ?: ItemStack(Items.TERRACOTTA) }, "Snoozle Walls", walls.toString(), walls == 0),
                    Row(Item { Objectives.moundStack ?: Objectives.savedMound }, "Rockmite Mounds", mounds.toString(), mounds == 0))
            }
            Biome.ICY -> listOf(caught, capture("Wumpa"))
            Biome.HAUNTED -> {
                val held = if (sample) 1 else Objectives.coinsHeld()
                val onGround = if (sample) 2 else Objectives.coinsOnGround()
                listOf(caught,
                    Row(Texture(drop(DropKind.COIN), 42), "Check Gimmiegolds", "$held ($onGround)",
                        !sample && Objectives.hadCoins && held == 0 && onGround == 0),
                    capture("Doomspiral"))
            }
        }
    }

    private fun drawIcon(g: GuiGraphicsExtractor, icon: Icon, x: Int, y: Int, size: Int) {
        when (icon) {
            is Texture -> g.blit(RenderPipelines.GUI_TEXTURED, icon.id, x, y, 0f, 0f, size, size, icon.size, icon.size, icon.size, icon.size)
            is CritterIcon -> CritterIcons.drawFit(g, icon.name, x, y, size)
            is Item -> icon.stack()?.let { stack ->
                g.pose().pushMatrix()
                g.pose().translate(x.toFloat(), y.toFloat())
                g.pose().scale(size / 16f, size / 16f)
                g.item(stack, 0, 0)
                g.pose().popMatrix()
            }
        }
    }

    override fun draw(g: GuiGraphicsExtractor?, font: Font, preview: Boolean): Panels.Size {
        val live = Safari.biome
        val sample = preview && (live == null || !visible())
        val biome = if (sample) Biome.CAVERN else live ?: return Panels.Size(0, 0)
        val list = rows(biome, sample)
        val title = "${biome.label} Objectives"
        val textX = PAD + ICON + 4
        val rightW = list.maxOf { r ->
            when {
                r.gems != null -> 3 * (GEM + 1)
                else -> maxOf(font.width("✔"), font.width(r.value ?: ""))
            }
        }
        val w = maxOf(textX + font.width(title) + PAD, textX + list.maxOf { font.width(it.label) } + 10 + rightW + PAD)
        fun rowH(r: Row) = if (r.gems != null && !r.done) GEM_LINE else LINE
        val h = PAD + LINE + list.sumOf { rowH(it) + (if (it.ground != null) LINE else 0) } + PAD - 2
        if (g == null) return Panels.Size(w, h)
        g.fill(0, 0, w, h, background())
        // Title on the same line as every other panel's (PAD from the top), the icon centered on it
        BiomeIcons.draw(g, biome, PAD, PAD - (ICON - 8) / 2 - 1, ICON)
        g.text(font, title, textX, PAD, biome.color, true)
        var y = PAD + LINE
        for (r in list) {
            val rh = rowH(r)
            val mid = y + (rh - LINE) / 2
            drawIcon(g, r.icon, PAD, mid, ICON)
            g.text(font, r.label, textX, mid + 2, if (r.done) GRAY else WHITE, true)
            when {
                r.done -> g.text(font, "✔", w - PAD - font.width("✔"), mid + 2, GREEN, true)
                r.gems != null -> Objectives.PODIUMS.forEachIndexed { i, (_, gem) ->
                    val x = w - PAD - (3 - i) * (GEM + 1)
                    val tex = if (gem in r.gems) Texture(drop(gem), 42) else Texture(gui("gem_empty"), 42)
                    drawIcon(g, tex, x, y + 1, GEM)
                }
                r.value != null -> g.text(font, r.value, w - PAD - font.width(r.value), mid + 2, WHITE, true)
            }
            y += rh
            if (r.ground != null) {
                var x = textX
                for ((kind, n) in r.ground) {
                    drawIcon(g, Texture(drop(kind), 42), x, y, ICON - 2)
                    g.text(font, n.toString(), x + ICON, y + 1, if (n == 0) GRAY else WHITE, true)
                    x += ICON + font.width(n.toString()) + 8
                }
                y += LINE
            }
        }
        return Panels.Size(w, h)
    }
}
