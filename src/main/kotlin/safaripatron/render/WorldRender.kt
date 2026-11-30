package safaripatron.render

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.renderpearl.api.pipeline.BlendFunction
import com.mojang.renderpearl.api.pipeline.ColorTargetState
import com.mojang.renderpearl.api.pipeline.CompareOp
import com.mojang.renderpearl.api.pipeline.DepthStencilState
import com.mojang.renderpearl.api.pipeline.RenderPipeline
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.network.chat.Component
import net.minecraft.util.LightCoordsUtil
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.rendertype.LayeringTransform
import net.minecraft.client.renderer.rendertype.RenderSetup
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.resources.Identifier
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.minecraft.client.renderer.item.ItemStackRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack
import safaripatron.safari.ScrappyFoodHints
import safaripatron.SafariPatron
import safaripatron.capsule.Trajectory
import safaripatron.esp.Esp
import safaripatron.esp.Structures
import safaripatron.sparkling.SparklingFinder

/**
 * Dünyaya çizilen her şey (ESP kutuları, sparkling kutuları, kapsül yörüngesi) tek geçişte çizilir.
 * Minecraft 26.3 render API'si.
 * Çizgiler duvarların arkasından da görünür.
 */
object WorldRender {
    private const val LINE_WIDTH = 2f

    private lateinit var lines: RenderType

    fun init() {
        val builder = RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(SafariPatron.MOD_ID, "pipeline/lines"))
            .withDepthStencilState(DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .withColorTargetState(ColorTargetState(BlendFunction.TRANSLUCENT))
            .withCull(false)
        val pipeline = RenderPipelines.register(builder.build())
        val setup = RenderSetup.builder(pipeline).setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
        lines = RenderType.create("${SafariPatron.MOD_ID}:lines", setup.createRenderSetup())

        LevelRenderEvents.COLLECT_SUBMITS.register(::render)
    }

    /** Bir karede çizilecek çizgiler; koordinatlar kameraya göre. */
    class Batch(private val cam: Vec3) {
        val segments = ArrayList<Seg>()
        val labels = ArrayList<Label>()
        val icons = ArrayList<ItemIcon>()
        val billboards = ArrayList<Billboard>()
        val walls = ArrayList<WallPicture>()
        /** A picture fixed in the world: [a] top-left, [b] top-right, [height] down from them. */
        class WallPicture(val texture: Identifier, val a: Vec3, val b: Vec3, val height: Double)
        fun wallPicture(texture: Identifier, a: Vec3, b: Vec3, height: Double) { walls.add(WallPicture(texture, a, b, height)) }
        class Billboard(val texture: Identifier, val pos: Vec3, val pixels: Float, val wallAlpha: Int)
        /**
         * Camera-facing picture whose bottom edge sits at [pos]; grows with distance like the labels.
         * [wallAlpha] > 0 also shows it behind walls with that alpha (0..255).
         */
        fun billboard(texture: Identifier, pos: Vec3, pixels: Float = 16f, wallAlpha: Int = 0) {
            if (pixels.isFinite() && pixels in 4f..64f && pos.x.isFinite() && pos.y.isFinite() && pos.z.isFinite())
                billboards.add(Billboard(texture, pos, pixels, wallAlpha.coerceIn(0, 255)))
        }
        class Label(val text: String, val pos: Vec3, val color: Int, val bold: Boolean, val line: Int, val seeThrough: Boolean)
        class ItemIcon(val stack: ItemStack, val pos: Vec3, val pixels: Float)

        /** Camera-facing item icon whose bottom edge sits above the name-tag anchor. */
        fun icon(stack: ItemStack, pos: Vec3, pixels: Float = 16f) {
            if (!stack.isEmpty && pixels.isFinite() && pixels in 4f..64f)
                icons.add(ItemIcon(stack, pos, pixels))
        }

        /** Dünyada, her zaman kameraya dönük ve duvar arkasından görünen yazı. line = alt alta satır sırası. */
        fun label(text: String, pos: Vec3, color: Int, bold: Boolean = false, line: Int = 0, seeThrough: Boolean = true) {
            labels.add(Label(text, pos, color, bold, line, seeThrough))
        }
        class Seg(val ax: Float, val ay: Float, val az: Float, val bx: Float, val by: Float, val bz: Float, val color: Int)

        fun line(a: Vec3, b: Vec3, color: Int) {
            val ax = (a.x - cam.x).toFloat(); val ay = (a.y - cam.y).toFloat(); val az = (a.z - cam.z).toFloat()
            val bx = (b.x - cam.x).toFloat(); val by = (b.y - cam.y).toFloat(); val bz = (b.z - cam.z).toFloat()
            if (!ax.isFinite() || !ay.isFinite() || !az.isFinite() || !bx.isFinite() || !by.isFinite() || !bz.isFinite()) return
            if (ax == bx && ay == by && az == bz) return
            segments.add(Seg(ax, ay, az, bx, by, bz, color))
        }

