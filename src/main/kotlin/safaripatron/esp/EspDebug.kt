package safaripatron.esp

import net.minecraft.client.Minecraft
import net.minecraft.core.component.DataComponents
import net.minecraft.world.entity.Display
import net.minecraft.world.entity.Entity
import net.minecraft.world.item.ItemStack
import org.slf4j.LoggerFactory

/**
 * Test build only: writes what happens to Flitter, Mantis Shrimp and Gimmiegold displays to the game log
 * ("[SP-ESP]" lines in logs/latest.log), to find why their ESP stays behind after a capsule.
 */
object EspDebug {
    private val log = LoggerFactory.getLogger("safari-patron")
    private val WATCHED = setOf("Flitter", "Mantis Shrimp", "Gimmiegold")

    private class Seen(val name: String, var x: Double, var y: Double, var z: Double)
    private val tracked = HashMap<Int, Seen>()
    private var tick = 0L

    private fun describe(stack: ItemStack?): String {
        if (stack == null) return "no item"
        if (stack.isEmpty) return "empty"
        val head = stack.get(DataComponents.PROFILE)?.let { CritterId.texture(stack)?.take(12) ?: "head ?" }
        return stack.item.toString() + (head?.let { " tex=$it" } ?: "") + " x${stack.count}"
    }

    private fun where(e: Entity) = String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f", e.x, e.y, e.z)

    private fun extra(e: Entity): String {
        if (e !is Display) return ""
        return " invisible=${e.isInvisible} glowing=${e.isCurrentlyGlowing}"
    }

    fun seen(e: Entity, name: String) {
        if (name !in WATCHED || e.id in tracked) return
        tracked[e.id] = Seen(name, e.x, e.y, e.z)
        log.info("[SP-ESP] seen {} id={} at {} item={}{}", name, e.id, where(e), describe((e as? Display.ItemDisplay)?.itemStack), extra(e))
    }

    fun itemChanged(e: Entity, name: String, now: ItemStack?) {
        if (name !in WATCHED) return
        log.info("[SP-ESP] item changed {} id={} at {} new item={}{}", name, e.id, where(e), describe(now), extra(e))
    }

    /** Every tick: big jumps and removals of the watched displays. */
    fun tick(client: Minecraft) {
        tick++
        if (tracked.isEmpty()) return
        val level = client.level ?: run { tracked.clear(); return }
        val it = tracked.entries.iterator()
        while (it.hasNext()) {
            val (id, s) = it.next()
            val e = level.getEntity(id)
            if (e == null || e.isRemoved) {
                log.info("[SP-ESP] gone {} id={} last at {}", s.name, id, String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f", s.x, s.y, s.z))
                it.remove()
                continue
            }
            val dx = e.x - s.x; val dy = e.y - s.y; val dz = e.z - s.z
            if (dx * dx + dy * dy + dz * dz > 6.0 * 6.0) {
                log.info("[SP-ESP] moved {} id={} to {} item={}{}", s.name, id, where(e), describe((e as? Display.ItemDisplay)?.itemStack), extra(e))
                s.x = e.x; s.y = e.y; s.z = e.z
            }
        }
    }
}
