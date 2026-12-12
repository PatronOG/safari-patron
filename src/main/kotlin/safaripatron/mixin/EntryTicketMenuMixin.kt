package safaripatron.mixin

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.MultiPlayerGameMode
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.ContainerInput
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo
import safaripatron.safari.EntryTicket

@Mixin(MultiPlayerGameMode::class)
class EntryTicketMenuMixin {
    @Inject(method = ["handleContainerInput"], at = [At("HEAD")], cancellable = true, require = 1)
    private fun safariPatronTicketMenu(containerId: Int, slot: Int, button: Int, input: ContainerInput,
                                       player: Player, info: CallbackInfo) {
        if (EntryTicket.blockMenuClick(Minecraft.getInstance())) info.cancel()
    }
}
