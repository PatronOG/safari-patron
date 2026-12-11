package safaripatron.mixin

import net.minecraft.client.Minecraft
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo
import safaripatron.safari.EntryTicket

@Mixin(Minecraft::class)
class EntryTicketMixin {
    @Inject(method = ["startUseItem"], at = [At("HEAD")], cancellable = true, require = 1)
    private fun safariPatronEntryTicket(info: CallbackInfo) {
        if (EntryTicket.blockManagerClick(Minecraft.getInstance())) info.cancel()
    }
}
