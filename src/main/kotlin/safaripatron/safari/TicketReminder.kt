package safaripatron.safari

import net.minecraft.client.Minecraft
import safaripatron.config.Config

/**
 * Give your ticket! The Safari Manager kicks you 30 s after you enter if you haven't handed over a ticket.
 * Handing it over is when the Critter Capsules arrive, so no capsules in the inventory = no ticket yet.
 */
object TicketReminder {
    private const val KICK_MS = 30_000L

    /** This run (Run.startStamp) has its capsules: the ticket was given. */
    private var givenRun = -1L
    private var warnedRun = -1L

    /** The "Give your ticket!" alert is on screen. */
    var active = false
        private set

    private fun hasCapsules(client: Minecraft): Boolean {
        val inv = client.player?.inventory ?: return false
        for (slot in 0 until inv.containerSize) {
            val stack = inv.getItem(slot)
            if (!stack.isEmpty && ChatParser.clean(stack.hoverName.string).contains("Critter Capsule")) return true
        }
        return false
    }

    fun tick(client: Minecraft) {
        active = false
        if (!Config.s.ticketReminder || !Safari.inSafari || !Run.running) return
        val run = Run.startStamp
        if (givenRun == run) return
        if (hasCapsules(client)) { givenRun = run; return }
        val elapsed = System.currentTimeMillis() - Run.startedAt
        if (elapsed < Config.s.ticketReminderAt * 1000L || elapsed >= KICK_MS) return
        active = true
        if (warnedRun != run) {
            warnedRun = run
            safaripatron.sound.Sounds.play(safaripatron.sound.Sounds.Cue.TICKET)
        }
    }
}
