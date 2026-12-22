package com.sneakymannequins

import com.sneakymannequins.managers.MannequinPersistence
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.*
import org.bukkit.Bukkit
import org.bukkit.World
import org.bukkit.configuration.file.YamlConfiguration
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.mockito.Mockito.*

class MannequinPersistenceTest {
    @TempDir lateinit var root: Path

    @Test fun `mannequins of a world that is not loaded survive a save`() {
        val file = root.resolve("mannequins.yml")
        val lost = "11111111-1111-1111-1111-111111111111"
        val gone = "22222222-2222-2222-2222-222222222222"
        Files.writeString(file, """
            mannequins:
              $lost: {world: missing, x: 1.5, y: 64.0, z: 2.5, yaw: 90.0, slim: true, savedUid: abcdefgh, styleId: shop}
              $gone: {world: here, x: 0.0, y: 0.0, z: 0.0}
        """.trimIndent())
        val plugin = mock(SneakyMannequins::class.java)
        `when`(plugin.dataFolder).thenReturn(root.toFile())
        `when`(plugin.logger).thenReturn(java.util.logging.Logger.getAnonymousLogger())
        val persistence = MannequinPersistence(plugin)
        mockStatic(Bukkit::class.java).use { bukkit ->
            bukkit.`when`<World?> { Bukkit.getWorld("here") }.thenReturn(mock(World::class.java))
            assertEquals(listOf(gone), persistence.load().map { it.id.toString() })
        }
        persistence.save(emptyList())
        val saved = YamlConfiguration.loadConfiguration(file.toFile()).getConfigurationSection("mannequins")!!
        assertEquals(setOf(lost), saved.getKeys(false))
        assertEquals("missing", saved.getString("$lost.world"))
        assertEquals(1.5, saved.getDouble("$lost.x"))
        assertEquals("shop", saved.getString("$lost.styleId"))
    }
}
