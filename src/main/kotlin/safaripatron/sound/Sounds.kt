package safaripatron.sound

import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.AbstractSoundInstance
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.client.resources.sounds.Sound
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.client.sounds.SoundManager
import net.minecraft.client.sounds.WeighedSoundEvents
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource
import net.minecraft.util.valueproviders.ConstantFloat
import safaripatron.config.Config
import safaripatron.config.Paths
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.isRegularFile
import kotlin.io.path.name

/** What a sound event plays: "default", "off", a Minecraft sound id, or "file:<name>.ogg" from the sounds folder. */
class SoundChoice {
    var sound = "default"
    /** 0..100 percent. */
    var volume = 100
    /** 50..200 percent. */
    var pitch = 100
}

/** Every sound the mod plays, each one changeable in Customizations. */
object Sounds {
    enum class Cue(val id: String, val label: String, val sound: String?, val volume: Float, val pitch: Float) {
        SPARKLING("sparkling", "Sparkling Spotted", "entity.player.levelup", 1f, 1.6f),
        CINEMATIC("cinematic", "Sparkling Cinematic Reveal", "entity.player.levelup", 1f, 2f),
        /** Default = a note block hat and pling together; see SparklingCinematic. */
        CINEMATIC_ROLL("cinematicRoll", "Sparkling Cinematic Roll", "block.note_block.hat", 1f, 1f),
        PREFIRE("prefire", "Doomspiral and Wumpa Bell", "block.note_block.bell", 1f, 1.6f),
        ENTRY_COOLDOWN("entryCooldown", "Entry Cooldown Over", "block.note_block.pling", 1f, 1.5f),
        BIOME_DONE("biomeDone", "Biome Done", null, 1f, 1.2f),
        CONTEST("contest", "Contest Warning", "block.bell.use", 1f, 1f),
        ACHIEVEMENT("achievement", "Achievement Sound", "ui.toast.challenge_complete", 1f, .8f),
        HIDEYHO("hideyho", "Hideyho Alert", "block.note_block.chime", 1f, 1.2f),
        TICKET("ticket", "Ticket Reminder", "block.note_block.bit", 1f, 1.5f),
        LAKE("lake", "Lake Clear", "block.amethyst_block.chime", 1f, 1f),
    }

    /** A Minecraft sound offered in the picker, with the name and group it is listed under. */
    class Option(val id: String, val label: String, val group: String)

    private fun group(group: String, vararg sounds: Pair<String, String>) = sounds.map { Option(it.first, it.second, group) }