        fun box(b: AABB, color: Int) {
            val x0 = b.minX; val y0 = b.minY; val z0 = b.minZ; val x1 = b.maxX; val y1 = b.maxY; val z1 = b.maxZ
            val c = arrayOf(
                Vec3(x0, y0, z0), Vec3(x1, y0, z0), Vec3(x1, y0, z1), Vec3(x0, y0, z1),
                Vec3(x0, y1, z0), Vec3(x1, y1, z0), Vec3(x1, y1, z1), Vec3(x0, y1, z1),
            )
            for (i in EDGES.indices step 2) line(c[EDGES[i]], c[EDGES[i + 1]], color)
        }

        /** Sadece köşeleri çizer (her köşeden kenarlar boyunca kısa çizgiler) — waypoint görünümü. */
        fun corners(b: AABB, color: Int, frac: Double = 0.3) {
            val lx = (b.maxX - b.minX) * frac; val ly = (b.maxY - b.minY) * frac; val lz = (b.maxZ - b.minZ) * frac
            for (x in doubleArrayOf(b.minX, b.maxX)) for (y in doubleArrayOf(b.minY, b.maxY)) for (z in doubleArrayOf(b.minZ, b.maxZ)) {
                val sx = if (x == b.minX) 1 else -1; val sy = if (y == b.minY) 1 else -1; val sz = if (z == b.minZ) 1 else -1
                val p = Vec3(x, y, z)
                line(p, Vec3(x + sx * lx, y, z), color)
                line(p, Vec3(x, y + sy * ly, z), color)
                line(p, Vec3(x, y, z + sz * lz), color)
            }
        }
    }

    private val EDGES = intArrayOf(0, 1, 1, 2, 2, 3, 3, 0, 4, 5, 5, 6, 6, 7, 7, 4, 0, 4, 1, 5, 2, 6, 3, 7)

