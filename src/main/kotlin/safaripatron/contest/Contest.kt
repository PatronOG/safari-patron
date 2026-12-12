package safaripatron.contest

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import safaripatron.config.Config
import safaripatron.party.Party
import safaripatron.safari.Sidebar
import kotlin.math.round

/**
 * Miria's Contest tracker: timer, bracket and score from the sidebar, ticket and start announcements,
 * 5/3/1 minute warnings. Ported from SafariContest by JohnCEO and JohnKuudra (CC0-1.0).
 *
 * The sidebar synchronizes the 20-minute cycle, including the 30-second break.
 */
object Contest {
    private var clock = ContestClock()
    private const val STALE_GUARD_SECONDS = 10
    /** The start message can still go out this long after the contest starts (e.g. once you join a party). */
    private const val START_GRACE_SECONDS = 60

    private val TIER_ROW = Regex("""^\s*([A-Za-z]+)\s+with\s+(\S+)""")
    private val CONTEST_WORD = Regex("\\bcontest\\b", RegexOption.IGNORE_CASE)

    val EARNED_TIERS = setOf("UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE", "SPECIAL")
    private val FIRST_CLASS_TIERS = setOf("LEGENDARY", "MYTHIC", "DIVINE", "SPECIAL")

    val TICKET_CHOICES = listOf("Ticket earned!", "r", "other")
    val START_CHOICES = listOf("New Miria's Contest started.", "!dt contest", "other")

    private var tickCounter = 0
    private var windowKey = -1L
    private val secondsIntoWindow get() = clock.elapsed
    private var complete = false
    private var completedWindow = -1L
    private var points = -1
    private var tier = ""
    private var selectedFirstClass = false
    private var previousWindow: Long? = null
    private var lowerScoreSamples = 0
    private var scope: String? = null
    private val warnedMinutes = linkedSetOf<Int>()
    /** Contest whose start message is waiting to be sent, -1 = none. */
    private var startPending = -1L
    private var startWhyLogged = ""
    private val log = org.slf4j.LoggerFactory.getLogger("safari-patron/contest")

    /** Progress belongs to one player; it's kept when switching back within the same contest. */
    private data class Progress(val window: Long, val complete: Boolean, val completedWindow: Long,
        val points: Int, val tier: String, val warnings: Set<Int>)
    private val retained = HashMap<String, Progress>()

    private val s get() = Config.s

    fun selectScope(owner: String?) {
        if (scope == owner) return
        val current = clock.window
        lowerScoreSamples = 0
        scope?.takeIf { windowKey == current }?.let {
            retained[it] = Progress(windowKey, complete, completedWindow, points, tier, warnedMinutes.toSet())
        }
        retained.entries.removeIf { it.value.window != current }
        scope = owner
        complete = false; completedWindow = -1L; windowKey = -1L; points = -1; tier = ""; warnedMinutes.clear()
        owner?.let(retained::get)?.let { saved ->
            windowKey = saved.window; complete = saved.complete; completedWindow = saved.completedWindow
            points = saved.points; tier = saved.tier; warnedMinutes.addAll(saved.warnings)
        }
    }

    fun tick(client: Minecraft, sidebar: List<String>) {
        val player = client.player ?: return
        if (client.level == null) return
        val wasGap = betweenContests()
        clock.update(System.currentTimeMillis(), ContestClock.read(sidebar))
        if (++tickCounter < 10 && windowKey == clock.window && wasGap == betweenContests()) return
        tickCounter = 0

        selectScope(player.uuid.toString())
        if (windowKey != clock.window || betweenContests()) {
            windowKey = clock.window
            complete = false; completedWindow = -1L; warnedMinutes.clear(); points = -1; tier = ""
            lowerScoreSamples = 0
        }
        if (selectedFirstClass != s.contestFirstClass) {
            selectedFirstClass = s.contestFirstClass
            complete = false; completedWindow = -1L; warnedMinutes.clear()
        }
        if (!s.contest) { previousWindow = windowKey; return }

        val skyblock = inSkyblock(client)
        val key = player.uuid.toString()

        // Start message: a new contest seen starting while online waits up to 60 s for a confirmed party
        // (like the ticket message), so joining a party right after the start still sends it.
        val before = previousWindow
        previousWindow = windowKey
        if (before != null && before != windowKey && secondsIntoWindow < START_GRACE_SECONDS) {
            startPending = windowKey
            startWhyLogged = ""
        }
        if (startPending >= 0) announceStart(key, skyblock)

        if (skyblock && !betweenContests()) {
            readSidebar(sidebar)
            announceTicket(key)
            maybeWarn(client)
        }
    }

    fun secondsToEnd() = clock.remaining
    fun secondsToNextStart() = clock.nextStart
    fun betweenContests() = secondsToEnd() == 0
    fun currentTier() = tier
    fun currentPoints() = points
    fun isComplete() = selectedFirstClass == s.contestFirstClass && complete &&
        completedWindow == windowKey

    fun format(seconds: Int) = String.format("%d:%02d", seconds / 60, seconds % 60)

    fun earned(tier: String, firstClass: Boolean, points: Int) =
        if (firstClass) tier.uppercase() in FIRST_CLASS_TIERS || points >= 5000 else tier.uppercase() in EARNED_TIERS

    fun inSkyblock(client: Minecraft) = Sidebar.title(client).uppercase().contains("SKYBLOCK")

    /** The two rows right under "Miria's Contest" in the sidebar. */
    private fun miriaLines(lines: List<String>): List<String> {
        val header = lines.indexOfFirst(ContestClock.header::containsMatchIn)
        return if (header < 0) emptyList() else lines.drop(header + 1).take(2).takeWhile { !CONTEST_WORD.containsMatchIn(it) }
    }

