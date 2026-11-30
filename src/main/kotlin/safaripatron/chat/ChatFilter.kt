package safaripatron.chat

import safaripatron.config.Config
import safaripatron.safari.ChatParser

/**
 * Clear Chat: hides chosen Safari spam from chat. Only what is drawn: the mod still reads every hidden line
 * (SafariPatron sends them to the same handlers through GAME_CANCELED), so profit, objectives, floor drops,
 * history and achievements keep counting.
 */
object ChatFilter {
    private val capsule = listOf(
        Regex("""^You threw a (Masterful )?Critter Capsule at the .+!$"""),
        Regex("""^The .+ escaped your Critter Capsule!$"""),
    )
    private val shards = listOf(
        Regex("""^CAPTURE! You caught .+"""),
        Regex("""^LOOT SHARE! You received .+"""),
    )
    private val critter = listOf(
        Regex("""^The Doomspiral is enraged and can't be caught right now!$"""),
        Regex("""^Small cracks begin to form in the mound\.\.\.$"""),
        Regex("""^The cracks seem to be getting larger, keep hitting it!$"""),
        Regex("""^Chunks of the mound begin falling away\.\.\.$"""),
        Regex("""^The mound is about to fall to pieces! Keep going!$"""),
        Regex("""^The mound falls apart, but nothing is inside\.\.\.$"""),
        Regex("""^You ran headfirst into the wall\. Some more cracks appeared in it\.\.\.$"""),
        Regex("""^Keep running into the wall! More cracks are forming!$"""),
        Regex("""^You destroyed the wall! Maybe something was hiding behind it\.\.\.$"""),
        Regex("""^The Shyworm (surfaced nearby! Don't let it see you!|fled because it was startled!|hid back into the ground\.)$"""),
        Regex("""^The Chuckwalla (dodged your critter capsule and started running away!|is cornered! Catch it!)$"""),
    )
    private val floorDrops = listOf(
        Regex("""^FLOOR DROP! .+"""),
    )
    private val biome = listOf(
        Regex("""^Something stirs in the Haunted Biome\.\.\.$"""),
        Regex("""^The darkness in the Haunted Biome fades away\.\.\.$"""),
        Regex("""^You hear the sound of massive footsteps echoing through the Icy Biome\.\.\..*"""),
        Regex("""^The Wumpa has awoken\.$"""),
        Regex("""^The cave is collapsing\.\.\.$"""),
        Regex("""^The cave opens up again\.\.\.$"""),
        Regex("""^A rumbling sound can be heard, and the door at the back of the chamber opens\.\.\.$"""),
        Regex("""^BRRR! .+"""),
    )

    /** True when this chat line should not be shown. */
    fun hides(raw: String): Boolean {
        val s = Config.s
        if (!s.hideCapsuleMessages && !s.hideShardMessages && !s.hideCritterMessages &&
            !s.hideFloorDropMessages && !s.hideBiomeMessages) return false
        val line = ChatParser.clean(raw)
        // A sparkling catch is never hidden
        if (line.contains("SPARKLING", ignoreCase = true)) return false
        fun any(list: List<Regex>) = list.any { it.matches(line) }
        return (s.hideCapsuleMessages && any(capsule)) ||
            (s.hideShardMessages && any(shards)) ||
            (s.hideCritterMessages && any(critter)) ||
            (s.hideFloorDropMessages && any(floorDrops)) ||
            (s.hideBiomeMessages && any(biome))
    }
}
