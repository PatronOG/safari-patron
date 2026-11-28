package safaripatron.mixin

import com.mojang.blaze3d.audio.SoundBuffer
import net.minecraft.client.sounds.FiniteAudioStream
import net.minecraft.client.sounds.JOrbisAudioStream
import net.minecraft.client.sounds.SoundBufferLibrary
import net.minecraft.resources.Identifier
import net.minecraft.util.Util
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
import safaripatron.sound.Sounds
import java.nio.file.Files
import java.util.concurrent.CompletableFuture

/** Custom sounds: "safari-patron-file" sounds are read from config/safari-patron/sounds instead of the resource packs. */
@Mixin(SoundBufferLibrary::class)
class SoundFileMixin {
    @Inject(method = ["getCompleteBuffer"], at = [At("HEAD")], cancellable = true)
    private fun safaripatronFileSound(path: Identifier, cir: CallbackInfoReturnable<CompletableFuture<SoundBuffer>>) {
        if (path.namespace != Sounds.FILE_NAMESPACE) return
        cir.returnValue = CompletableFuture.supplyAsync({
            val file = Sounds.fileFor(path) ?: throw IllegalStateException("No sound file for $path")
            Files.newInputStream(file).use { input ->
                val stream: FiniteAudioStream = JOrbisAudioStream(input)
                stream.use { SoundBuffer(it.readAll(), it.format) }
            }
        }, Util.nonCriticalIoPool())
    }
}
