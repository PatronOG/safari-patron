package safaripatron.achievements

import net.minecraft.client.Minecraft
import safaripatron.party.Party
import safaripatron.safari.ChatParser
import safaripatron.safari.Run
import safaripatron.safari.Safari
import safaripatron.safari.TicketReminder

/**
 * Fashionably Late: the Critter Capsules (the ticket was given) arrive in the last second before the Safari Manager's
 * 30 s kick. Kicked Out: the Safari Manager's kick message itself, while in a 4-player party.
 * Works whatever the Ticket Reminder setting.
 */
object TicketWatch {
    /** The run (Run.startStamp) whose capsules arrived. */
    private var capsulesRun = -1L

    fun tick(client: Minecraft) {
        if (!Safari.inSafari || !Run.running) return
        if (capsulesRun == Run.startStamp || !TicketReminder.hasCapsules(client)) return
        capsulesRun = Run.startStamp
        val elapsed = System.currentTimeMillis() - Run.startedAt
        if (elapsed in 29_000L until 30_500L) Achievements.earn("fashionably_late")
    }

    /** [NPC] Safari Manager: You're just standing around doing nothing - I'm sending you back to the Critter Safari Entrance. */
    fun onMessage(raw: String) {
        val line = ChatParser.clean(raw)
        if (!line.startsWith("[NPC] Safari Manager:")) return
        if (!line.contains("sending you back to the Critter Safari Entrance", ignoreCase = true)) return
        if (Party.members.size >= 4) Achievements.earn("kicked_out")
    }
}
