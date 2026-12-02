package safaripatron.sparkling

import safaripatron.config.Config
import safaripatron.data.Critters
import safaripatron.history.History
import safaripatron.party.Party

/**
 * How many sparklings of each critter you have (yours and your party's: both register in your Sparkling Critterdex).
 *
 * Run History counts each one it has. A critter registered in your Critterdex with none in Run History was caught
 * before Run History kept it: that counts as one, kept in [Config.sparklingBaseline], and every later catch comes
 * on top of it (registered with no history + one caught now = #2).
 */
object SparklingCount {
    private fun name(critter: String) = Critters.named(critter)?.name ?: critter

    /** Run History's sparklings of [critter], plus the one from before Run History if it has it. */
    fun found(critter: String): Int {
        val n = name(critter)
        return History.sparklingCount(n) + if (n in Config.s.sparklingBaseline) 1 else 0
    }

    /**
     * Registered critters with nothing in Run History count as caught once before it; critters no longer registered
     * (the Critterdex shows "?" or you reset them) lose that. After Run History loads and after a Critterdex sync.
     */
    fun refresh() {
        val s = Config.s
        var changed = s.sparklingBaseline.retainAll(s.sparklingCollection)
        for (c in s.sparklingCollection) if (History.sparklingCount(c) == 0 && s.sparklingBaseline.add(name(c))) changed = true
        if (changed) Config.save()
    }

    /**
     * A sparkling was caught by you or your party ([History] already has it in the run being built).
     * [registeredBefore]: the critter was in your collection before this catch.
     */
    fun onCaught(critter: String, registeredBefore: Boolean) {
        val n = name(critter)
        val s = Config.s
        val historyBefore = (History.sparklingCount(n) - 1).coerceAtLeast(0)
        // Registered with nothing in Run History: caught once before it
        if (registeredBefore && historyBefore == 0 && s.sparklingBaseline.add(n)) Config.save()
        val before = historyBefore + if (n in s.sparklingBaseline) 1 else 0
        if (!s.sparklingCaughtMessage) return
        Party.chat(if (before == 0) "[✦SP✦] Sparkling $n Caught! Unique!" else "[✦SP✦] Sparkling $n Caught! #${before + 1}")
    }
}
