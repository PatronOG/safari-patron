package safaripatron.safari

import net.minecraft.client.Minecraft
import net.minecraft.world.entity.Entity
import safaripatron.config.Config
import safaripatron.data.Biome
import safaripatron.esp.CritterId
import safaripatron.render.WorldRender

/** Hideyho in Haunted: whether it hides inside the house. */
object HideyhoGuide {
    /** The house's corner blocks (x, z), in order around it. */
    private val HOUSE: List<Pair<Int, Int>> = listOf(
        -28 to -46, -28 to -75, -23 to -75, -24 to -85, 10 to -87, 10 to -84,
        17 to -84, 17 to -76, 21 to -76, 21 to -55, 17 to -55, 17 to -47,
    )
    /** From under the ground floor to above the top floor (floors at about 71, 79 and 87). */
    private const val FLOOR_Y = 66
    private const val ROOF_Y = 95

    const val INSIDE = 0xFFB04CFF.toInt()
    const val OUTSIDE = 0xFFFF5555.toInt()
    /** "Hideyho:" on the screen alert. */
    const val LABEL = 0xFFC9A0F0.toInt()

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

    /** Where Hideyho is now: true = inside, false = outside, null = not known (or not shown). */
    var state: Boolean? = null
        private set

    /** The hiding spot Hideyho settled at (x, z); a new one means it moved. */
    private var spot: Pair<Int, Int>? = null
    /** Where Hideyho is now if that isn't [spot], and since when: it counts once Hideyho stays there [SETTLE_MS]. */
    private var candidate: Pair<Int, Int>? = null
    private var candidateSince = 0L

    /** While teleporting Hideyho shows up somewhere else for a moment; a spot only counts after staying this long. */
    private const val SETTLE_MS = 1000L

    private fun near(a: Pair<Int, Int>?, b: Pair<Int, Int>) =
        a != null && kotlin.math.abs(a.first - b.first) <= 3 && kotlin.math.abs(a.second - b.second) <= 3

    /** When the screen alert last popped up (0 = never). */
    var alertAt = 0L
        private set

    /** How far through the alert we are: 1 = just shown, 0 = gone. Fades over the last half second. */
    /** Share of the alert time still left, 1 → 0 (the timer line under the alert). */
    fun alertProgress(): Float {
        if (state == null || alertAt == 0L) return 0f
        val total = Config.s.hideyhoAlertSeconds * 1000f
        return (1f - (System.currentTimeMillis() - alertAt) / total).coerceIn(0f, 1f)
    }

    fun alertLeft(): Float {
        if (state == null || alertAt == 0L) return 0f
        val left = Config.s.hideyhoAlertSeconds * 1000L - (System.currentTimeMillis() - alertAt)
        return (left / 500f).coerceIn(0f, 1f)
    }

    fun color(inside: Boolean) =
        if (inside) safaripatron.config.Colors.custom("hideyhoInside", INSIDE) else safaripatron.config.Colors.custom("hideyhoOutside", OUTSIDE)

    // ---------------- Drawing ----------------
    fun collect(client: Minecraft, out: WorldRender.Batch) {
        if (!active() || !Config.s.hideyhoInside) { state = null; spot = null; candidate = null; return }
        val e = hideyho(client)
        val inside = e?.let { inside(it.x, it.y, it.z) }
        // Keeps the last answer while Hideyho moves between spots
        if (inside != null) {
            val here = e.blockX to e.blockZ
            val now = System.currentTimeMillis()
            if (near(spot, here)) {
                candidate = null
                state = inside
            } else {
                // Somewhere new: only once it stays there (a teleport passes through another spot first)
                if (!near(candidate, here)) { candidate = here; candidateSince = now }
                else if (now - candidateSince >= SETTLE_MS) {
                    spot = here
                    candidate = null
                    state = inside
                    if (Config.s.hideyhoDisplay != "above") {
                        alertAt = now
                        safaripatron.sound.Sounds.play(safaripatron.sound.Sounds.Cue.HIDEYHO)
                    }
                }
            }
        }
        // Over Hideyho: the settled answer (the last one while it is still moving)
        val shown = state
        if (e != null && shown != null && Config.s.hideyhoDisplay != "panel")
            out.label(if (shown) "Inside" else "Outside", e.position().add(0.0, e.bbHeight + 0.8, 0.0), color(shown), bold = true)
    }
}
