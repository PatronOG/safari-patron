package safaripatron.cinematic

import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import safaripatron.config.Paths
import java.nio.file.Files

/**
 * One set of per-critter turn and size fixes for the 3D models: built into the jar ([name] in critter_models/),
 * and your own on top of them (config/safari-patron/models/[name]). Each place a model is drawn has its own set,
 * so fixing one never moves the others.
 */
open class TweakSet(private val name: String) {
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private val type = object : TypeToken<LinkedHashMap<String, CritterTweaks.Tweak>>() {}.type
    private val file get() = Paths.dir.resolve("models").resolve(name)
    private val tweaks: LinkedHashMap<String, CritterTweaks.Tweak> by lazy { load() }

    private fun load(): LinkedHashMap<String, CritterTweaks.Tweak> {
        val out = LinkedHashMap<String, CritterTweaks.Tweak>()
        runCatching {
            TweakSet::class.java.getResourceAsStream("/assets/safari-patron/critter_models/$name")
                ?.use { it.readBytes().decodeToString() }?.let { out.putAll(gson.fromJson<LinkedHashMap<String, CritterTweaks.Tweak>>(it, type)) }
        }
        runCatching {
            if (Files.exists(file)) out.putAll(gson.fromJson<LinkedHashMap<String, CritterTweaks.Tweak>>(Files.readString(file), type))
        }
        return out
    }

    fun get(critter: String): CritterTweaks.Tweak? = tweaks[critter.lowercase()]

    fun change(critter: String, yaw: Float = 0f, pitch: Float = 0f, roll: Float = 0f, scale: Float = 0f, lift: Float = 0f, side: Float = 0f) {
        val t = tweaks.getOrPut(critter.lowercase()) { CritterTweaks.Tweak() }
        t.yaw = (t.yaw + yaw + 360f) % 360f
        t.pitch = (t.pitch + pitch + 360f) % 360f
        t.roll = (t.roll + roll + 360f) % 360f
        t.scale = ((t.scale + scale) * 100).let { Math.round(it) / 100f }.coerceIn(.3f, 3f)
        t.lift = ((t.lift + lift) * 100).let { Math.round(it) / 100f }.coerceIn(-3f, 3f)
        t.side = ((t.side + side) * 100).let { Math.round(it) / 100f }.coerceIn(-3f, 3f)
        save()
    }

    fun reset(critter: String) { tweaks.remove(critter.lowercase()); save() }

    private fun save() {
        runCatching {
            Files.createDirectories(file.parent)
            Files.writeString(file, gson.toJson(tweaks.filterValues { !it.isDefault() }))
        }
    }
}

/**
 * The Sparkling cinematic's fixes (critter_models/tweaks.json), and the Critterdex's two sets:
 * [dexTiles] for the grid and [dexDetail] for the big model on the right.
 */
object CritterTweaks : TweakSet("tweaks.json") {
    /** [lift]: how far the model moves up in its box, [side]: how far right, both in blocks of the model. */
    class Tweak(var yaw: Float = 0f, var pitch: Float = 0f, var roll: Float = 0f, var scale: Float = 1f, var lift: Float = 0f,
                var side: Float = 0f) {
        fun isDefault() = yaw == 0f && pitch == 0f && roll == 0f && scale == 1f && lift == 0f && side == 0f
    }

    val dexTiles = TweakSet("dex_tiles.json")
    val dexDetail = TweakSet("dex_detail.json")
}
