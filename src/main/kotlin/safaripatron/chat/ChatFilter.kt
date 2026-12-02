package safaripatron.chat

import safaripatron.config.Config
import safaripatron.safari.ChatParser

/**
 * Clear Chat: hides chosen Safari spam from chat. Only what is drawn: the mod still reads every hidden line
 * (SafariPatron sends them to the same handlers through GAME_CANCELED), so profit, objectives, floor drops,
 * history and achievements keep counting.
 *
 * Each group has its own switch; inside it every message can be turned off on its own ([Config] chatMessages keeps
 * each message switched away from its default).
 */
object ChatFilter {
    /** One switch. [regex] null = a small heading inside the group, not a message. */
    class Msg(val id: String, val label: String, val regex: Regex?, val hideByDefault: Boolean = true)
    class Group(val id: String, val title: String, val on: () -> Boolean, val set: (Boolean) -> Unit, val messages: List<Msg>)

    private fun m(id: String, label: String, pattern: String, hide: Boolean = true) = Msg(id, label, Regex(pattern), hide)
    private fun heading(label: String) = Msg("", label, null)
    /** FLOOR DROP! You found <item> on the ground! (an amount may follow the name) */
    private fun floor(id: String, label: String, item: String, hide: Boolean) =
        m(id, label, """^FLOOR DROP! You found $item( x[\d,]+)? on the ground!$""", hide)
    private val s get() = Config.s

    val groups: List<Group> = listOf(
        Group("capsule", "Capsule Messages", { s.hideCapsuleMessages }, { s.hideCapsuleMessages = it }, listOf(
            m("throw", "You threw a Critter Capsule at the ...!", """^You threw a Critter Capsule at the .+!$"""),
            m("throw_masterful", "You threw a Masterful Critter Capsule at the ...!", """^You threw a Masterful Critter Capsule at the .+!$"""),
            m("escaped", "The ... escaped your Critter Capsule!", """^The .+ escaped your Critter Capsule!$"""),
        )),
        Group("shards", "Shard Messages", { s.hideShardMessages }, { s.hideShardMessages = it }, listOf(
            m("capture", "CAPTURE! You caught ...", """^CAPTURE! You caught .+"""),
            m("loot_share", "LOOT SHARE! You received ...", """^LOOT SHARE! You received .+"""),
        )),
        Group("critter", "Critter Messages", { s.hideCritterMessages }, { s.hideCritterMessages = it }, listOf(
            m("enraged", "The Doomspiral / Wumpa is enraged and can't be caught right now!", """^The (Doomspiral|Wumpa) is enraged and can't be caught right now!$"""),
            m("rockmite_mound", "Rockmite Mound Messages", """^(Small cracks begin to form in the mound\.\.\.|The cracks seem to be getting larger, keep hitting it!|Chunks of the mound begin falling away\.\.\.|The mound is about to fall to pieces! Keep going!|The mound falls apart, but nothing is inside\.\.\.)$"""),
            m("snoozle_wall", "Snoozle Wall Messages", """^(You ran headfirst into the wall\. Some more cracks appeared in it\.\.\.|Keep running into the wall! More cracks are forming!|You destroyed the wall! Maybe something was hiding behind it\.\.\.)$"""),
            m("shyworm", "The Shyworm surfaced / fled / saw a player / hid back into the ground", """^The Shyworm (surfaced nearby! Don't let it see you!|fled because it was startled!|saw a player and fled!|hid back into the ground\.)$"""),
            m("chuckwalla", "The Chuckwalla dodged your capsule / is cornered!", """^The Chuckwalla (dodged your critter capsule and started running away!|is cornered! Catch it!)$"""),
        )),
        Group("floor", "Floor Drop Messages", { s.hideFloorDropMessages }, { s.hideFloorDropMessages = it }, listOf(
            heading("Objective Floor Drops"),
            floor("yogi_berry", "Yogi Berry", "Yogi Berry", false),
            floor("wriggleworm", "Wriggleworm", "Wriggleworm", false),
            floor("bag_of_seeds", "Bag of Seeds", "Bag of Seeds", false),
            floor("shining_coin", "Shining Coin", "Shining Coin", false),
            floor("soothing_incense", "Soothing Incense", "Soothing Incense", false),
            floor("icebreaker", "Icebreaker", "Icebreaker", false),
            floor("gems", "Gems (Purple, Orange, Lime)", """[A-Za-z]+ Gem""", false),
            heading("Other Floor Drops"),
            m("hunting_xp", "Hunting XP Floor Drop", """^FLOOR DROP! You found \+[\d,]+ Hunting Experience on the ground!$"""),
            floor("safari_essence", "Safari Essence Floor Drop", "Safari Essence", true),
            m("shard_drop", "Shard Floor Drop", """^FLOOR DROP! You found ([\d,]+x )?[A-Za-z ]+ Shard( x[\d,]+)? on the ground!$"""),
        )),
        Group("biome", "Biome Event Messages", { s.hideBiomeMessages }, { s.hideBiomeMessages = it }, listOf(
            m("doomspiral", "Doomspiral Messages", """^(Something stirs in the Haunted Biome\.\.\.|The darkness in the Haunted Biome fades away\.\.\.)$"""),
            m("wumpa", "Wumpa Messages", """^(You hear the sound of massive footsteps echoing through the Icy Biome\.\.\..*|The Wumpa has awoken\.|The cave is collapsing\.\.\.|The cave opens up again\.\.\.)$"""),
            m("brrr", "Cold Messages (BRRR!)", """^BRRR! .+"""),
            m("chamber_door", "A rumbling sound can be heard, and the door at the back of the chamber opens... (Gemzies)", """^A rumbling sound can be heard, and the door at the back of the chamber opens\.\.\.$"""),
        )),
    )

    private fun key(g: Group, msg: Msg) = "${g.id}.${msg.id}"

    /** This message is hidden while its group is on. */
    fun messageOn(g: Group, msg: Msg) = s.chatMessages[key(g, msg)] ?: msg.hideByDefault

    fun setMessage(g: Group, msg: Msg, hide: Boolean) {
        if (hide == msg.hideByDefault) s.chatMessages.remove(key(g, msg)) else s.chatMessages[key(g, msg)] = hide
    }

    /** True when this chat line should not be shown. */
    fun hides(raw: String): Boolean {
        val active = groups.filter { it.on() }
        if (active.isEmpty()) return false
        val line = ChatParser.clean(raw)
        // A sparkling catch is never hidden
        if (line.contains("SPARKLING", ignoreCase = true)) return false
        return active.any { g -> g.messages.any { msg -> msg.regex != null && messageOn(g, msg) && msg.regex.matches(line) } }
    }
}
