package safaripatron.hud

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.resources.Identifier
import safaripatron.SafariPatron
import safaripatron.data.Biome

/** The biome icons (tree, mesa, snowy mountain, ghost) and the capsule, 16 px textures drawn at any size. */
object BiomeIcons {
    private fun gui(name: String) = Identifier.fromNamespaceAndPath(SafariPatron.MOD_ID, "textures/gui/$name.png")
    private val biomes = Biome.entries.associateWith { gui("biome_" + it.name.lowercase()) }
    private val capsule = gui("capsule")

    fun draw(g: GuiGraphicsExtractor, biome: Biome, x: Int, y: Int, size: Int = 9) =
        g.blit(RenderPipelines.GUI_TEXTURED, biomes.getValue(biome), x, y, 0f, 0f, size, size, 16, 16, 16, 16)

    fun capsule(g: GuiGraphicsExtractor, x: Int, y: Int, size: Int = 9) =
        g.blit(RenderPipelines.GUI_TEXTURED, capsule, x, y, 0f, 0f, size, size, 16, 16, 16, 16)
}
