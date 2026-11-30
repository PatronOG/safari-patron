package safaripatron.achievements

import net.minecraft.client.Minecraft
import safaripatron.safari.Run
import safaripatron.safari.Safari
import safaripatron.safari.TicketReminder

/**
 * Fashionably Late and Kicked Out: when the Critter Capsules arrive (the ticket was given) after entering the Safari.
 * The Safari Manager kicks you 30 s after you enter without a ticket. Works whatever the Ticket Reminder setting.
 */
object TicketWatch {
    /** The run (Run.startStamp) whose capsules arrived. */
    private var capsulesRun = -1L
    private var wasIn = false

    fun tick(client: Minecraft) {
        val now = System.currentTimeMillis()
        val elapsed = now - Run.startedAt
        if (Safari.inSafari && Run.running) {
            wasIn = true
            if (capsulesRun != Run.startStamp && TicketReminder.hasCapsules(client)) {
                capsulesRun = Run.startStamp
                // The very last second before the kick
                if (elapsed in 29_000L until 30_500L) Achievements.earn("fashionably_late")
            }
            return
        }
        if (wasIn && !Safari.inSafari) {
            // Left without capsules and without catching anything, right when the kick comes
            if (capsulesRun != Run.startStamp && Run.caught.isEmpty() && elapsed in 29_000L..45_000L)
                Achievements.earn("kicked_out")
        }
        wasIn = Safari.inSafari
    }
}
