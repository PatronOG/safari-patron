package safaripatron.config

import com.google.gson.GsonBuilder

/**
 * On-screen placement of a HUD element: top-left corner as a fraction of the screen (0..1) and a scale.
 * x < 0 means "centered horizontally".
 */
class PanelPos(var x: Float = 0f, var y: Float = 0f, var scale: Float = 1f) {
    fun copy() = PanelPos(x, y, scale)
    fun set(o: PanelPos) { x = o.x; y = o.y; scale = o.scale }
}

/** Settings saved to config/safari-patron/settings.json. */
/** Profit tracker data: items, not coins, so values follow the Bazaar. */
class ProfitData {
    var sessionStart = 0L
    var lastActive = 0L
    var sessionRuns = 0
    /** Summed length of the session's finished runs (for the average run time). */
    var sessionRunMs = 0L
    /** Runs whose length is known (the average divides by this, not by every run). */
    var sessionTimedRuns = 0
    /** Time actually spent in the Safari this session (pauses after 1 minute away). */
    var sessionActiveMs = 0L
    var sessionItems: MutableMap<String, Long> = LinkedHashMap()
    var totalRuns = 0
    var totalItems: MutableMap<String, Long> = LinkedHashMap()
    /** The last session that had something in it, for /sp sessionprofit after a reset. */
    var prevSessionItems: MutableMap<String, Long> = LinkedHashMap()
    var prevSessionMs = 0L
    var prevSessionRuns = 0
}

/** Fastest completion time of a biome (or everything) and who finished it. */
/** A personal best; for Everything / Everything except Macaw also the party of that run. */
class BestTime(var ms: Long = 0L, var by: String = "", var party: MutableList<PartyMember>? = null)

/** A player of a PB run and the biome of their first catch in it (null = unknown). */
class PartyMember(var name: String = "", var biome: String? = null)

class Settings {
    // Capsule
    var capsuleTrajectory = true
    /** Key that turns the Capsule Helper on or off, as the game names it ("key.keyboard.r", "key.mouse.4"); "" = none. */
    var capsuleHelperKey = ""
    /** Show the bundled creature sprite next to each name in the biome and collection lists. */
    var critterListIcons = true
    /** Allow Masterful throws only when the capsule prediction hits one of the five selected species. */
    var masterfulTargetFilter = false
    /** Not shown in the menu; per-critter values will replace it in a later update. */
    var hitMargin = 0.1

    // Sparkling
    var sparklingFinder = true
    /** Full-screen scene when the finder spots a sparkling; the HUD steps aside while it plays. */
    var sparklingCinematic = true
    /**
     * Your hand while the cinematic plays: "off" = shown, "hide" = hidden but clicks and throws still work,
     * "lock" = hidden and right clicks do nothing, so nothing gets thrown by mistake.
     */
    var sparklingCinematicHand = "off"
    var sparklingSound = true
    var sparklingAutoShare = false
    /** Sparkling collection panel: which critters' sparkling form has been caught (by you or your party), all time. */
    var sparklingCollectionHud = true
    /** true = list only the ones still missing (shorter panel). */
    var sparklingCollectionMissingOnly = false
    /** All 37 in four columns, only in the middle area between the biomes. */
    var sparklingTotalHud = true
    var sparklingCollection: MutableSet<String> = linkedSetOf()
    /** Registered critters with no sparkling in Run History: caught once before it (see SparklingCount). */
    var sparklingBaseline: MutableSet<String> = linkedSetOf()
    /** "[✦SP✦] Sparkling X Caught! Unique!" / "#3" in party chat when you or your party catch one. */
    var sparklingCaughtMessage = true

    // ESP
    var esp = true
    var floorDrops = true
    var floorDropContents = true
    var floorResourcePriority = true
    /** When a needed floor drop turns from purple to green; see resources/NeedRules. */
    var floorGemRule = "have"
    var floorFoodRule = "always"
    var floorIncenseRule = "four"
    var floorCoinRule = "one"
    var floorIceRule = "always"
    /** What floats above a priority drop once its priority is done: "none" (box only), "hologram", "name" or "both". */
    var floorDoneDisplay = "none"
    var incenseCandleTarget = true
    /** Off by default: it attacks for you while the button is held. */
    var rockmiteHoldClick = false
    var beeNests = true
    var snoozleWalls = true

