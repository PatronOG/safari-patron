package safaripatron.ui

import safaripatron.Brand
import safaripatron.config.Config
import safaripatron.contest.Contest
import safaripatron.sparkling.SparklingFinder

/** Everything the menu can show, grouped by category. */
object SettingsModel {
    sealed class Item(val name: String, val desc: String)
    class Toggle(name: String, desc: String, val get: () -> Boolean, val set: (Boolean) -> Unit) : Item(name, desc)
    /** A button. confirm = the first click only arms it ("Confirm?"), a second click within 3 s runs it. */
    class Action(name: String, desc: String, val label: String, val confirm: Boolean = false, val run: () -> Unit) : Item(name, desc)
    class Prefix(val style: Brand.Style) : Item(style.id, "Chat prefix style")
    class Info(name: String, desc: String) : Item(name, desc)
    /** Dropdown. single = pick exactly one (closes on pick), otherwise several at once. */
    class Multi(name: String, desc: String, val options: List<Option>, val single: Boolean = false) : Item(name, desc)
    /** One line of free text, edited in place. */
    class Text(name: String, desc: String, val get: () -> String, val set: (String) -> Unit) : Item(name, desc)
    /** − value + buttons: an Int from min to max in steps of 1, shown by [format]. */
    class Stepper(name: String, desc: String, val min: Int, val max: Int, val format: (Int) -> String,
                  val get: () -> Int, val set: (Int) -> Unit) : Item(name, desc)
    /**
     * Two handles on one track: a range from [min] to [max] (whole numbers), at least [gap] apart.
     * [danger] marks the end of the track from that value on in red (e.g. the Safari Manager's kick).
     */
    class Range(name: String, desc: String, val min: Int, val max: Int, val gap: Int, val format: (Int) -> String,
                val get: () -> Pair<Int, Int>, val danger: Int? = null, val set: (Int, Int) -> Unit) : Item(name, desc)
    /** A key, set by clicking the row and pressing it; Esc sets it to none. [get] / [set] use the game's key names. */
    class Key(name: String, desc: String, val get: () -> String, val set: (String) -> Unit) : Item(name, desc)
    class Option(val label: String, val get: () -> Boolean, val set: (Boolean) -> Unit)
    /** A color (0xRRGGBB); set(null) = back to [default]. Opens the color picker. */
    class ColorPick(name: String, desc: String, val default: Int, val custom: () -> Int?, val set: (Int?) -> Unit) : Item(name, desc) {
        fun get() = custom() ?: default
    }
    /** Which sound an event plays. Opens the sound picker. */
    class SoundPick(val cue: safaripatron.sound.Sounds.Cue, desc: String) : Item(cue.label, desc)

    class Category(
        val id: String,
        val title: String,
        val icon: String,
        val iconColor: Int,
        val summary: String,
        /** On/Off pill on the main menu card; null = no pill. */
        val enabled: (() -> Boolean)?,
        /** Red text after the title on its settings page, e.g. "(Use at your own risk)". */
        val note: String? = null,
        /** Sub-pages shown as a second row of tabs (Customizations); empty = the category is one page. */
        val subs: List<Category> = emptyList(),
        val items: () -> List<Item>,
    )

    private val s get() = Config.s

    private fun toggle(name: String, desc: String, get: () -> Boolean, set: (Boolean) -> Unit) =
        Toggle(name, desc, get) { set(it); Config.save() }

    private fun option(label: String, get: () -> Boolean, set: (Boolean) -> Unit) =
        Option(label, get) { set(it); Config.save() }

    private fun choice(name: String, desc: String, values: List<String>, labels: (String) -> String,
                       get: () -> String, set: (String) -> Unit) =
        Multi(name, desc, values.map { v -> Option(labels(v), { get() == v }) { if (it) { set(v); Config.save() } } }, single = true)

    private fun text(name: String, desc: String, get: () -> String, set: (String) -> Unit) =
        Text(name, desc, get) { set(it); Config.save() }

    private fun messageLabel(v: String) = if (v == "other") "Custom" else v