    /** The Minecraft sounds offered in the picker: the ones Skyblock players pick most for alerts. */
    val MINECRAFT: List<Option> = group("Note Block",
        "block.note_block.harp" to "Harp", "block.note_block.bell" to "Bell", "block.note_block.pling" to "Pling",
        "block.note_block.chime" to "Chime", "block.note_block.bit" to "Bit", "block.note_block.xylophone" to "Xylophone",
        "block.note_block.iron_xylophone" to "Iron Xylophone", "block.note_block.flute" to "Flute",
        "block.note_block.cow_bell" to "Cow Bell", "block.note_block.banjo" to "Banjo", "block.note_block.guitar" to "Guitar",
        "block.note_block.didgeridoo" to "Didgeridoo", "block.note_block.bass" to "Bass", "block.note_block.basedrum" to "Bass Drum",
        "block.note_block.snare" to "Snare", "block.note_block.hat" to "Hat",
    ) + group("Alert",
        "entity.experience_orb.pickup" to "XP Orb", "entity.player.levelup" to "Level Up", "entity.arrow.hit_player" to "Arrow Hit",
        "block.anvil.land" to "Anvil Land", "entity.iron_golem.repair" to "Iron Golem Repair", "ui.toast.challenge_complete" to "Challenge Complete", "item.totem.use" to "Totem of Undying",
        "entity.item.break" to "Item Break", "block.glass.break" to "Glass Break", "block.chest.open" to "Chest Open",
        "ui.button.click" to "Button Click",
    ) + group("Loud",
        "entity.ender_dragon.growl" to "Ender Dragon Growl", "entity.zombie_villager.cure" to "Zombie Cure", "entity.wither.spawn" to "Wither Spawn", "entity.wither.death" to "Wither Death",
        "entity.ghast.scream" to "Ghast Scream", "entity.illusioner.cast_spell" to "Spell Cast", "entity.lightning_bolt.thunder" to "Thunder", "entity.generic.explode" to "Explosion",
        "event.raid.horn" to "Raid Horn", "event.mob_effect.bad_omen" to "Bad Omen", "entity.elder_guardian.curse" to "Elder Guardian Curse",
        "entity.warden.heartbeat" to "Warden Heartbeat", "item.trident.thunder" to "Trident Thunder",
    ) + group("Soft",
        "block.amethyst_block.chime" to "Amethyst Chime", "block.amethyst_cluster.break" to "Amethyst Cluster",
        "block.bell.use" to "Bell", "block.bell.resonate" to "Bell Resonate", "entity.allay.item_given" to "Allay",
        "block.beacon.activate" to "Beacon Activate", "block.beacon.power_select" to "Beacon Power",
        "block.respawn_anchor.charge" to "Respawn Anchor Charge", "block.enchantment_table.use" to "Enchanting Table",
        "block.end_portal_frame.fill" to "End Portal Frame", "block.end_portal.spawn" to "End Portal Open",
        "block.sculk_sensor.clicking" to "Sculk Clicking",
    ) + group("Mob",
        "entity.baby_cat.ambient" to "Kitten Meow", "entity.baby_cat.purr" to "Kitten Purr", "entity.ravager.roar" to "Ravager Roar",
        "entity.villager.yes" to "Villager Yes", "entity.villager.no" to "Villager No", "entity.villager.trade" to "Villager Trade",
        "entity.enderman.teleport" to "Enderman Teleport", "entity.blaze.hurt" to "Blaze Hurt", "entity.chicken.egg" to "Chicken Egg",
        "entity.dolphin.play" to "Dolphin Play", "entity.parrot.ambient" to "Parrot", "entity.fox.screech" to "Fox Screech",
        "entity.goat.screaming.ambient" to "Goat Scream", "entity.frog.ambient" to "Frog Croak", "entity.player.burp" to "Burp",
    ) + group("Other",
        "entity.firework_rocket.blast" to "Firework Blast", "entity.firework_rocket.twinkle" to "Firework Twinkle",
        "entity.firework_rocket.launch" to "Firework Launch", "entity.fishing_bobber.splash" to "Fishing Splash",
        "item.shield.block" to "Shield Block", "item.lodestone_compass.lock" to "Lodestone Lock",
    )

    /** "block.note_block.bell" -> "Note Block Bell". */
    fun pretty(id: String): String {
        if (id.startsWith("file:")) return "♪ " + id.removePrefix("file:").removeSuffix(".ogg")
        MINECRAFT.firstOrNull { it.id == id }?.let { return if (it.group == "Note Block") "Note Block ${it.label}" else it.label }
        val parts = id.split('.').drop(1).ifEmpty { listOf(id) }
        return parts.joinToString(" ") { p -> p.split('_').joinToString(" ") { it.replaceFirstChar(Char::uppercase) } }
    }

    fun choice(cue: Cue): SoundChoice = Config.s.sounds.getOrPut(cue.id) { SoundChoice() }

    fun label(cue: Cue): String = when (val s = choice(cue).sound) {
        "default" -> "Default" + (cue.sound?.let { "" } ?: " (Off)")
        "off" -> "Off"
        else -> pretty(s)
    }

    /** The folder for your own .ogg sounds. */
    val folder: Path get() = Paths.dir.resolve("sounds").also { runCatching { Files.createDirectories(it) } }

    /** Opens the sounds folder in the computer's file manager. */
    fun openFolder() {
        net.minecraft.util.Util.getPlatform().openPath(folder)
    }

    /** The .ogg files in the sounds folder, as "file:<name>.ogg". */
    fun files(): List<String> = runCatching {
        Files.list(folder).use { s -> s.filter { it.isRegularFile() && it.extension.equals("ogg", true) }
            .map { "file:" + it.name }.sorted().toList() }
    }.getOrDefault(emptyList())