    // Party
    // Party chat
    var warpCheck = true
    var ticketEntryGuard = false
    var hotspotAnnounce = true
    /** Hotspot assignment: post where each party member goes (only the one leading the party turns it on). */
    var hotspotAssign = false
    /** Seconds to wait for everyone's hotspot before assigning anyway (1..60). */
    var hotspotAssignWait = 5
    /** Hotspot clashes lost (lower-case name): the most goes first next time. */
    var hotspotDebt: MutableMap<String, Int> = HashMap()
    var biomeAnnouncements = true

    // Show on screen (works even when the party message is off)
    var warpScreen = true
    var hotspotScreen = false
    var biomeScreen = false

    // Miria's Contest
    var contest = true
    var contestHud = true
    /** false = Basic ticket (Uncommon), true = First-Class ticket (Legendary / 5,000 points). */
    var contestFirstClass = false
    var contestStartAnnounce = true
    var contestStartChoice = "New Miria's Contest started."
    var contestStartCustom = ""
    var contestTicketAnnounce = true
    var contestTicketChoice = "Ticket earned!"
    var contestTicketCustom = ""
    var contestWarn = true
    /** Old on/off switch of the warning title; only read once to move it into contestWarnTitleMode. */
    var contestWarnTitle: Boolean? = null
    /** off, incomplete = "INCOMPLETE!", custom = contestWarnTitleCustom. */
    var contestWarnTitleMode = "incomplete"
    var contestWarnTitleCustom = ""
    var contestWarnSound = true
    var contestWarn5 = true
    var contestWarn3 = false
    var contestWarn1 = false
    /** Announced contest windows, so a restart doesn't send twice: key -> window. */
    var contestStartSent: MutableMap<String, Long> = HashMap()
    var contestTicketSent: MutableMap<String, Long> = HashMap()

    // General
    var updateChecker = true

    /** See-through water in the Safari (no fog/overlay, transparent surface). */
    var clearWater = true
    var clearWaterOpacity = 30

    // Profit tracker
    var profitTracker = true
    var profitHud = true
    /** Item-by-item all-time panel, shown in SkyBlock outside the Safari. */
    var totalProfitHud = true
    /** false = Instant Sell price, true = Sell Offer price. */
    var profitSellOffer = true
    var profit = ProfitData()

    // Run stats
    /** "Last Sparkling (X) was N runs, ... ago" when a sparkling is caught. */
    var sparklingInterval = true
    var lastSparklingCritter = ""
    var lastSparklingAt = 0L
    var lastSparklingRun = 0
    /** Counts every Safari run ever started (for the sparkling message). */
    var runCounter = 0
    /** Prefire spots (stand and aim marks) while holding a Masterful Critter Capsule. */
    var prefireSpots = true
    /** Helpers: Wumpa skip spot and Doomspiral spot + timer, each on its own. */
    var wumpaSkip = true
    var doomspiralTimer = true
    /** Old on/off switch of the Cavern Gem Helper; only read once to move it into cavernGemMode. */
    var cavernGemPlacer: Boolean? = null
    /** Cavern Gem Helper: off; select = choose the hotbar gem, the player right-clicks; auto = also place it. */
    var cavernGemMode = "off"
    /** Scrappy food icons from the nearby Hunter, and the food labels that highlight what you carry. */
    var scrappyFoodHints = true
    /** Accept Hideyho's Sure dialogue action after 300 ms. Off by default: it clicks for you. */
    var hideyhoAutoSure = false
    /** Bell when it is time to throw. */
    var prefireSound = true
    /** Wumpa skip: seconds × 10 from the first capsule to the Masterful throw (12 = 1.2 s), 5..30. */
    var masterfulDelayTenths = 12
    /** Achievement toasts: "off", or the lowest rarity shown ("common" = all). */
    var achievementToasts = "common"
    /** Sound for Legendary and rarer achievements. */
    var achievementSound = true
    /** The rarest-first cut for the achievement sound: it plays from this rarity up. */
    var achievementSoundTier = "legendary"
    var achievementPanel = PanelPos(-1f, 0.08f)
    /** "Completed in 2:31 (PB 2:05 by IGN)" after biome announcements. */
    var biomeTimes = true
    var bestTimes: MutableMap<String, BestTime> = HashMap()
    /** 2.2.1: the PBs were set once from Run History (the old timer made some too fast). */
    var pbsFromHistory = false
    /** Once (5.1): PBs Run History has a faster time for (missed with the biome announcements off) were set to it. */
    var pbsFasterFromHistory = false

