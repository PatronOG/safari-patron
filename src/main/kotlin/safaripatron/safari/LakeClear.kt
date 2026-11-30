package safaripatron.safari

import net.minecraft.client.Minecraft
import safaripatron.config.Config
import safaripatron.data.Biome

/**
 * Lake Clear!: Tepid, Mantis Shrimp and Nozzlenose (the Icy lake) are all caught this run.
 * For the party's Icy player (the first one whose first catch was in Icy, blue on the Run panel)
 * and for anyone who is in Icy when the third one is caught.
 */
object LakeClear {
    val LAKE = listOf("Tepid", "Mantis Shrimp", "Nozzlenose")

    private var doneRun = -1L

    /** When the alert popped up (0 = not this run). */
    var alertAt = 0L
        private set

    /** The player who went to Icy: the first in the run whose first catch biome is Icy. */
    fun icyPlayer(): String? =
        Run.byPlayer.entries.firstOrNull { (_, biomes) -> biomes.entries.firstOrNull { it.value.isNotEmpty() }?.key == Biome.ICY }?.key

    fun tick(client: Minecraft) {
        if (!Safari.inSafari || !Run.running) { alertAt = 0L; return }
        val run = Run.startStamp
        if (doneRun == run || !Run.caught.containsAll(LAKE)) return
        doneRun = run
        if (!Config.s.lakeClear) return
        val self = client.player?.name?.string ?: return
        if (icyPlayer() != self && Safari.biome != Biome.ICY) return
        alertAt = System.currentTimeMillis()
        safaripatron.sound.Sounds.play(safaripatron.sound.Sounds.Cue.LAKE)
    }

    /** Share of the alert's time still left, 1 → 0. */
    fun left(): Float {
        if (alertAt == 0L) return 0f
        val total = Config.s.lakeClearSeconds * 1000f
        return (1f - (System.currentTimeMillis() - alertAt) / total).coerceIn(0f, 1f)
    }
}