    private val all: List<Category> = listOf(
        Category("sparkling", "Sparkling", "✦", 0xFFFFB627.toInt(), "Finder and panels", { s.sparklingFinder }) {
            listOf(
                toggle("Sparkling Finder", "Alert, box and waypoint §c(Use at your own risk)", { s.sparklingFinder }) { s.sparklingFinder = it },
                toggle("Sparkling Finder Cinematic", "A full-screen scene when a sparkling is found, the HUD hides while it plays", { s.sparklingCinematic }) { s.sparklingCinematic = it },
                toggle("Auto share to party", "Sends the sparkling's location to party chat", { s.sparklingAutoShare }) { s.sparklingAutoShare = it },
                toggle("Last Sparkling Message", "Runs and time since the last one", { s.sparklingInterval }) { s.sparklingInterval = it },
                toggle("Sparklings Panel", "Shows the caught and missing sparklings of the biome", { s.sparklingCollectionHud }) { s.sparklingCollectionHud = it },
                toggle("Total Sparklings Panel", "Shows all 37 sparklings, caught and missing, in the middle area", { s.sparklingTotalHud }) { s.sparklingTotalHud = it },
                Info("Critterdex Sync", "Open the Sparkling Critterdex"),
                Action("Reset Sparklings", "Forget all caught sparklings", "Reset", confirm = true) {
                    s.sparklingCollection.clear(); Config.save()
                },
                Action("Clear Sparkling Finder Panel", "Remove the sparkling alert and waypoint on screen", "Clear", confirm = true) { SparklingFinder.clear() },
            )
        },
        Category("esp", "ESP", "◈", 0xFF5DCAA5.toInt(), "Critters and drops", { s.esp }, "(Use at your own risk)") {
            listOf(
                toggle("Critter ESP", "Boxes around critters", { s.esp }) { s.esp = it },
                toggle("Floor Drop ESP", "Mark floor drop spots", { s.floorDrops }) { s.floorDrops = it },
                toggle("Floor Drop Holograms", "The predicted item floats above the floor drop ESP", { s.floorDropContents }) { s.floorDropContents = it },
                toggle("Bee Nest ESP", "Honeybug nests in Forest", { s.beeNests }) { s.beeNests = it },
                toggle("Snoozle Wall ESP", "Breakable walls in Cavern", { s.snoozleWalls }) { s.snoozleWalls = it },
            )
        },
        Category("party", "Party", "⚑", 0xFFC9A0F0.toInt(), "Warp check, hotspot",
            { s.warpCheck || s.hotspotAnnounce || s.hotspotAssign || s.biomeAnnouncements || s.warpScreen || s.hotspotScreen || s.biomeScreen }) {
            listOf(
                toggle("Warp Check", "Checks the party: 4/4 Players in Safari.", { s.warpCheck }) { s.warpCheck = it },
                toggle("Hotspot Sharing", "Shares your hotspot biome with the party §eYou can turn this off while using Hotspot assignment.", { s.hotspotAnnounce }) { s.hotspotAnnounce = it },
                toggle("Hotspot Assignment", "Places everyone by their hotspot: IGN: Forest | IGN: Icy ✦ ...",
                    { s.hotspotAssign }) { s.hotspotAssign = it },
                choice("Biome Announcements", "Shares finished biomes in party chat: Forest Done!", listOf("off", "done", "times"),
                    { when (it) { "off" -> "Off"; "times" -> "Done! + Time and PB"; else -> "Done!" } },
                    { if (!s.biomeAnnouncements) "off" else if (s.biomeTimes) "times" else "done" }) {
                    s.biomeAnnouncements = it != "off"; s.biomeTimes = it == "times"
                },
            )
        },
        Category("capsule", "Helpers", "➶", 0xFF85B7EB.toInt(), "Capsules, gems and food",
            { s.capsuleTrajectory || s.masterfulTargetFilter || s.wumpaSkip || s.doomspiralTimer || s.cavernGemMode != "off" || s.scrappyFoodHints || s.hideyhoAutoSure || s.incenseCandleTarget || s.rockmiteHoldClick || s.clearWater }) {
            listOf(
                toggle("Capsule Helper", "Shows the capsule's flight path and where it lands §c(Use at your own risk)", { s.capsuleTrajectory }) { s.capsuleTrajectory = it },
                toggle("Masterful Target Filter", "Only throw at Doomspiral, Wumpa, Macaw, Gemzie or Scrappy §c(Use at your own risk)", { s.masterfulTargetFilter }) { s.masterfulTargetFilter = it },
                toggle("Wumpa Skip Helper", "Where to stand and aim, with a Masterful timer", { s.wumpaSkip }) { s.wumpaSkip = it },
                toggle("Doomspiral Timer", "Over Doomspiral while it rises: when a capsule can first hit it", { s.doomspiralTimer }) { s.doomspiralTimer = it },
                toggle("Hideyho Check", "Shows whether Hideyho hides inside the house", { s.hideyhoInside }) { s.hideyhoInside = it },
                toggle("Hideyho Auto-Sure", "Accepts Hideyho's challenge §c(Use at your own risk)", { s.hideyhoAutoSure }) { s.hideyhoAutoSure = it },
                choice("Cavern Gem Helper", "Selects the matching hotbar gem while looking at its podium §c(Use at your own risk)", listOf("off", "select", "auto"),
                    { when (it) { "off" -> "Off"; "auto" -> "Select and Place"; else -> "Select Gem" } },
                    { s.cavernGemMode }) { s.cavernGemMode = it },
                toggle("Scrappy Food", "Shows its food icon before feeding", { s.scrappyFoodHints }) { s.scrappyFoodHints = it },
                toggle("Rockmite Clicker", "Hold left mouse on a Rockmite mound to repeat attacks §c(Use at your own risk)", { s.rockmiteHoldClick }) { s.rockmiteHoldClick = it },
                toggle("Incense Candle Hitbox", "Target the full red candle block while holding Soothing Incense in Haunted §c(Use at your own risk)", { s.incenseCandleTarget }) { s.incenseCandleTarget = it },
                toggle("Clear Water", "See through Safari water", { s.clearWater }) { s.clearWater = it },
                toggle("Safari Patron Painting", "Our poster over the painting on the Haunted stairs. Only you see it", { s.hauntedPainting }) { s.hauntedPainting = it },
            )
        },
        Category("contest", "Miria's Contest", "✪", 0xFFFFCC66.toInt(), "Timer, ticket, alerts", { s.contest }) {
            buildList {
                add(toggle("Contest Tracker", "Turns the whole Miria's Contest system on or off", { s.contest }) { s.contest = it })
                add(toggle("Contest Panel", "On-screen panel with time, bracket, score and ticket", { s.contestHud }) { s.contestHud = it })
                add(toggle("Honeyhives", "Honeyhive waypoints and refill timers", { s.honeyhives }) { s.honeyhives = it })
                add(toggle("Hide Hives When Done", "Once your ticket is earned", { s.honeyhivesHideWhenDone }) { s.honeyhivesHideWhenDone = it })
                add(toggle("Ticket Message", "Tells party chat when you earn your ticket", { s.contestTicketAnnounce }) { s.contestTicketAnnounce = it })
                add(toggle("Start Message", "Tells party chat when a new Miria's Contest starts", { s.contestStartAnnounce }) { s.contestStartAnnounce = it })
                add(toggle("Incomplete Warnings", "Warns you on screen when your ticket isn't earned yet", { s.contestWarn }) { s.contestWarn = it })
            }
        },
        Category("profit", "Profit", "♦", 0xFF8FD16A.toInt(), "Session and total", { s.profitTracker }) {
            listOf(
                toggle("Profit Tracker", "Turns the whole Profit Tracker system on or off", { s.profitTracker }) { s.profitTracker = it },
                toggle("Total Profit Panel", "Shows the items you've earned of all time (outside the Safari)", { s.totalProfitHud }) { s.totalProfitHud = it },
                toggle("Session Profit Panel", "Shows this session's total profit, runs and average run time (in the Safari)", { s.profitHud }) { s.profitHud = it },
                toggle("Best Profit Shards Panel", "Shows the biome's best shards and how many of each critter are in render", { s.shardPanel }) { s.shardPanel = it },
                Action("New Session", "Reset your session profit.", "Reset", confirm = true) {
                    safaripatron.profit.Profit.newSession()
                },
                Action("Reset Total", "Forget all-time profit", "Reset", confirm = true) { safaripatron.profit.Profit.resetTotal() },
            )
        },
        Category("chat", "Clear Chat", "✉", 0xFF9FD3E8.toInt(), "Hide Safari spam from chat",
            { s.hideCapsuleMessages || s.hideShardMessages || s.hideCritterMessages || s.hideFloorDropMessages || s.hideBiomeMessages }) {
            listOf(
                Info("Clear Chat", "Hides these messages from your chat. The mod still reads them, so profit, objectives and history keep counting"),
                toggle("Capsule Messages", "You threw a Critter Capsule at... · The ... escaped your Critter Capsule!", { s.hideCapsuleMessages }) { s.hideCapsuleMessages = it },
                toggle("Shard Messages", "CAPTURE! You caught... · LOOT SHARE! You received... §7(Sparkling catches always show)", { s.hideShardMessages }) { s.hideShardMessages = it },
                toggle("Critter Messages", "Mound and wall cracks, Shyworm, Chuckwalla, enraged Doomspiral", { s.hideCritterMessages }) { s.hideCritterMessages = it },
                toggle("Floor Drop Messages", "FLOOR DROP! You found...", { s.hideFloorDropMessages }) { s.hideFloorDropMessages = it },
                toggle("Biome Event Messages", "Haunted darkness, Wumpa and the cave, Icy footsteps, chamber door, BRRR!", { s.hideBiomeMessages }) { s.hideBiomeMessages = it },
            )
        },
        Category("panels", "Panels", "✥", 0xFFE3C35A.toInt(), "Move, resize, extra panels", null) {
            listOf(
                Action("Move panels", "Opens the panel editor", "Open") { MenuNav.openHud() },
                Action("Reset all panels", "Back to default places", "Reset", confirm = true) { safaripatron.hud.Hud.resetAll() },
                toggle("Safari Entry Cooldown", "Shows a 30 second countdown after entering Critter Safari", { s.entryCooldownHud }) { s.entryCooldownHud = it },
                toggle("Ticket Reminder", "Shows Give your ticket! if you haven't given the Safari Manager your ticket yet. He kicks you at 30 seconds",
                    { s.ticketReminder }) { s.ticketReminder = it },
                toggle("Lake Clear Alert", "Shows Lake Clear! when Tepid, Mantis Shrimp and Nozzlenose are caught. For the party's Icy player and anyone in Icy at that moment",
                    { s.lakeClear }) { s.lakeClear = it },
                choice("Biome Splits", "Shows each biome's time as soon as it is done. Compare: green when faster than your PB, red when slower",
                    listOf("off", "on", "compare"), { when (it) { "off" -> "Off"; "compare" -> "On + Compare to PB"; else -> "On" } },
                    { if (!s.biomeSplitsHud) "off" else if (s.biomeSplitsCompare) "compare" else "on" }) {
                    s.biomeSplitsHud = it != "off"; s.biomeSplitsCompare = it == "compare"
                },
                toggle("Biome Objectives", "Shows the current biome's objectives, ticked off when done", { s.objectivesHud }) { s.objectivesHud = it },
            )
        },
        Category("commands", "Commands", "☰", 0xFFCFDAC6.toInt(), "All /sp commands", null) {
            listOf(
                Info("/sp", "Open this menu"),
                Info("/sp help", "List all commands in chat"),
                Info("/sp hud", "Move the panels"),
                Info("/sp capsule", "Toggle Capsule Helper"),
                Info("/sp contest", "Toggle Miria's Contest tracker"),
                Info("/sp resetsession", "Reset your session profit"),
                Info("/sp sessionprofit", "Session profit in chat"),
                Info("/sp totalprofit", "Total Safari profit in chat"),
                Info("/sp sparkling", "Toggle sparkling finder"),
                Info("/sp esp", "Toggle critter ESP"),
                Info("/sp warp", "Toggle warp check"),
                Info("/sp hotspot", "Toggle hotspot sharing"),
                Info("/sp announce", "Toggle biome announcements"),
                Info("/sp prefix <style>", "Change the chat prefix colors"),
                Info("/sp status", "Show mod status"),
                Info("/sp newrun", "Reset the run"),
            )
        },
    )

