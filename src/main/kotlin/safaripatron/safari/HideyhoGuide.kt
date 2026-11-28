package safaripatron.safari

import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.Level
import net.minecraft.world.phys.Vec3
import safaripatron.config.Config
import safaripatron.data.Biome
import safaripatron.esp.CritterId
import safaripatron.render.WorldRender
import java.util.PriorityQueue

/**
 * Hideyho in Haunted: whether it hides inside the house, and the shortest walkable way to it.
 */
object HideyhoGuide {
    /** The house's corner blocks (x, z), in order around it. */
    private val HOUSE: List<Pair<Int, Int>> = listOf(
        -28 to -46, -28 to -75, -23 to -75, -24 to -85, 10 to -87, 10 to -84,
        17 to -84, 17 to -76, 21 to -76, 21 to -55, 17 to -55, 17 to -47,
    )
    /** From under the ground floor to above the top floor (floors at about 71, 79 and 87). */
    private const val FLOOR_Y = 66
    private const val ROOF_Y = 95

    private const val INSIDE = 0xFFFFAA33.toInt()
    private const val OUTSIDE = 0xFF55FF55.toInt()
    private const val PATH = 0xFF66CCFF.toInt()

    /** Whether a block position is inside the house (its walls count as inside). Null = the house isn't known. */
    fun inside(x: Double, y: Double, z: Double): Boolean? {
        if (HOUSE.size < 3) return null
        if (y < FLOOR_Y - 1 || y > ROOF_Y + 1) return false
        val px = kotlin.math.floor(x) + .5
        val pz = kotlin.math.floor(z) + .5
        val pts = HOUSE.map { (cx, cz) -> cx + .5 to cz + .5 }
        // On an edge counts as inside
        for (i in pts.indices) {
            val (ax, az) = pts[i]; val (bx, bz) = pts[(i + 1) % pts.size]
            val cross = (bx - ax) * (pz - az) - (bz - az) * (px - ax)
            if (kotlin.math.abs(cross) < 1e-9 && px in minOf(ax, bx)..maxOf(ax, bx) && pz in minOf(az, bz)..maxOf(az, bz)) return true
        }
        var inside = false
        var j = pts.size - 1
        for (i in pts.indices) {
            val (xi, zi) = pts[i]; val (xj, zj) = pts[j]
            if ((zi > pz) != (zj > pz) && px < (xj - xi) * (pz - zi) / (zj - zi) + xi) inside = !inside
            j = i
        }
        return inside
    }

    private fun hideyho(client: Minecraft): Entity? {
        val level = client.level ?: return null
        // While it moves between hiding spots it is invisible and under the map; wait for it to show up again
        return level.entitiesForRendering().firstOrNull { !it.isInvisible && CritterId.identify(it)?.name == "Hideyho" }
    }

    private fun active() = Safari.inSafari && Run.running && Safari.biome == Biome.HAUNTED && "Hideyho" !in Run.caught

    // ---------------- Path ----------------
    private var path: List<BlockPos> = emptyList()
    private var lastFrom: BlockPos? = null
    private var lastTo: BlockPos? = null
    private var tick = 0L

    fun tick(client: Minecraft) {
        tick++
        if (!Config.s.hideyhoNavigation || !active()) { path = emptyList(); return }
        if (tick % 20 != 0L) return
        val player = client.player ?: return
        val level = client.level ?: return
        val target = hideyho(client) ?: run { path = emptyList(); return }
        val from = player.blockPosition()
        val to = target.blockPosition()
        if (from == lastFrom && to == lastTo && path.isNotEmpty()) return
        lastFrom = from; lastTo = to
        path = findPath(level, from, to)
    }

    private fun passable(level: Level, pos: BlockPos): Boolean {
        val state = level.getBlockState(pos)
        return state.getCollisionShape(level, pos).isEmpty && state.fluidState.isEmpty
    }

    private fun solid(level: Level, pos: BlockPos): Boolean =
        !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty

