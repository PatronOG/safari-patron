package safaripatron.chat

import safaripatron.config.Config
import safaripatron.safari.ChatParser

/**
 * Clear Chat: hides chosen Safari spam from chat. Only what is drawn: the mod still reads every hidden line
 * (SafariPatron sends them to the same handlers through GAME_CANCELED), so profit, objectives, floor drops,
 * history and achievements keep counting.
 *
 * Each group has its own switch; inside it every message can be turned off on its own ([Config] chatShown keeps
 * the messages the player still wants to see while their group is on).
 */
object ChatFilter {
    class Msg(val id: String, val label: String, val regex: Regex)
    class Group(val id: String, val title: String, val on: () -> Boolean, val set: (Boolean) -> Unit, val messages: List<Msg>)

    private fun m(id: String, label: String, pattern: String) = Msg(id, label, Regex(pattern))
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
            m("doomspiral_enraged", "The Doomspiral is enraged and can't be caught right now!", """^The Doomspiral is enraged and can't be caught right now!$"""),
            m("mound_1", "Small cracks begin to form in the mound...", """^Small cracks begin to form in the mound\.\.\.$"""),
            m("mound_2", "The cracks seem to be getting larger, keep hitting it!", """^The cracks seem to be getting larger, keep hitting it!$"""),
            m("mound_3", "Chunks of the mound begin falling away...", """^Chunks of the mound begin falling away\.\.\.$"""),
            m("mound_4", "The mound is about to fall to pieces! Keep going!", """^The mound is about to fall to pieces! Keep going!$"""),
            m("mound_empty", "The mound falls apart, but nothing is inside...", """^The mound falls apart, but nothing is inside\.\.\.$"""),
            m("wall_1", "You ran headfirst into the wall. Some more cracks appeared in it...", """^You ran headfirst into the wall\. Some more cracks appeared in it\.\.\.$"""),
            m("wall_2", "Keep running into the wall! More cracks are forming!", """^Keep running into the wall! More cracks are forming!$"""),
            m("wall_3", "You destroyed the wall! Maybe something was hiding behind it...", """^You destroyed the wall! Maybe something was hiding behind it\.\.\.$"""),
            m("shyworm", "The Shyworm surfaced / fled / hid back into the ground", """^The Shyworm (surfaced nearby! Don't let it see you!|fled because it was startled!|hid back into the ground\.)$"""),
            m("chuckwalla", "The Chuckwalla dodged your capsule / is cornered!", """^The Chuckwalla (dodged your critter capsule and started running away!|is cornered! Catch it!)$"""),
        )),
        Group("floor", "Floor Drop Messages", { s.hideFloorDropMessages }, { s.hideFloorDropMessages = it }, listOf(
            m("floor_drop", "FLOOR DROP! You found ...", """^FLOOR DROP! .+"""),
        )),
        Group("biome", "Biome Event Messages", { s.hideBiomeMessages }, { s.hideBiomeMessages = it }, listOf(
            m("haunted_stirs", "Something stirs in the Haunted Biome...", """^Something stirs in the Haunted Biome\.\.\.$"""),
            m("haunted_fades", "The darkness in the Haunted Biome fades away...", """^The darkness in the Haunted Biome fades away\.\.\.$"""),
            m("icy_footsteps", "You hear the sound of massive footsteps echoing through the Icy Biome...", """^You hear the sound of massive footsteps echoing through the Icy Biome\.\.\..*"""),
            m("wumpa_awoken", "The Wumpa has awoken.", """^The Wumpa has awoken\.$"""),
            m("cave_collapsing", "The cave is collapsing...", """^The cave is collapsing\.\.\.$"""),
            m("cave_opens", "The cave opens up again...", """^The cave opens up again\.\.\.$"""),
            m("chamber_door", "A rumbling sound can be heard, and the door at the back of the chamber opens...", """^A rumbling sound can be heard, and the door at the back of the chamber opens\.\.\.$"""),
            m("brrr", "BRRR! ... (all 5 cold messages)", """^BRRR! .+"""),
        )),
    )

    private fun key(g: Group, msg: Msg) = "${g.id}.${msg.id}"

    /** This message is hidden when its group is on (on by default). */
    fun messageOn(g: Group, msg: Msg) = key(g, msg) !in s.chatShown

    fun setMessage(g: Group, msg: Msg, hide: Boolean) {
        if (hide) s.chatShown.remove(key(g, msg)) else s.chatShown.add(key(g, msg))
    }

    /** True when this chat line should not be shown. */
    fun hides(raw: String): Boolean {
        val active = groups.filter { it.on() }
        if (active.isEmpty()) return false
        val line = ChatParser.clean(raw)
        // A sparkling catch is never hidden
        if (line.contains("SPARKLING", ignoreCase = true)) return false
        return active.any { g -> g.messages.any { msg -> messageOn(g, msg) && msg.regex.matches(line) } }
    }
}