    private fun colorPick(name: String, desc: String, key: String, default: Int) =
        ColorPick(name, desc, default and 0xFFFFFF, { Config.s.customColors[key] }) { v ->
            if (v == null) Config.s.customColors.remove(key) else Config.s.customColors[key] = v; Config.save()
        }

    private fun page(id: String, title: String, items: () -> List<Item>) =
        Category(id, title, "", 0, "", null, items = items)

    /** The Customizations screen: headings as tabs, some with sub-pages. */
    val customize: List<Category> by lazy { listOf(
        Category("c_theme", "Theme & Prefix", "✎", 0xFFE59BD0.toInt(), "", null) {
            listOf<Item>(
                choice("Menu Theme", "Colors of every Safari Patron menu", safaripatron.ui.Theme.entries.map { it.id },
                    { id -> safaripatron.ui.Theme.of(id).label }, { s.menuTheme }) { s.menuTheme = it },
                Info("Chat Prefix", "Select a style from below"),
            ) + Brand.Style.entries.map { Prefix(it) }
        },
        Category("c_panels", "Panels", "✥", 0xFFE3C35A.toInt(), "", null, subs = listOf(
            page("c_panels_general", "General") { buildList<Item> {
                add(Stepper("Panel Background Opacity", "How dark the background of every panel is", 0, 20,
                    { "${it * 5}%" }, { s.panelOpacity / 5 }) { s.panelOpacity = it * 5; Config.save() })
                add(Info("Biome Objectives", ""))
                add(Multi("Show Objectives In", "Biomes the Biome Objectives panel shows in",
                    safaripatron.data.Biome.entries.map { b ->
                        option(b.label, { b.name in s.objectivesBiomes }) { on ->
                            if (on) s.objectivesBiomes.add(b.name) else s.objectivesBiomes.remove(b.name)
                        }
                    }))
                add(Info("Critter Lists", "Biome and sparkling lists"))
                add(toggle("Critter List Icons", "Creature sprites beside names in the biome and sparkling lists", { s.critterListIcons }) { s.critterListIcons = it })
                add(Info("Achievements", ""))
                add(choice("Achievement Panel", "On-screen box when you unlock one",
                    listOf("off", "common", "uncommon", "rare", "epic", "legendary", "mythic"),
                    { when (it) { "off" -> "Off"; "common" -> "All"; else -> it.replaceFirstChar { c -> c.uppercase() } + "+" } },
                    { s.achievementToasts }) { s.achievementToasts = it })
                add(Info("Contest", "Miria's Contest panel and messages"))
                add(choice("Contest Ticket Tier", "Which ticket counts as done", listOf("basic", "first"),
                    { if (it == "first") "First-Class" else "Basic" },
                    { if (s.contestFirstClass) "first" else "basic" }) { s.contestFirstClass = it == "first" })
                add(choice("Contest Ticket Text", "Message sent to party chat when you earn your ticket", Contest.TICKET_CHOICES, ::messageLabel,
                    { s.contestTicketChoice }) { s.contestTicketChoice = it })
                if (s.contestTicketChoice == "other")
                    add(text("Custom Ticket Text", "Your own message", { s.contestTicketCustom }) { s.contestTicketCustom = it })
                add(choice("Contest Start Text", "Message sent to party chat when a new contest starts", Contest.START_CHOICES, ::messageLabel,
                    { s.contestStartChoice }) { s.contestStartChoice = it })
                if (s.contestStartChoice == "other")
                    add(text("Custom Start Text", "Your own message", { s.contestStartCustom }) { s.contestStartCustom = it })
                add(Multi("Contest Warn at", "How many minutes before the contest ends the warning shows", listOf(
                    option("5 minutes", { s.contestWarn5 }) { s.contestWarn5 = it },
                    option("3 minutes", { s.contestWarn3 }) { s.contestWarn3 = it },
                    option("1 minute", { s.contestWarn1 }) { s.contestWarn1 = it },
                )))
                add(choice("Contest Warning Title", "The text of the warning shown before the contest ends", listOf("off", "incomplete", "custom"),
                    { when (it) { "off" -> "Off"; "custom" -> "Custom"; else -> "INCOMPLETE!" } },
                    { s.contestWarnTitleMode }) { s.contestWarnTitleMode = it })
                if (s.contestWarnTitleMode == "custom")
                    add(text("Custom Warning Title", "Your own text", { s.contestWarnTitleCustom }) { s.contestWarnTitleCustom = it })
            } },
            page("c_panels_profit", "Profit") { listOf<Item>(Info("Best Profit Shards", "What the Best Profit Shards panel lists")) + safaripatron.data.Biome.entries.map { biome ->
                val key = biome.name
                fun mode() = s.shardPanelModes[key] ?: "top"
                Multi("${biome.label} Shards", "What the panel lists in ${biome.label}. Default is the 5 best in /sp topshards",
                    listOf(
                        option("Default (Top Shards)", { mode() == "top" }) { on ->
                            if (on) { s.shardPanelModes.remove(key); s.shardPanelCustom.removeAll(biome.critters.map { it.name }.toSet()) }
                        },
                        option("None", { mode() == "none" }) { on ->
                            if (on) { s.shardPanelModes[key] = "none"; s.shardPanelCustom.removeAll(biome.critters.map { it.name }.toSet()) }
                            else s.shardPanelModes.remove(key)
                        },
                    ) + biome.critters.map { c ->
                        option(c.name, { mode() == "custom" && c.name in s.shardPanelCustom }) { on ->
                            if (on) {
                                if (mode() != "custom") s.shardPanelCustom.removeAll(biome.critters.map { it.name }.toSet())
                                s.shardPanelCustom.add(c.name); s.shardPanelModes[key] = "custom"
                            } else {
                                s.shardPanelCustom.remove(c.name)
                                if (biome.critters.none { it.name in s.shardPanelCustom }) s.shardPanelModes.remove(key)
                            }
                        }
                    })
            } + listOf(
                Info("Total Profit", "The total profit panel"),
                choice("Total Profit Panel Shows", "Never inside the Safari", listOf("entrance", "all"),
                    { if (it == "entrance") "Critter Safari Entrance" else "All Places" },
                    { s.totalProfitWhere }) { s.totalProfitWhere = it },
                choice("Total Profit Panel Rows", "More scroll in inventories", listOf("5", "10", "15", "20"), { it },
                    { s.totalProfitRows.toString() }) { s.totalProfitRows = it.toInt(); safaripatron.hud.TotalProfitElement.scroll = 0 },
                Info("Profit Tracker", "Prices"),
                choice("Price", "Bazaar price used for values", listOf("instant", "offer"),
                    { if (it == "offer") "Sell Offer" else "Instant Sell" },
                    { if (s.profitSellOffer) "offer" else "instant" }) { s.profitSellOffer = it == "offer" },
            ) },
        )) { emptyList() },
        Category("c_critters", "Critters", "◈", 0xFF5DCAA5.toInt(), "", null, subs = safaripatron.data.Biome.entries.map { b ->
            page("c_critters_${b.name}", b.label) {
                listOf<Item>(
                    Action("Hitbox Editor", "Box size of each ${b.label} critter, for capsules and ESP §eUse the default settings§r unless you know what you're doing.", "Open") {
                        MenuNav.openBoxes(b)
                    },
                    Info("ESP Colors", "Box color of each critter"),
                ) + b.critters.map { c ->
                    ColorPick(c.name, c.rarity.name.lowercase().replaceFirstChar { ch -> ch.uppercase() }, c.espColor and 0xFFFFFF,
                        { s.critterColors[c.name] }) { v ->
                        if (v == null) s.critterColors.remove(c.name) else s.critterColors[c.name] = v; Config.save()
                    }
                }
            }
        }) { emptyList() },
        Category("c_sparkling", "Sparkling", "✦", 0xFFFFB627.toInt(), "", null) {
            listOf(
                choice("Cinematic Hides Held Item", "Hides your hand and held item while it plays. Hide and lock throws also stops right clicks, so nothing is thrown by mistake",
                    listOf("off", "hide", "lock"), { when (it) { "hide" -> "Just hide held item"; "lock" -> "Hide and lock throws"; else -> "Off" } },
                    { s.sparklingCinematicHand }) { s.sparklingCinematicHand = it },
                choice("Panel List", "What the sparklings panels list", listOf("missing", "all"),
                    { if (it == "missing") "Missing only" else "All" },
                    { if (s.sparklingCollectionMissingOnly) "missing" else "all" }) { s.sparklingCollectionMissingOnly = it == "missing" },
                colorPick("Sparkling ESP Color", "Box and title around a sparkling", "sparkling", safaripatron.sparkling.SparklingFinder.GOLD),
                colorPick("Sparkling Waypoint Color", "Where the sparkling was first seen", "sparklingWaypoint", safaripatron.sparkling.SparklingFinder.WAYPOINT),
            )
        },
        Category("c_floor", "Floor Drops", "▣", 0xFFC9A0F0.toInt(), "", null, subs = listOf(
            page("c_floor_settings", "Settings") { listOf<Item>(
                toggle("Needed Resource Priority", "Drops you still need for the run get their priority color", { s.floorResourcePriority }) { s.floorResourcePriority = it },
                toggle("Holograms Through Walls", "Floor drop holograms also show behind walls", { s.floorHologramWalls }) { s.floorHologramWalls = it },
                choice("Floor Drop Display", "How a priority drop is shown above it",
                    listOf("hologram", "name", "both"),
                    { when (it) { "name" -> "Name"; "both" -> "Hologram + Name"; else -> "Hologram" } },
                    { s.floorDropDisplay }) { s.floorDropDisplay = it },
                Stepper("Through-Wall Opacity", "How strong holograms behind a wall are", 1, 20,
                    { "${it * 5}%" }, { s.floorHologramWallOpacity / 5 }) { s.floorHologramWallOpacity = it * 5; Config.save() },
                choice("Finished Priority Display", "What floats above a priority drop once its priority is done",
                    listOf("none", "hologram", "name", "both"),
                    { when (it) { "none" -> "None"; "name" -> "Name"; "both" -> "Hologram + Name"; else -> "Hologram" } },
                    { s.floorDoneDisplay }) { s.floorDoneDisplay = it },
                Info("Priority Settings", ""),
                choice("Bird Food", "When a bird food drop turns green", listOf("allcaught", "always"),
                    { if (it == "always") "Always Priority" else "When all birds are caught" }, { s.floorFoodRule }) { s.floorFoodRule = it },
                choice("Gems", "When a gem drop turns green. Always green after Gemzie", listOf("have", "always"),
                    { if (it == "have") "When you have that color" else "Always Priority" }, { s.floorGemRule }) { s.floorGemRule = it },
                choice("Icebreaker", "When an Icebreaker drop turns green", listOf("one", "always"),
                    { if (it == "always") "Always Priority" else "At 1 Icebreaker" }, { s.floorIceRule }) { s.floorIceRule = it },
                choice("Incense", "When an incense drop turns green. Always green after Doomspiral", listOf("four", "always"),
                    { if (it == "four") "At 4 Incense" else "Always Priority" }, { s.floorIncenseRule }) { s.floorIncenseRule = it },
                choice("Shining Coin", "When a coin drop turns green", listOf("one", "always"),
                    { if (it == "one") "At 1 Coin" else "Always Priority" }, { s.floorCoinRule }) { s.floorCoinRule = it },
            ) },
            page("c_floor_colors", "Colors") {
                fun need(k: safaripatron.resources.DropKind) = dropColor(k.label, "When it's a priority drop", "need_" + k.name,
                    safaripatron.config.Colors.neededDefault(k))
                listOf(
                    Info("Gems", "Priority drops in Cavern"),
                    need(safaripatron.resources.DropKind.LIME), need(safaripatron.resources.DropKind.PURPLE), need(safaripatron.resources.DropKind.ORANGE),
                    Info("Foods", "Priority drops in Forest"),
                    need(safaripatron.resources.DropKind.BERRY), need(safaripatron.resources.DropKind.WORM), need(safaripatron.resources.DropKind.SEEDS),
                    Info("Haunted", "Priority drops in Haunted"),
                    need(safaripatron.resources.DropKind.COIN), need(safaripatron.resources.DropKind.INCENSE),
                    Info("Icy", "Priority drops in Icy"),
                    need(safaripatron.resources.DropKind.ICEBREAKER),
                    Info("Other", "Everything else"),
                    dropColor("Other Floor Drops", "Drops that aren't a priority", "notNeeded", safaripatron.config.Colors.NOT_NEEDED),
                    dropColor("Unknown", "A drop whose contents aren't worked out yet", "unknown", safaripatron.config.Colors.UNKNOWN),
                )
            },
        )) { emptyList() },
        Category("c_helpers", "Helpers", "➶", 0xFF85B7EB.toInt(), "", null) {
            listOf(
                Info("Capsule Helper", "Path, hit and key"),
                colorPick("Capsule Path", "The Capsule Helper's flight path", "capsulePath", safaripatron.capsule.Trajectory.YELLOW),
                colorPick("Capsule Hit", "The path and box when it will hit a critter", "capsuleHit", safaripatron.capsule.Trajectory.GREEN),
                Key("Capsule Helper Key", "Turns the Capsule Helper on or off. Click, then press a key or mouse button, Esc for none",
                    { s.capsuleHelperKey }) { safaripatron.input.Keys.setCapsuleHelper(it) },
                Info("Ticket Reminder", "Before the Safari Manager kicks you"),
                Range("Ticket Reminder Time", "Shows between these seconds after entering, if you still haven't given your ticket. The Safari Manager kicks you at 30",
                    0, 30, 1, { "${it}s" }, { s.ticketReminderAt to s.ticketReminderUntil }, danger = 29) { a, b ->
                    s.ticketReminderAt = a.coerceIn(5, 28); s.ticketReminderUntil = b.coerceIn(s.ticketReminderAt + 1, 29); Config.save()
                },
                Info("Lake Clear", "Icy lake: Tepid, Mantis Shrimp and Nozzlenose"),
                Stepper("Lake Clear Alert Time", "How long Lake Clear! stays on screen", 1, 5,
                    { "${it}s" }, { s.lakeClearSeconds }) { s.lakeClearSeconds = it; Config.save() },
                Info("Wumpa Skip", "Skip without dying"),
                Stepper("Wumpa Masterful Delay", "Time from the first capsule to the Masterful throw", 5, 30,
                    { String.format(java.util.Locale.ROOT, "%.1fs", it / 10.0) },
                    { s.masterfulDelayTenths }) { s.masterfulDelayTenths = it; Config.save() },
                Info("Hideyho", "Inside / Outside Check"),
                choice("Hideyho Display", "Where Inside / Outside is shown", listOf("above", "panel", "both"),
                    { when (it) { "panel" -> "Screen Alert"; "both" -> "Both"; else -> "Above Hideyho" } },
                    { s.hideyhoDisplay }) { s.hideyhoDisplay = it },
                Stepper("Hideyho Alert Time", "How long the screen alert stays, when Hideyho is first seen or moves in or out", 1, 10,
                    { "${it}s" }, { s.hideyhoAlertSeconds }) { s.hideyhoAlertSeconds = it; Config.save() },
                colorPick("Hideyho Inside", "Inside text color", "hideyhoInside", safaripatron.safari.HideyhoGuide.INSIDE),
                colorPick("Hideyho Outside", "Outside text color", "hideyhoOutside", safaripatron.safari.HideyhoGuide.OUTSIDE),
            )
        },
        Category("c_world", "World", "❀", 0xFF8FD16A.toInt(), "", null) {
            listOf(
                choice("Water Opacity", "With clear water on", listOf("0", "30", "60"), { "$it%" },
                    { s.clearWaterOpacity.toString() }) { s.clearWaterOpacity = it.toInt() },
                colorPick("Bee Nests", "Honeybug nests in Forest", "nest", safaripatron.esp.Structures.NEST_COLOR),
                colorPick("Snoozle Walls", "Breakable walls in Cavern", "wall", safaripatron.esp.Structures.WALL_COLOR),
                colorPick("Honeyhives", "Ready honeyhives in Miria's Contest", "honeyhive", safaripatron.contest.Honeyhives.READY_COLOR),
            )
        },
        Category("c_party", "Party", "⚑", 0xFFC9A0F0.toInt(), "", null) {
            listOf(
                Multi("Show on Screen", "Party alerts to show on your screen", listOf(
                    option("Warp check", { s.warpScreen }) { s.warpScreen = it },
                    option("Hotspot", { s.hotspotScreen }) { s.hotspotScreen = it },
                    option("Biome announcements", { s.biomeScreen }) { s.biomeScreen = it },
                )),
                Stepper("Assignment Wait", "If someone doesn't share their hotspot, assign anyway after this time", 1, 60,
                    { "${it}s" }, { s.hotspotAssignWait }) { s.hotspotAssignWait = it; Config.save() },
            )
        },
        Category("c_sounds", "Sounds", "♪", 0xFFFFCC66.toInt(), "", null) {
            listOf<Item>(Info("Sounds", "Click a sound to pick another, ▶ to hear it")) +
                safaripatron.sound.Sounds.Cue.entries.flatMap { cue ->
                    // Achievement Sound: which rarities it plays for, right under it
                    listOfNotNull<Item>(SoundPick(cue, soundDesc(cue)), if (cue == safaripatron.sound.Sounds.Cue.ACHIEVEMENT)
                        choice("Achievement Sound Rarity", "Plays for achievements of this rarity and rarer",
                            listOf("common", "uncommon", "rare", "epic", "legendary", "mythic"),
                            { if (it == "common") "All" else it.replaceFirstChar { c -> c.uppercase() } + "+" },
                            { s.achievementSoundTier }) { s.achievementSoundTier = it }
                    else null)
                }
        },
    ) }