    /** A block a player can stand in: something under it, room for feet and head. */
    private fun standable(level: Level, pos: BlockPos): Boolean =
        level.isLoaded(pos) && solid(level, pos.below()) && passable(level, pos) && passable(level, pos.above())

    private class Node(val pos: BlockPos, val g: Double, val f: Double)

    /** A* over standable blocks: walk, step up 1, drop up to 3. Gets as close as it can if Hideyho can't be reached. */
    private fun findPath(level: Level, start: BlockPos, goal: BlockPos): List<BlockPos> {
        val startPos = (0 downTo -3).map { start.offset(0, it, 0) }.firstOrNull { standable(level, it) } ?: return emptyList()
        fun h(p: BlockPos) = kotlin.math.sqrt(p.distSqr(goal))
        val open = PriorityQueue<Node>(compareBy { it.f })
        val best = HashMap<BlockPos, Double>()
        val came = HashMap<BlockPos, BlockPos>()
        open.add(Node(startPos, 0.0, h(startPos)))
        best[startPos] = 0.0
        var closest = startPos
        var expanded = 0
        val dirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1, 1 to 1, 1 to -1, -1 to 1, -1 to -1)
        while (open.isNotEmpty() && expanded < MAX_NODES) {
            val cur = open.poll()
            if (cur.g > (best[cur.pos] ?: Double.MAX_VALUE)) continue
            expanded++
            if (h(cur.pos) < h(closest)) closest = cur.pos
            if (cur.pos.distSqr(goal) <= 2.0) { closest = cur.pos; break }
            for ((dx, dz) in dirs) {
                // No cutting corners on diagonals
                if (dx != 0 && dz != 0 &&
                    (!passable(level, cur.pos.offset(dx, 0, 0)) || !passable(level, cur.pos.offset(0, 0, dz)) ||
                        !passable(level, cur.pos.offset(dx, 1, 0)) || !passable(level, cur.pos.offset(0, 1, dz)))) continue
                val step = if (dx != 0 && dz != 0) 1.414 else 1.0
                for (dy in listOf(0, 1, -1, -2, -3)) {
                    val next = cur.pos.offset(dx, dy, dz)
                    if (!standable(level, next)) continue
                    // Stepping up needs head room above where you stand; dropping needs the way down clear
                    if (dy == 1 && !passable(level, cur.pos.above(2))) continue
                    if (dy < 0 && (1..-dy).any { !passable(level, cur.pos.offset(dx, 1 - it, dz)) }) continue
                    val g = cur.g + step + (if (dy != 0) 0.5 * kotlin.math.abs(dy) else 0.0)
                    if (g < (best[next] ?: Double.MAX_VALUE)) {
                        best[next] = g
                        came[next] = cur.pos
                        open.add(Node(next, g, g + h(next)))
                    }
                    break
                }
            }
        }
        val out = ArrayList<BlockPos>()
        var p: BlockPos? = closest
        while (p != null) { out.add(p); p = came[p] }
        return out.reversed()
    }

    private const val MAX_NODES = 20_000

    // ---------------- Drawing ----------------
    fun collect(client: Minecraft, out: WorldRender.Batch) {
        if (!active()) return
        if (Config.s.hideyhoInside) hideyho(client)?.let { e ->
            inside(e.x, e.y, e.z)?.let { inside ->
                out.label(if (inside) "Inside" else "Outside", e.position().add(0.0, e.bbHeight + 0.8, 0.0),
                    if (inside) INSIDE else OUTSIDE, bold = true)
            }
        }
        if (Config.s.hideyhoNavigation && path.size > 1) {
            for (i in 0 until path.size - 1) {
                val a = path[i]; val b = path[i + 1]
                out.line(Vec3(a.x + .5, a.y + .1, a.z + .5), Vec3(b.x + .5, b.y + .1, b.z + .5), PATH)
            }
        }
    }
}