    /** Whether [cue] is left on its default sound. */
    fun isDefault(cue: Cue) = choice(cue).sound == "default"

    /** [cue] with its volume and pitch scaled (the cinematic roll climbs as it slows down). */
    fun play(cue: Cue, volumeScale: Float, pitchScale: Float) {
        val c = choice(cue)
        val id = when (c.sound) {
            "default" -> cue.sound ?: return
            "off" -> return
            else -> c.sound
        }
        play(id, cue.volume * c.volume / 100f * volumeScale, (cue.pitch * c.pitch / 100f * pitchScale).coerceIn(.5f, 2f))
    }

    fun play(cue: Cue) {
        val c = choice(cue)
        val id = when (c.sound) {
            "default" -> cue.sound ?: return
            "off" -> return
            else -> c.sound
        }
        val volume = cue.volume * c.volume / 100f
        val pitch = (cue.pitch * c.pitch / 100f).coerceIn(.5f, 2f)
        play(id, volume, pitch)
    }

    /** The sound the picker played last, stopped when another one is tried. */
    private var preview: SoundInstance? = null

    /** [cue] as the sound picker plays it: whatever it played before stops first. */
    fun preview(cue: Cue) {
        preview?.let { Minecraft.getInstance().soundManager.stop(it) }
        preview = null
        val c = choice(cue)
        val id = when (c.sound) {
            "default" -> cue.sound ?: return
            "off" -> return
            else -> c.sound
        }
        preview = play(id, cue.volume * c.volume / 100f, (cue.pitch * c.pitch / 100f).coerceIn(.5f, 2f))
    }

    /** Stops the picker's sound (leaving the picker). */
    fun stopPreview() {
        preview?.let { Minecraft.getInstance().soundManager.stop(it) }
        preview = null
    }

    /** Plays a Minecraft sound id or "file:<name>.ogg"; returns it so it can be stopped. */
    fun play(id: String, volume: Float, pitch: Float): SoundInstance? {
        if (volume <= 0f) return null
        val mc = Minecraft.getInstance()
        val instance: SoundInstance = if (id.startsWith("file:")) FileSound(id.removePrefix("file:"), volume, pitch)
        else {
            val key = Identifier.tryParse(if (':' in id) id else "minecraft:$id") ?: return null
            SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(key), pitch, volume)
        }
        mc.soundManager.play(instance)
        return instance
    }

    const val FILE_NAMESPACE = "safari-patron-file"

    /** Sound file names to valid ids (lowercase letters, digits, _ - .) and back. */
    private val fileIds = HashMap<String, String>()

    fun fileId(name: String): Identifier {
        val clean = name.removeSuffix(".ogg").lowercase().replace(Regex("[^a-z0-9_.-]"), "_").ifEmpty { "sound" }
        fileIds[clean] = name
        return Identifier.fromNamespaceAndPath(FILE_NAMESPACE, clean)
    }

    /** The sounds folder file behind a "sounds/<id>.ogg" path the sound engine asks for. */
    @JvmStatic
    fun fileFor(path: Identifier): Path? {
        if (path.namespace != FILE_NAMESPACE) return null
        val clean = path.path.removePrefix("sounds/").removeSuffix(".ogg")
        val name = fileIds[clean] ?: return null
        return folder.resolve(name).takeIf { it.isRegularFile() }
    }

    /** One of your own .ogg files, played like a menu sound (no position). */
    private class FileSound(name: String, volume: Float, pitch: Float) :
        AbstractSoundInstance(fileId(name), SoundSource.MASTER, RandomSource.create()) {
        init {
            this.volume = volume
            this.pitch = pitch
            this.relative = true
            this.attenuation = SoundInstance.Attenuation.NONE
        }

        // 26.2 calls it resolve and keeps no events field (26.3: getOrResolve + soundEvent)
        override fun resolve(manager: SoundManager): WeighedSoundEvents {
            val id = identifier
            val file = Sound(id, ConstantFloat.of(1f), ConstantFloat.of(1f), 1, Sound.Type.FILE, false, false, 16)
            sound = file
            val events = WeighedSoundEvents(id, null)
            events.addSound(file)
            return events
        }
    }
}
