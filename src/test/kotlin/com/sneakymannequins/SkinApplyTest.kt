package com.sneakymannequins

import com.destroystokyo.paper.profile.PlayerProfile
import com.sneakymannequins.integrations.CharacterContext
import com.sneakymannequins.integrations.CharacterManagerBridge
import com.sneakymannequins.managers.LayerManager
import com.sneakymannequins.managers.MannequinManager
import com.sneakymannequins.managers.MannequinPersistence
import com.sneakymannequins.managers.SessionManager
import com.sneakymannequins.managers.StatsManager
import com.sneakymannequins.managers.StyleManager
import com.sneakymannequins.model.LayerDefinition
import com.sneakymannequins.model.LayerOption
import com.sneakymannequins.model.LayerSelection
import com.sneakymannequins.model.Mannequin
import com.sneakymannequins.model.SkinSelection
import com.sneakymannequins.nms.VolatileHandler
import com.sneakymouse.sneakyholos.HoloController
import com.sneakymouse.sneakyholos.HoloHUD
import java.awt.Color
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import kotlin.test.*
import org.bukkit.Location
import org.bukkit.Server
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Player
import org.bukkit.profile.PlayerTextures
import org.bukkit.scheduler.BukkitTask
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.mockito.Mockito.*

/** Applying a mannequin that only dresses the player: the body comes from the player's own skin. */
class SkinApplyTest {
    @TempDir lateinit var root: Path

    private class FakeBridge : CharacterManagerBridge {
        override var active = false
        var current: CharacterContext? = null
        val updated = mutableListOf<String>()
        override fun currentCharacter(player: Player) = current
        override fun updateSkin(player: Player, characterUuid: String, url: String, slim: Boolean, skinStateName: String) {
            updated += characterUuid
        }
    }

    private val plugin = mock(SneakyMannequins::class.java)
    private val server = mock(Server::class.java, RETURNS_DEEP_STUBS)
    private val holos = mock(HoloController::class.java)
    private val bridge = FakeBridge()
    private val mainThread = LinkedBlockingQueue<Runnable>()
    private lateinit var layers: LayerManager
    private lateinit var sessions: SessionManager
    private lateinit var mannequins: MannequinManager
    private lateinit var mannequin: Mannequin
    private lateinit var hat: LayerOption

    @BeforeEach fun setUp() {
        `when`(plugin.logger).thenReturn(java.util.logging.Logger.getAnonymousLogger())
        `when`(plugin.config).thenReturn(YamlConfiguration())
        `when`(plugin.server).thenReturn(server)
        `when`(server.worldContainer).thenReturn(Files.createDirectories(root.resolve("server")).toFile())
        `when`(server.onlinePlayers).thenReturn(emptyList())
        `when`(server.scheduler.runTask(eq(plugin), any(Runnable::class.java))).thenAnswer {
            mainThread.add(it.getArgument(1))
            mock(BukkitTask::class.java)
        }
        SneakyMannequins::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, plugin)

