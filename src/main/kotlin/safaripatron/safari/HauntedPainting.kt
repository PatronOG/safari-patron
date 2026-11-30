package safaripatron.safari

import net.minecraft.client.Minecraft
import net.minecraft.resources.Identifier
import net.minecraft.world.phys.Vec3
import safaripatron.SafariPatron
import safaripatron.config.Config
import safaripatron.render.WorldRender

/**
 * Our poster over the 3 x 4 painting on the Haunted stairs (wall block -4 76 -66, facing south).
 * Only drawn on your screen; everyone else still sees the normal painting.
 */
object HauntedPainting {
    private val TEXTURE = Identifier.fromNamespaceAndPath(SafariPatron.MOD_ID, "textures/gui/haunted_painting.png")

    /** Just in front of the painting (its face is 1/16 off the wall at z = -65). */
    private const val Z = -64.93
    private val TOP_LEFT = Vec3(-5.0, 80.0, Z)
    private val TOP_RIGHT = Vec3(-2.0, 80.0, Z)
    private const val HEIGHT = 4.0

    fun collect(client: Minecraft, out: WorldRender.Batch) {
        if (!Config.s.hauntedPainting || !Safari.inSafari) return
        val p = client.player ?: return
        if (p.distanceToSqr(-3.5, 78.0, Z) > 64.0 * 64.0) return
        out.wallPicture(TEXTURE, TOP_LEFT, TOP_RIGHT, HEIGHT)
    }
}
