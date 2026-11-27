package safaripatron.esp

import net.minecraft.client.Minecraft
import net.minecraft.world.entity.Display
import net.minecraft.world.entity.Entity
import net.minecraft.world.item.ItemStack
import org.slf4j.LoggerFactory

/**
 * Test build only: writes what happens to every critter the ESP marks to the game log ("[SP-ESP]" lines in
 * logs/latest.log), to find ESP boxes that stay behind after a capsule.
 */
object EspDebug {
    private val log = LoggerFactory.getLogger("safari-patron")

    private class Seen(val name: String, var x: Double, var y: Double, var z: Double, var invisible: Boolean, var hidden: Boolean)
    private val tracked = HashMap<Int, Seen>()

    private fun describe(look: Any?): String = when (look) {
        null -> "-"
        is ItemStack -> if (look.isEmpty) "empty" else look.item.toString() + (CritterId.texture(look)?.let { " tex=${it.take(12)}" } ?: "")
        else -> look.toString()
    }

    private fun xyz(x: Double, y: Double, z: Double) = String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f", x, y, z)

    private fun state(e: Entity): String {
        val look = when (e) {
            is Display.ItemDisplay -> e.itemStack
            is Display.BlockDisplay -> e.blockState
            is net.minecraft.world.entity.decoration.ArmorStand -> e.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD)
            else -> null
        }
        val viewRange = if (e is Display) " drawn=${e.shouldRenderAtSqrDistance(0.0)}" else ""
        val ride = e.vehicle?.let { " riding=${it.type.toShortString()}" } ?: ""
        return "type=${e.type.toShortString()} invisible=${e.isInvisible} scale=${"%.2f".format(java.util.Locale.ROOT, CritterId.drawnScale(e))}$viewRange$ride " +
            "look=${describe(look)}"
    }

    fun seen(e: Entity, name: String) {
        if (e.id in tracked) return
        tracked[e.id] = Seen(name, e.x, e.y, e.z, e.isInvisible, CritterId.hidden(e))
        log.info("[SP-ESP] seen {} id={} at {} {}", name, e.id, xyz(e.x, e.y, e.z), state(e))
    }

    fun lookChanged(e: Entity, name: String, now: Any?) {
        log.info("[SP-ESP] look changed {} id={} at {} now={} {}", name, e.id, xyz(e.x, e.y, e.z), describe(now), state(e))
    }

    /** Every tick: removals, big jumps and invisibility changes of the critters seen. */
    fun tick(client: Minecraft) {
        if (tracked.isEmpty()) return
        val level = client.level ?: run { tracked.clear(); return }
        val iterator = tracked.entries.iterator()
        while (iterator.hasNext()) {
            val (id, s) = iterator.next()
            val e = level.getEntity(id)
            if (e == null || e.isRemoved) {
                log.info("[SP-ESP] gone {} id={} last at {}", s.name, id, xyz(s.x, s.y, s.z))
                iterator.remove()
                continue
            }
            val hidden = CritterId.hidden(e)
            if (hidden != s.hidden) {
                s.hidden = hidden
                log.info("[SP-ESP] hidden={} {} id={} at {} {}", hidden, s.name, id, xyz(e.x, e.y, e.z), state(e))
            }
            if (e.isInvisible != s.invisible) {
                s.invisible = e.isInvisible
                log.info("[SP-ESP] invisible={} {} id={} at {} {}", s.invisible, s.name, id, xyz(e.x, e.y, e.z), state(e))
            }
            val dx = e.x - s.x; val dy = e.y - s.y; val dz = e.z - s.z
            if (dx * dx + dy * dy + dz * dz > 6.0 * 6.0) {
                log.info("[SP-ESP] moved {} id={} to {} {}", s.name, id, xyz(e.x, e.y, e.z), state(e))
                s.x = e.x; s.y = e.y; s.z = e.z
            }
        }
    }
}
