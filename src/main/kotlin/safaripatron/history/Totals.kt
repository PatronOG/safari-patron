package safaripatron.history

import safaripatron.data.Biome
import safaripatron.data.Critters
import java.time.Instant
import java.time.ZoneId

/** Time and clears of one biome (or "all" for Everything) over many runs. */
class BiomeTotals(var sumMs: Long = 0L, var timed: Int = 0, var best: Long = 0L, var cleared: Int = 0) {
    val average get() = if (timed > 0) sumMs / timed else 0L
}

class PlayerTotals(var name: String = "", var runs: Int = 0, var sparklings: Int = 0)

class DayTotals(var runs: Int = 0, var lastId: Int = 0)

/**
 * Everything the Stats tab and the History cards show, added up run by run.
 * The all-time totals are kept in history/index.json, so the old runs never have to be loaded to show them.
 */
class Totals {
    var runs = 0
    var timed = 0
    var sumMs = 0L
    /** Instant Sell / Sell Offer value of all runs. */
    var sumValue = 0.0
    var sumOffer = 0.0
    var sumMine = 0L

    var fastestId = 0
    var fastestMs = 0L
    var richestId = 0
    var richestValue = 0.0
    var richestOfferId = 0
    var richestOffer = 0.0
    var sparklyId = 0
    var sparklyCount = 0
    var sparklyYours = 0

    var sparklings = 0
    var yourSparklings = 0
    /** Biome name -> sparklings caught there. */
    var sparklingBiomes: MutableMap<String, Int> = LinkedHashMap()
    /** Critter -> sparklings of it caught in your runs (you or your party), and the run of the last one (Critterdex). */
    var critterSparklings: MutableMap<String, Int> = LinkedHashMap()
    var critterLastSparkling: MutableMap<String, Int> = LinkedHashMap()
    /** Critter -> your captures and your loot shares of it (runs from 5.1 on). */
    var critterCaptures: MutableMap<String, Int> = LinkedHashMap()
    var critterLootShares: MutableMap<String, Int> = LinkedHashMap()
    /** Critter -> its shards in the runs' items (catches, loot shares, sparklings, floor drops), and the runs with items. */
    var critterShards: MutableMap<String, Long> = LinkedHashMap()
    var itemRuns = 0
    /** Runs since the last sparkling, and the longest such streak. */
    var dry = 0
    var longestDry = 0

    /** FOREST, CAVERN, ICY, HAUNTED and "all". */
    var biomes: MutableMap<String, BiomeTotals> = LinkedHashMap()
    /** Local day (epoch day) -> runs that day. */
    var days: MutableMap<String, DayTotals> = LinkedHashMap()
    /** Lower-case name -> runs together and their sparklings (never you). */
    var players: MutableMap<String, PlayerTotals> = LinkedHashMap()

    /** Gson leaves fields missing from an old file null. */
    @Suppress("SENSELESS_COMPARISON")
    fun fixNulls(): Totals {
        if (sparklingBiomes == null) sparklingBiomes = LinkedHashMap()
        if (biomes == null) biomes = LinkedHashMap()
        if (days == null) days = LinkedHashMap()
        if (players == null) players = LinkedHashMap()
        if (critterSparklings == null) critterSparklings = LinkedHashMap()
        if (critterLastSparkling == null) critterLastSparkling = LinkedHashMap()
        if (critterCaptures == null) critterCaptures = LinkedHashMap()
        if (critterLootShares == null) critterLootShares = LinkedHashMap()
        if (critterShards == null) critterShards = LinkedHashMap()
        return this
    }

    /** Only a run that cleared All but Macaw or Everything can be the fastest. */
    fun fullClear(r: RunRecord) = r.biomeMs.containsKey("allButMacaw") || r.biomeMs.containsKey("all")