    // Chat prefix color style (safari, gold, emerald, galaxy, aurora)
    var prefixStyle = "safari"

    // HUD elements
    var runPanel = PanelPos(0.01f, 0.28f)
    var biomePanel = PanelPos(0.01f, 0.60f)
    var sparklingPanel = PanelPos(-1f, 0.12f)
    var warpPanel = PanelPos(-1f, 0.30f)
    var announcePanel = PanelPos(-1f, 0.40f)
    var collectionPanel = PanelPos(0.83f, 0.30f)
    var contestPanel = PanelPos(0.01f, 0.05f)
    var totalPanel = PanelPos(-1f, 0.10f)
    var profitPanel = PanelPos(0.187f, 0.032f)
    var totalProfitPanel = PanelPos(0.167f, 0.262f)
    /** Where the total profit panel shows outside the Safari: "all" or "entrance" (Critter Safari Entrance). */
    var totalProfitWhere = "entrance"
    /** Items the total profit panel shows at once: 5, 10, 15 or 20. */
    var totalProfitRows = 15
    /** Honeyhive waypoints and timers (part of Miria's Contest). */
    var honeyhives = true
    var honeyhivesHideWhenDone = true

    /** Background opacity of every panel, 0..100 percent. */
    var panelOpacity = 55
    /** 30 s countdown after "... entered Critter Safari!", with a sound when it is over. */
    var entryCooldownHud = false
    var entryCooldownSound = true
    var entryCooldownPanel = PanelPos(-1f, 0.20f)
    /** Each biome's time on the run clock as soon as it is done. */
    var biomeSplitsHud = false
    /** Splits also show + / − against the PB from the start of the run. */
    var biomeSplitsCompare = false
    var splitsPanel = PanelPos(0.22f, 0.28f)
    /** A Rockmite mound's head (its profile as JSON), saved the first time one is seen, for the objectives icon. */
    var moundHead: String? = null
    /** Hideyho: "Inside" / "Outside" the house above it. */
    var hideyhoInside = true
    /** Where Inside / Outside shows: "above" Hideyho, a screen "panel", or "both". */
    var hideyhoDisplay = "above"
    var hideyhoPanel = PanelPos(-1f, 0.50f)
    /** "Give your ticket!" from ticketReminderAt to ticketReminderUntil seconds after entering, while no Critter Capsules have arrived. */
    var ticketReminder = true
    var ticketReminderAt = 20
    var ticketReminderUntil = 29
    var ticketPanel = PanelPos(-1f, 0.38f)
    /** Lake Clear!: the Icy lake's three critters are caught (only for the party's Icy player). */
    var lakeClear = true
    /** Our Safari Patron poster over the painting on the Haunted stairs. */
    /** Clear Chat: hidden from chat only; the mod still reads these lines. */
    /** The first-time tour was seen (or skipped); players from before 5.0 never get it on their own. */
    var tutorialSeen = false
    var hideCapsuleMessages = false
    var hideShardMessages = false
    var hideCritterMessages = false
    var hideFloorDropMessages = false
    var hideBiomeMessages = false
    /** Clear Chat messages switched away from their default, "group.message" -> hidden. */
    var chatMessages: MutableMap<String, Boolean> = HashMap()
    var lakeClearSeconds = 2
    var lakePanel = PanelPos(-1f, 0.44f)
    /** One panel for every alert: Hideyho, Ticket Reminder, Lake Clear, warp check and announcements. */
    var alertsPanel = PanelPos(-1f, 0.40f)
    /** How long the Hideyho alert stays on screen, seconds. */
    var hideyhoAlertSeconds = 4
    /** The current biome's objectives, each ticked off when done. */
    var objectivesHud = true
    /** Biomes the Biome Objectives panel is shown in (Biome names). */
    var objectivesBiomes: MutableSet<String> = mutableSetOf("FOREST", "CAVERN", "ICY", "HAUNTED")
    var objectivesPanel = PanelPos(0.83f, 0.30f)
    /** Colors of every menu screen: safari, gold, emerald, galaxy, aurora. */
    var menuTheme = "safari"
    /** The current biome's best shards and how many of each critter are in render right now. */
    var shardPanel = true
    /** Old single switch; only read once to move it into [shardPanelModes]. */
    var shardPanelTop: Boolean? = null
    /** Per biome (FOREST...): "top" = the 5 best like /sp topshards, "none" = nothing, "custom" = [shardPanelCustom]. */
    var shardPanelModes: MutableMap<String, String> = HashMap()
    var shardPanelCustom: MutableSet<String> = linkedSetOf()
    var shardPanelPos = PanelPos(0.83f, 0.62f)
    /** Sound per event (Sounds.Cue id); missing = default. */
    var sounds: MutableMap<String, safaripatron.sound.SoundChoice> = HashMap()
    /** Your own ESP color per critter name (RGB); missing = the default. */
    var critterColors: MutableMap<String, Int> = HashMap()
    /** Your own floor drop colors: "notNeeded" (Other), "unknown", or "need_" + a drop kind (LIME...) for its priority color. */
    var dropColors: MutableMap<String, Int> = HashMap()
    /** Other colors from Customizations: nest, wall, honeyhive, capsulePath, capsuleHit, sparkling, sparklingWaypoint, hideyhoInside, hideyhoOutside. */
    var customColors: MutableMap<String, Int> = HashMap()
    /** What marks a known floor drop: "hologram" (item picture), "name" (item name), "both". */
    var floorDropDisplay = "both"
    /** Floor drop holograms also show through walls, fainter while hidden. */
    var floorHologramWalls = true
    /** How strong a hidden hologram is, 10..100 percent. */
    var floorHologramWallOpacity = 100

