package safaripatron.safari

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.phys.EntityHitResult
import safaripatron.party.Party
import safaripatron.config.Config

/** Keeps the manager closed until the party is here and selects the named ticket once. */
object EntryTicket {
    private var lastScreen: Any? = null

    fun blockManagerClick(client: Minecraft): Boolean {
        if (!Config.s.ticketEntryGuard || !Safari.inSafari || Party.readyForTicket()) return false
        val target = (client.hitResult as? EntityHitResult)?.entity ?: return false
        return ChatParser.clean(target.name.string).contains("Safari Manager", ignoreCase = true)
    }

    fun blockMenuClick(client: Minecraft): Boolean {
        val screen = client.gui.screen() as? AbstractContainerScreen<*> ?: return false
        return Config.s.ticketEntryGuard && Safari.inSafari && ChatParser.clean(screen.title.string).contains("Critter Safari Entry", ignoreCase = true) &&
            !Party.readyForTicket()
    }

    fun tick(client: Minecraft) {
        if (!Config.s.ticketEntryGuard) { lastScreen = null; return }
        val screen = client.gui.screen() as? AbstractContainerScreen<*> ?: run { lastScreen = null; return }
        if (!Safari.inSafari || !ChatParser.clean(screen.title.string).contains("Critter Safari Entry", ignoreCase = true)) return
        if (!Party.readyForTicket() || lastScreen === screen) return
        val player = client.player ?: return
        val gameMode = client.gameMode ?: return
        val slot = screen.menu.slots.firstOrNull {
            ChatParser.clean(it.item.hoverName.string).equals("First-Class Safari Experience", ignoreCase = true)
        } ?: return
        lastScreen = screen
        gameMode.handleContainerInput(screen.menu.containerId, slot.index, 0, ContainerInput.PICKUP, player)
    }
}