    fun add(r: RunRecord) {
        runs++
        sumValue += r.value
        sumOffer += r.offer
        sumMine += r.mine
        if (r.ms > 0) {
            timed++
            sumMs += r.ms
            if (fullClear(r) && (fastestMs <= 0 || r.ms < fastestMs)) { fastestMs = r.ms; fastestId = r.id }
        }
        if (richestId == 0 || r.value > richestValue) { richestValue = r.value; richestId = r.id }
        if (richestOfferId == 0 || r.offer > richestOffer) { richestOffer = r.offer; richestOfferId = r.id }

        // Biomes: time to clear and how often
        val caught = r.players.values.flatten().toHashSet()
        for (b in Biome.entries) {
            val t = biomes.getOrPut(b.name) { BiomeTotals() }
            r.biomeMs[b.name]?.let { ms -> t.sumMs += ms; t.timed++; if (t.best <= 0 || ms < t.best) t.best = ms }
            if (b.name in r.biomeMs || b.critters.all { it.name in caught }) t.cleared++
        }
        val all = biomes.getOrPut("all") { BiomeTotals() }
        r.biomeMs["all"]?.let { ms -> all.sumMs += ms; all.timed++; all.cleared++; if (all.best <= 0 || ms < all.best) all.best = ms }

        // Sparklings
        val yours = r.sparklings.count { it.player.equals(r.self, ignoreCase = true) }
        sparklings += r.sparklings.size
        yourSparklings += yours
        for (s in r.sparklings) Critters.named(s.critter)?.biome?.let { sparklingBiomes.merge(it.name, 1, Int::plus) }
        countCritterSparklings(r)
        countShards(r)
        @Suppress("SENSELESS_COMPARISON")
        if (r.captures != null) for ((c, n) in r.captures) critterCaptures.merge(c, n, Int::plus)
        @Suppress("SENSELESS_COMPARISON")
        if (r.lootShares != null) for ((c, n) in r.lootShares) critterLootShares.merge(c, n, Int::plus)
        if (r.sparklings.isEmpty()) { dry++; longestDry = maxOf(longestDry, dry) } else dry = 0
        if (r.sparklings.isNotEmpty() && r.sparklings.size >= sparklyCount) {
            sparklyCount = r.sparklings.size; sparklyYours = yours; sparklyId = r.id
        }

        // Runs per day
        val day = Instant.ofEpochMilli(r.endedAt).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay().toString()
        val d = days.getOrPut(day) { DayTotals() }
        d.runs++
        d.lastId = r.id

        // Played with
        val here = HashSet<String>()
        for (name in r.players.keys) {
            if (name.equals(r.self, ignoreCase = true)) continue
            val key = name.lowercase()
            if (!here.add(key)) continue
            val p = players.getOrPut(key) { PlayerTotals() }
            p.name = name
            p.runs++
        }
        for (s in r.sparklings) {
            if (s.player.equals(r.self, ignoreCase = true)) continue
            players[s.player.lowercase()]?.let { it.sparklings++ }
        }
    }

    /** The shards of each critter among [r]'s items (the Critterdex's "Shards received" and "Avg shards (per run)"). */
    fun countShards(r: RunRecord) {
        @Suppress("SENSELESS_COMPARISON")
        if (r.items == null || r.items.isEmpty()) return
        itemRuns++
        for ((id, n) in r.items) {
            if (!id.startsWith("SHARD_")) continue
            val c = Critters.all.firstOrNull { safaripatron.profit.Bazaar.shardId(it.name) == id } ?: continue
            critterShards.merge(c.name, n, Long::plus)
        }
    }

    /**
     * The sparklings of each critter in [r], yours and your party's (both register in your Sparkling Critterdex):
     * the Critterdex's "Sparklings found" and "Last sparkling".
     */
    fun countCritterSparklings(r: RunRecord) {
        for (s in r.sparklings) {
            val name = Critters.named(s.critter)?.name ?: continue
            critterSparklings.merge(name, 1, Int::plus)
            critterLastSparkling[name] = maxOf(critterLastSparkling[name] ?: 0, r.id)
        }
    }

    /** A run's values were worked out again (a price was missing, or an older run got its second value). */
    fun valueChanged(r: RunRecord, oldValue: Double, oldOffer: Double) {
        sumValue += r.value - oldValue
        sumOffer += r.offer - oldOffer
        if (r.value > richestValue) { richestValue = r.value; richestId = r.id }
        if (r.offer > richestOffer) { richestOffer = r.offer; richestOfferId = r.id }
    }

    /** Total and best run at Sell Offer ([offer]) or Instant Sell prices. */
    fun sumOf(offer: Boolean) = if (offer) sumOffer else sumValue
    fun richest(offer: Boolean) = if (offer) richestOfferId to richestOffer else richestId to richestValue
    fun averageValue(offer: Boolean) = if (runs > 0) sumOf(offer) / runs else Double.NaN

    fun biome(key: String): BiomeTotals = biomes[key] ?: BiomeTotals()

    val averageMs get() = if (timed > 0) sumMs.toDouble() / timed else Double.NaN
    val averageMine get() = if (runs > 0) sumMine.toDouble() / runs else Double.NaN
    val clearedPercent get() = if (runs > 0) biome("all").cleared * 100.0 / runs else Double.NaN

    companion object {
        /** Totals of the given runs (oldest first). */
        fun of(runs: List<RunRecord>): Totals = Totals().also { t -> runs.forEach { t.add(it) } }
    }
}