    private fun render(context: LevelRenderContext) {
        val client = Minecraft.getInstance()
        if (client.level == null || client.player == null) return
        // Boxes, labels and markers step aside while the sparkling cinematic plays
        if (safaripatron.cinematic.SparklingCinematic.active) return
        val cam = client.gameRenderer.mainCamera().position()
        val batch = Batch(cam)

        Esp.collect(client, batch)
        Structures.collect(client, batch)
        safaripatron.safari.HideyhoGuide.collect(client, batch)
        ScrappyFoodHints.collect(client, batch)
        safaripatron.contest.Honeyhives.collect(client, batch)
        SparklingFinder.collect(batch)
        Trajectory.collect(client, batch)
        safaripatron.capsule.Prefire.collect(client, batch)
        safaripatron.safari.HauntedPainting.collect(client, batch)

        if (batch.segments.isNotEmpty()) {
            val segs = batch.segments.toList()
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), lines) { pose, vertices ->
                for (s in segs) emit(pose, vertices, s)
            }
        }
        if (batch.labels.isNotEmpty()) drawLabels(context, client, cam, batch.labels)
        if (batch.billboards.isNotEmpty()) drawBillboards(context, client, cam, batch.billboards)
        for (p in batch.walls.toList()) drawWallPicture(context, cam, p)
        if (batch.icons.isNotEmpty()) drawIcons(context, client, cam, batch.icons)
    }

    private fun drawWallPicture(context: LevelRenderContext, cam: Vec3, p: Batch.WallPicture) {
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.text(p.texture)) { pose, v ->
            fun corner(at: Vec3, down: Double, u: Float, w: Float) =
                v.addVertex(pose, (at.x - cam.x).toFloat(), (at.y - down - cam.y).toFloat(), (at.z - cam.z).toFloat())
                    .setColor(-1).setUv(u, w).setLight(LightCoordsUtil.FULL_BRIGHT)
            // Both windings, so it shows whichever way the render type culls
            corner(p.a, 0.0, 0f, 0f); corner(p.a, p.height, 0f, 1f); corner(p.b, p.height, 1f, 1f); corner(p.b, 0.0, 1f, 0f)
            corner(p.b, 0.0, 1f, 0f); corner(p.b, p.height, 1f, 1f); corner(p.a, p.height, 0f, 1f); corner(p.a, 0.0, 0f, 0f)
        }
    }

    private fun drawBillboards(context: LevelRenderContext, client: Minecraft, cam: Vec3, boards: List<Batch.Billboard>) {
        val rotation = client.gameRenderer.mainCamera().rotation()
        val right = rotation.transform(org.joml.Vector3f(1f, 0f, 0f))
        val up = rotation.transform(org.joml.Vector3f(0f, 1f, 0f))
        for ((texture, group) in boards.groupBy { it.texture }) {
            // Behind walls first: a faint copy that ignores depth, then the normal picture on top where it is visible
            val hidden = group.filter { it.wallAlpha > 0 }
            if (hidden.isNotEmpty()) submitBillboards(context, cam, right, up, RenderTypes.textSeeThrough(texture), hidden) { (it.wallAlpha shl 24) or 0xFFFFFF }
            submitBillboards(context, cam, right, up, RenderTypes.text(texture), group.toList()) { -1 }
        }
    }

    private fun submitBillboards(context: LevelRenderContext, cam: Vec3, right: org.joml.Vector3f, up: org.joml.Vector3f,
                                 type: net.minecraft.client.renderer.rendertype.RenderType, frozen: List<Batch.Billboard>,
                                 color: (Batch.Billboard) -> Int) {
        run {
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), type) { pose, v ->
                for (b in frozen) {
                    val dx = (b.pos.x - cam.x).toFloat(); val dy = (b.pos.y - cam.y).toFloat(); val dz = (b.pos.z - cam.z).toFloat()
                    val distance = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
                    if (!distance.isFinite()) continue
                    val pixelScale = 0.025f * maxOf(1f, distance / 10f)
                    val h = b.pixels * pixelScale / 2
                    // Center of the picture, half its size above the anchor
                    val cx = dx + up.x * h; val cy = dy + up.y * h; val cz = dz + up.z * h
                    val argb = color(b)
                    fun corner(sx: Float, sy: Float, u: Float, w: Float) =
                        v.addVertex(pose, cx + (right.x * sx + up.x * sy) * h, cy + (right.y * sx + up.y * sy) * h,
                            cz + (right.z * sx + up.z * sy) * h).setColor(argb).setUv(u, w).setLight(LightCoordsUtil.FULL_BRIGHT)
                    // Both windings, so it shows whichever way the render type culls
                    corner(-1f, 1f, 0f, 0f); corner(-1f, -1f, 0f, 1f); corner(1f, -1f, 1f, 1f); corner(1f, 1f, 1f, 0f)
                    corner(1f, 1f, 1f, 0f); corner(1f, -1f, 1f, 1f); corner(-1f, -1f, 0f, 1f); corner(-1f, 1f, 0f, 0f)
                }
            }
        }
    }

    private fun drawIcons(context: LevelRenderContext, client: Minecraft, cam: Vec3, icons: List<Batch.ItemIcon>) {
        val camera = client.gameRenderer.mainCamera()
        val poses = context.poseStack()
        for (icon in icons) {
            val dx = icon.pos.x - cam.x; val dy = icon.pos.y - cam.y; val dz = icon.pos.z - cam.z
            val distance = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).toFloat()
            if (!distance.isFinite()) continue
            val pixelScale = 0.025f * maxOf(1f, distance / 10f)
            val size = icon.pixels * pixelScale
            val itemState = ItemStackRenderState()
            client.itemModelResolver.updateForTopItem(itemState, icon.stack, ItemDisplayContext.GUI, client.level, client.player, 0)
            poses.pushPose()
            try {
                poses.translate(dx, dy + size / 2f + pixelScale * 2f, dz)
                poses.rotate(camera.rotation())
                poses.scale(size, size, size)
                itemState.submit(poses, context.submitNodeCollector(), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0)
            } finally {
                poses.popPose()
            }
        }
    }

    private fun drawLabels(context: LevelRenderContext, client: Minecraft, cam: Vec3, labels: List<Batch.Label>) {
        val camera = client.gameRenderer.mainCamera()
        val font = client.font
        val poses = context.poseStack()
        for (l in labels) {
            val dx = l.pos.x - cam.x; val dy = l.pos.y - cam.y; val dz = l.pos.z - cam.z
            val dist = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz).toFloat()
            // Uzaktan da okunabilsin diye mesafeyle büyür
            val scale = 0.025f * maxOf(1f, dist / 10f)
            val comp = Component.literal(l.text).let { if (l.bold) it.withStyle(ChatFormatting.BOLD) else it }
            poses.pushPose()
            poses.translate(dx, dy, dz)
            poses.rotate(camera.rotation())
            poses.scale(scale, -scale, scale)
            context.submitNodeCollector().submitText(poses, -font.width(comp) / 2f, (l.line * (font.lineHeight + 1)).toFloat(),
                comp.visualOrderText, false, if (l.seeThrough) Font.DisplayMode.SEE_THROUGH else Font.DisplayMode.NORMAL,
                LightCoordsUtil.FULL_BRIGHT, l.color, 0x40000000, 0)
            poses.popPose()
        }
    }

    private fun emit(pose: PoseStack.Pose, v: VertexConsumer, s: Batch.Seg) {
        val dx = s.bx - s.ax; val dy = s.by - s.ay; val dz = s.bz - s.az
        val len = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
        if (len == 0f || !len.isFinite()) return
        val nx = dx / len; val ny = dy / len; val nz = dz / len
        v.addVertex(pose, s.ax, s.ay, s.az).setColor(s.color).setNormal(pose, nx, ny, nz).setLineWidth(LINE_WIDTH)
        v.addVertex(pose, s.bx, s.by, s.bz).setColor(s.color).setNormal(pose, nx, ny, nz).setLineWidth(LINE_WIDTH)
    }
}