        layers = LayerManager(plugin)
        hat = option("hat", null, null, BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB))
        loaded()["base"] = LayerDefinition("base", "Base", root, false, isBase = true) to emptyList()
        loaded()["hat"] = LayerDefinition("hat", "Hat", root, true) to listOf(hat)
        @Suppress("UNCHECKED_CAST")
        (field(layers, "layerOrder") as MutableList<String>).addAll(listOf("base", "hat"))

        sessions = SessionManager(plugin, root.toFile(), layers, bridge, mock(StatsManager::class.java))
        mannequins = MannequinManager(plugin, layers, mock(StyleManager::class.java),
            mock(VolatileHandler::class.java), mock(MannequinPersistence::class.java), sessions, bridge, holos)
        mannequin = Mannequin(location = Location(null, 0.0, 0.0, 0.0),
            selection = SkinSelection(mapOf("hat" to LayerSelection("hat", hat, channelColors = mapOf(1 to Color.BLUE)))))
        map<UUID, Mannequin>("mannequins")[mannequin.id] = mannequin
    }

    private fun field(target: Any, name: String): Any =
        target.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(target)

    @Suppress("UNCHECKED_CAST")
    private fun <K, V> map(name: String) = field(mannequins, name) as MutableMap<K, V>

    @Suppress("UNCHECKED_CAST")
    private fun loaded() = field(layers, "loadedLayers") as MutableMap<String, Pair<LayerDefinition, List<LayerOption>>>

    private fun option(id: String, owner: UUID?, key: String?, image: BufferedImage) =
        LayerOption(id, id, null, null, null, image, image, image, owner = owner, internalKey = key)

    /** A player wearing a plain skin of [color] that is already known as one of their own base parts. */
    private fun player(color: Color): Player {
        val id = UUID.randomUUID()
        val image = BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB)
        for (x in 0 until 64) for (y in 0 until 64) image.setRGB(x, y, color.rgb)
        val file = root.resolve("$id.png").toFile()
        ImageIO.write(image, "png", file)
        val url = file.toURI().toURL()
        val player = mock(Player::class.java)
        `when`(player.uniqueId).thenReturn(id)
        `when`(player.name).thenReturn("player")
        `when`(player.isOnline).thenReturn(true)
        val textures = mock(PlayerTextures::class.java)
        `when`(textures.skin).thenReturn(url)
        `when`(textures.skinModel).thenReturn(PlayerTextures.SkinModel.CLASSIC)
        val profile = mock(PlayerProfile::class.java)
        `when`(profile.textures).thenReturn(textures)
        `when`(player.playerProfile).thenReturn(profile)
        `when`(player.location).thenReturn(Location(null, 0.0, 0.0, 0.0))
        val key = SessionManager.skinTextureStorageKey(url)
        val (def, options) = loaded()["base"]!!
        loaded()["base"] = def to (options + option("$id:$key", id, key, image))
        return player
    }

    private fun finishOnMainThread() = mainThread.poll(20, TimeUnit.SECONDS)!!.run()

    @Test fun `every player keeps their own body when dressing from the same mannequin`() {
        val ann = player(Color.RED)
        val bob = player(Color.GREEN)
        val clothes = sessions.save(mannequin, ann)
        val annResult = sessions.finalizeSession(ann, mannequin, clothes).get(20, TimeUnit.SECONDS)
        val bobClothes = sessions.save(mannequin, bob)
        val bobResult = sessions.finalizeSession(bob, mannequin, bobClothes).get(20, TimeUnit.SECONDS)

        assertTrue(sessions.load(annResult.uid)!!.layers["base"]!!.option!!.startsWith(ann.uniqueId.toString()))
        assertTrue(sessions.load(bobResult.uid)!!.layers["base"]!!.option!!.startsWith(bob.uniqueId.toString()))
        assertEquals(Color.GREEN.rgb, ImageIO.read(bobResult.file).getRGB(8, 8))
        assertEquals(setOf("hat"), sessions.load(clothes.uid)!!.layers.keys, "The shared clothes stay clothes only")
        assertEquals(clothes.uid, bobClothes.uid)
    }

    @Test fun `mannequin keeps showing its own session after a player applied it`() {
        val ann = player(Color.RED)
        val clothes = mannequins.saveMannequinState(mannequin, ann)
        mannequins.finalizeAndApply(ann, mannequin, ann)
        finishOnMainThread()
        assertEquals(clothes.uid, mannequin.savedUid)
        assertFalse(mannequins.hasUnsavedChanges(mannequin))
    }

    @Test fun `skin is dropped when the player switched character meanwhile`() {
        val ann = player(Color.RED)
        bridge.active = true
        bridge.current = CharacterContext("first", "First")
        mannequins.finalizeAndApply(ann, mannequin, ann)
        mannequins.applyOutfitSession(ann, sessions.sessionFromMannequin(mannequin), "Regular")
        bridge.current = CharacterContext("second", "Second")
        repeat(2) { finishOnMainThread() }
        assertEquals(emptyList(), bridge.updated)

        mannequins.finalizeAndApply(ann, mannequin, ann)
        finishOnMainThread()
        assertEquals(listOf("second"), bridge.updated)
    }

    @Test fun `saving during the highlight saves the real colours`() {
        val ann = player(Color.RED)
        val real = mannequin.selection.selections["hat"]!!
        mannequin.selection = SkinSelection(mapOf("hat" to real.copy(channelColors = mapOf(1 to Color.WHITE))))
        val key = mannequin.id to "hat"
        map<Pair<UUID, String>, Int>("activeFlashRestoreTask")[key] = 5
        map<Pair<UUID, String>, LayerSelection?>("activeFlashRestoreSelection")[key] = real
        val saved = mannequins.saveMannequinState(mannequin, ann)
        assertEquals(mapOf("1" to "#0000FF"), saved.layers["hat"]!!.channelColors)
        verify(server.scheduler).cancelTask(5)
    }

    @Test fun `saving during the highlight of an untouched layer leaves it out`() {
        val ann = player(Color.RED)
        val key = mannequin.id to "hat"
        map<Pair<UUID, String>, Int>("activeFlashRestoreTask")[key] = 5
        map<Pair<UUID, String>, LayerSelection?>("activeFlashRestoreSelection")[key] = null
        assertEquals(emptyMap(), mannequins.saveMannequinState(mannequin, ann).layers)
    }

    @Test fun `load mode only takes the chat of the player who pressed Load`() {
        val ann = player(Color.RED)
        val bob = player(Color.GREEN)
        val hud = mock(HoloHUD::class.java)
        `when`(hud.mannequinId).thenReturn(mannequin.id)
        `when`(holos.getHud(ann.uniqueId)).thenReturn(hud)
        `when`(holos.getHud(bob.uniqueId)).thenReturn(hud)
        val stateType = Class.forName("com.sneakymannequins.managers.ControlState")
        val state = stateType.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        map<UUID, Any>("controlState")[mannequin.id] = state
        MannequinManager::class.java.declaredMethods.single { it.name == "executeConfigAction" }
            .apply { isAccessible = true }.invoke(mannequins, "load", mannequin.id, ann, state)
        assertTrue(mannequins.isPlayerInLoadMode(ann.uniqueId))
        assertFalse(mannequins.isPlayerInLoadMode(bob.uniqueId))
        assertFalse(mannequins.handleLoadChat(bob, "hello there"))
    }
}