    /** Settings sidebar and search. */
    val categories: List<Category> = all

    private fun dropColor(name: String, desc: String, key: String, default: Int) =
        ColorPick(name, desc, default and 0xFFFFFF, { Config.s.dropColors[key] }) { v ->
            if (v == null) Config.s.dropColors.remove(key) else Config.s.dropColors[key] = v; Config.save()
        }

    private fun soundDesc(cue: safaripatron.sound.Sounds.Cue) = when (cue) {
        safaripatron.sound.Sounds.Cue.SPARKLING -> "When a Sparkling critter is spotted"
        safaripatron.sound.Sounds.Cue.CINEMATIC -> "When the cinematic lands on the critter"
        safaripatron.sound.Sounds.Cue.CINEMATIC_ROLL -> "Each name the cinematic rolls through, rising as it slows"
        safaripatron.sound.Sounds.Cue.PREFIRE -> "When Doomspiral can be hit and when to throw the Wumpa Masterful"
        safaripatron.sound.Sounds.Cue.ENTRY_COOLDOWN -> "When the 30 second entry cooldown is over"
        safaripatron.sound.Sounds.Cue.BIOME_DONE -> "When a biome is done"
        safaripatron.sound.Sounds.Cue.CONTEST -> "Miria's Contest time warnings"
        safaripatron.sound.Sounds.Cue.ACHIEVEMENT -> "When you unlock an achievement"
        safaripatron.sound.Sounds.Cue.HIDEYHO -> "When the Hideyho screen alert pops up"
        safaripatron.sound.Sounds.Cue.TICKET -> "When Give your ticket! pops up"
        safaripatron.sound.Sounds.Cue.LAKE -> "When Lake Clear! pops up"
    }

    fun byId(id: String?) = (all + customize + customize.flatMap { it.subs }).firstOrNull { it.id == id } ?: all.first()

    /** Main menu cards (Panels is reached through its own card). */
    val cardIds = listOf("sparkling", "esp", "party", "capsule", "contest", "profit")
}