    /** 1 = centered panels store their center x (not their left edge). */
    var hudVersion = 0
    /** false on a fresh install: panels are placed at their default spots once the screen size is known. */
    var layoutPlaced = false

    companion object {
        val DEFAULT_RUN = PanelPos(0.01f, 0.28f)
        val DEFAULT_BIOME = PanelPos(0.01f, 0.60f)
        val DEFAULT_SPARKLING = PanelPos(-1f, 0.12f)
        val DEFAULT_WARP = PanelPos(-1f, 0.30f)
        val DEFAULT_ANNOUNCE = PanelPos(-1f, 0.40f)
        val DEFAULT_ACHIEVEMENT = PanelPos(-1f, 0.08f)
        val DEFAULT_COLLECTION = PanelPos(0.83f, 0.30f)
        val DEFAULT_CONTEST = PanelPos(0.01f, 0.05f)
        val DEFAULT_TOTAL = PanelPos(-1f, 0.10f)
        val DEFAULT_PROFIT = PanelPos(0.187f, 0.032f)
        val DEFAULT_TOTAL_PROFIT = PanelPos(0.167f, 0.262f)
        val DEFAULT_ENTRY_COOLDOWN = PanelPos(-1f, 0.20f)
        val DEFAULT_SPLITS = PanelPos(0.22f, 0.28f)
        val DEFAULT_SHARDS = PanelPos(0.83f, 0.62f)
        val DEFAULT_OBJECTIVES = PanelPos(0.83f, 0.30f)
        val DEFAULT_HIDEYHO = PanelPos(-1f, 0.50f)
        val DEFAULT_TICKET = PanelPos(-1f, 0.38f)
        val DEFAULT_LAKE = PanelPos(-1f, 0.44f)
        val DEFAULT_ALERTS = PanelPos(-1f, 0.40f)
    }
}

object Config {
    private val gson = GsonBuilder().setPrettyPrinting().create()

    var s = Settings()
        private set