    private fun readSidebar(sidebar: List<String>) {
        val match = miriaLines(sidebar).firstNotNullOfOrNull { line ->
            TIER_ROW.find(line)?.takeIf { it.groupValues[1].uppercase().let { t -> t == "COMMON" || t in EARNED_TIERS } }
        } ?: return
        val observedPoints = parsePoints(match.groupValues[2])
        if (observedPoints < 0) return
        if (observedPoints < points) {
            val tiers = listOf("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE", "SPECIAL")
            val bracketDropped = tiers.indexOf(match.groupValues[1].uppercase()) < tiers.indexOf(tier.uppercase())
            val earlyContest = secondsIntoWindow < 3 * 60
            if (!bracketDropped && !earlyContest) { lowerScoreSamples = 0; return }
            if (++lowerScoreSamples < 2) return
            complete = false; completedWindow = -1L; warnedMinutes.clear(); points = -1; tier = ""
        }
        lowerScoreSamples = 0
        tier = match.groupValues[1]; points = observedPoints
        if (!complete && secondsIntoWindow >= STALE_GUARD_SECONDS && earned(tier, selectedFirstClass, points)) {
            complete = true
            completedWindow = windowKey
        }
    }

    private fun announceTicket(player: String) {
        if (!s.contestTicketAnnounce || !complete || completedWindow != windowKey || betweenContests()) return
        if (secondsIntoWindow < STALE_GUARD_SECONDS) return
        val key = "$player.${if (selectedFirstClass) 1 else 0}"
        if (s.contestTicketSent[key] == windowKey) return
        // Ticket messages wait for a confirmed party
        if (!Party.known || !Party.inParty) return
        Party.chat(ticketMessage())
        s.contestTicketSent[key] = windowKey
        prune(s.contestTicketSent); Config.save()
    }

    private fun announceStart(player: String, skyblock: Boolean) {
        fun skip(why: String) {
            if (why != startWhyLogged) { log.info("Contest start message not sent yet: {}", why); startWhyLogged = why }
        }
        if (startPending != windowKey || secondsIntoWindow >= START_GRACE_SECONDS) {
            if (startPending == windowKey) log.info("Contest start message dropped: no party in the first {} s", START_GRACE_SECONDS)
            startPending = -1L; return
        }
        if (!s.contestStartAnnounce || s.contestStartSent[player] == windowKey) { startPending = -1L; return }
        if (!skyblock) return skip("not in SkyBlock")
        if (!Party.known) { Party.request(); return skip("party unknown, asking Hypixel") }
        if (!Party.inParty) return skip("not in a party")
        Party.chat(startMessage())
        s.contestStartSent[player] = windowKey
        prune(s.contestStartSent); Config.save()
        startPending = -1L
        log.info("Contest start message sent {} s after the start", secondsIntoWindow)
    }

    private fun prune(map: MutableMap<String, Long>) {
        val window = windowKey
        map.entries.removeIf { it.value < window - 2 }
    }

    private fun maybeWarn(client: Minecraft) {
        if (complete || !s.contestWarn || betweenContests()) return
        val minutes = listOfNotNull(5.takeIf { s.contestWarn5 }, 3.takeIf { s.contestWarn3 }, 1.takeIf { s.contestWarn1 })
        val remaining = secondsToEnd()
        val due = minutes.filter { remaining <= it * 60 && it !in warnedMinutes }
        if (due.isEmpty()) return
        warnedMinutes.addAll(due)
        if (s.contestWarnTitleMode != "off") {
            val hud = client.gui.hud
            hud.setTimes(5, 60, 15)
            hud.setTitle(Component.literal("§c§l" + warningTitle()))
            hud.setSubtitle(Component.literal(
                "§e${format(remaining)} left to reach ${if (selectedFirstClass) "Legendary" else "Uncommon"}"))
        }
        safaripatron.sound.Sounds.play(safaripatron.sound.Sounds.Cue.CONTEST)
    }

    /** Custom text with a blank or unusable entry falls back to INCOMPLETE!. */
    fun warningTitle(): String =
        if (s.contestWarnTitleMode != "custom") "INCOMPLETE!"
        else s.contestWarnTitleCustom.filter { !it.isISOControl() && it != '§' }.trim().take(40).ifBlank { "INCOMPLETE!" }

    fun ticketMessage() = resolve(s.contestTicketChoice, s.contestTicketCustom, TICKET_CHOICES, "Ticket earned!")
    fun startMessage() = resolve(s.contestStartChoice, s.contestStartCustom, START_CHOICES, "New Miria's Contest started.")

    /** "other" uses the custom text; blank custom text falls back to the default. */
    private fun resolve(choice: String, custom: String, choices: List<String>, default: String): String {
        val raw = if (choice == "other") custom else choice.takeIf { it in choices } ?: default
        return raw.filter { !it.isISOControl() && it != '§' }.trim().take(240).ifBlank { default }
    }

    private fun parsePoints(token: String): Int {
        var text = token.trim().lowercase().replace(",", "")
        val scale = when {
            text.endsWith("k") -> { text = text.dropLast(1); 1000.0 }
            text.endsWith("m") -> { text = text.dropLast(1); 1_000_000.0 }
            else -> 1.0
        }
        return text.toDoubleOrNull()?.let { round(it * scale).toInt() } ?: -1
    }

    fun reset() {
        selectScope(null)
        previousWindow = null
        clock = ContestClock()
        lowerScoreSamples = 0
    }
}