    fun load() {
        Paths.migrate()
        val raw = Paths.read(Paths.settings)
        s = runCatching { raw?.let { gson.fromJson(it, Settings::class.java) } }.getOrNull() ?: Settings()
        // Files from before 1.1.0 keep the panel spots their owner chose
        if (raw != null && !raw.contains("\"layoutPlaced\"")) s.layoutPlaced = true
        // Settings from before 5.0: not a new player, so no tour unless they ask for it (/sp tutorial)
        if (raw != null && !raw.contains("\"tutorialSeen\"")) s.tutorialSeen = true
        // Older files may lack new fields or have scale 0
        // Gson leaves fields missing from older files as null
        @Suppress("SENSELESS_COMPARISON")
        run {
            if (s.collectionPanel == null) s.collectionPanel = Settings.DEFAULT_COLLECTION.copy()
            if (s.contestPanel == null) s.contestPanel = Settings.DEFAULT_CONTEST.copy()
            if (s.totalPanel == null) s.totalPanel = Settings.DEFAULT_TOTAL.copy()
            if (s.profitPanel == null) s.profitPanel = Settings.DEFAULT_PROFIT.copy()
            if (s.totalProfitPanel == null) s.totalProfitPanel = Settings.DEFAULT_TOTAL_PROFIT.copy()
            if (s.profit == null) s.profit = ProfitData()
            if (s.profit.sessionItems == null) s.profit.sessionItems = LinkedHashMap()
            if (s.profit.totalItems == null) s.profit.totalItems = LinkedHashMap()
            if (s.bestTimes == null) s.bestTimes = HashMap()
            if (s.chatMessages == null) s.chatMessages = HashMap()
            if (s.lastSparklingCritter == null) s.lastSparklingCritter = ""
            if (s.sparklingCollection == null) s.sparklingCollection = linkedSetOf()
            if (s.sparklingBaseline == null) s.sparklingBaseline = linkedSetOf()
            if (s.contestStartSent == null) s.contestStartSent = HashMap()
            if (s.contestTicketSent == null) s.contestTicketSent = HashMap()
            if (s.contestStartChoice == null) s.contestStartChoice = "New Miria's Contest started."
            if (s.contestStartCustom == null) s.contestStartCustom = ""
            if (s.contestTicketChoice == null || s.contestTicketChoice == "Ticket earned.") s.contestTicketChoice = "Ticket earned!"
            if (s.contestTicketCustom == null) s.contestTicketCustom = ""
            if (s.totalProfitWhere == null) s.totalProfitWhere = "entrance"
            if (s.totalProfitRows !in listOf(5, 10, 15, 20)) s.totalProfitRows = 15
            if (s.achievementToasts == null) s.achievementToasts = "common"
            if (s.achievementPanel == null) s.achievementPanel = PanelPos(-1f, 0.08f)
            if (s.entryCooldownPanel == null) s.entryCooldownPanel = Settings.DEFAULT_ENTRY_COOLDOWN.copy()
            if (s.splitsPanel == null) s.splitsPanel = Settings.DEFAULT_SPLITS.copy()
            s.panelOpacity = s.panelOpacity.coerceIn(0, 100)
            if (s.shardPanelPos == null) s.shardPanelPos = Settings.DEFAULT_SHARDS.copy()
            if (s.objectivesPanel == null) s.objectivesPanel = Settings.DEFAULT_OBJECTIVES.copy()
            if (s.hideyhoPanel == null) s.hideyhoPanel = Settings.DEFAULT_HIDEYHO.copy()
            if (s.ticketPanel == null) s.ticketPanel = Settings.DEFAULT_TICKET.copy()
            if (s.lakePanel == null) s.lakePanel = Settings.DEFAULT_LAKE.copy()
            if (s.alertsPanel == null) s.alertsPanel = Settings.DEFAULT_ALERTS.copy()
            if (s.objectivesBiomes == null) s.objectivesBiomes = mutableSetOf("FOREST", "CAVERN", "ICY", "HAUNTED")
            s.lakeClearSeconds = s.lakeClearSeconds.coerceIn(1, 5)
            s.ticketReminderAt = s.ticketReminderAt.coerceIn(5, 28)
            s.ticketReminderUntil = s.ticketReminderUntil.coerceIn(s.ticketReminderAt + 1, 29)
            if (s.hideyhoDisplay !in listOf("above", "panel", "both")) s.hideyhoDisplay = "above"
            if (s.floorDoneDisplay !in listOf("none", "hologram", "name", "both")) s.floorDoneDisplay = "none"
            if (s.shardPanelCustom == null) s.shardPanelCustom = linkedSetOf()
            if (s.menuTheme == null) s.menuTheme = "safari"
            // Sunset was replaced by Galaxy
            if (s.menuTheme == "sunset") s.menuTheme = "galaxy"
            if (s.prefixStyle == "sunset") s.prefixStyle = "galaxy"
            s.floorHologramWallOpacity = s.floorHologramWallOpacity.coerceIn(5, 100)
            if (s.shardPanelModes == null) s.shardPanelModes = HashMap()
            if (s.sounds == null) s.sounds = HashMap()
            // The sound on/off switches are gone: a sound that was off becomes "Off" in its sound picker
            fun soundOff(was: Boolean, id: String) {
                if (!was) s.sounds.getOrPut(id) { safaripatron.sound.SoundChoice() }.sound = "off"
            }
            soundOff(s.sparklingSound, "sparkling"); s.sparklingSound = true
            soundOff(s.prefireSound, "prefire"); s.prefireSound = true
            soundOff(s.entryCooldownSound, "entryCooldown"); s.entryCooldownSound = true
            soundOff(s.contestWarnSound, "contest"); s.contestWarnSound = true
            soundOff(s.achievementSound, "achievement"); s.achievementSound = true
            if (s.achievementSoundTier !in listOf("common", "uncommon", "rare", "epic", "legendary", "mythic")) s.achievementSoundTier = "legendary"
            if (s.critterColors == null) s.critterColors = HashMap()
            if (s.dropColors == null) s.dropColors = HashMap()
            if (s.customColors == null) s.customColors = HashMap()
            if (s.floorDropDisplay !in setOf("hologram", "name", "both")) s.floorDropDisplay = "both"
            // The single Top Shards switch became a choice per biome
            if (s.shardPanelTop == false) for (b in safaripatron.data.Biome.entries)
                if (b.critters.any { it.name in s.shardPanelCustom }) s.shardPanelModes[b.name] = "custom"
            s.shardPanelTop = null
            // The Cavern Gem Helper switch and its action are now one setting
            if (s.cavernGemPlacer == false) s.cavernGemMode = "off"
            s.cavernGemPlacer = null
            if (s.cavernGemMode !in setOf("off", "select", "auto")) s.cavernGemMode = "off"
            if (s.sparklingCinematicHand !in setOf("off", "hide", "lock")) s.sparklingCinematicHand = "off"
            if (s.contestWarnTitle == false) s.contestWarnTitleMode = "off"
            s.contestWarnTitle = null
            if (s.contestWarnTitleMode !in setOf("off", "incomplete", "custom")) s.contestWarnTitleMode = "incomplete"
            if (s.contestWarnTitleCustom == null) s.contestWarnTitleCustom = ""
            if (s.floorGemRule !in setOf("have", "always")) s.floorGemRule = "have"
            if (s.floorFoodRule !in setOf("always", "allcaught")) s.floorFoodRule = "always"
            if (s.floorIncenseRule !in setOf("four", "always")) s.floorIncenseRule = "four"
            if (s.floorCoinRule !in setOf("one", "always")) s.floorCoinRule = "one"
            if (s.floorIceRule !in setOf("always", "one")) s.floorIceRule = "always"
            // "Prefire spots" was split into Wumpa Skip Helper and Doomspiral Timer
            if (!s.prefireSpots) { s.wumpaSkip = false; s.doomspiralTimer = false; s.prefireSpots = true }
        }
        for (p in listOf(s.runPanel, s.biomePanel, s.sparklingPanel, s.warpPanel, s.announcePanel, s.collectionPanel, s.contestPanel, s.totalPanel, s.profitPanel, s.totalProfitPanel, s.achievementPanel, s.entryCooldownPanel, s.splitsPanel, s.shardPanelPos, s.objectivesPanel, s.hideyhoPanel, s.ticketPanel, s.lakePanel, s.alertsPanel)) {
            if (p.scale !in 0.5f..2f) p.scale = 1f
        }
        // 1.0.1: the sparkling panel is now anchored by its center; a moved one goes back to default once
        if (s.hudVersion < 1) {
            if (s.sparklingPanel.x >= 0f) s.sparklingPanel.set(Settings.DEFAULT_SPARKLING)
            s.hudVersion = 1
        }
        save()
    }

    fun save() {
        Paths.write(Paths.settings, gson.toJson(s))
    }
}
