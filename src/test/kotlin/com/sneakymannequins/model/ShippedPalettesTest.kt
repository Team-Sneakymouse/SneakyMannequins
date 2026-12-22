package com.sneakymannequins.model

import com.sneakycolours.api.SneakyColoursAPI
import java.io.InputStreamReader
import org.bukkit.configuration.file.YamlConfiguration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The shipped `layers/definitions.yml` names only palettes the shipped `config.yml` has (plus `default`). */
class ShippedPalettesTest {

    private fun yaml(loader: ClassLoader, path: String): YamlConfiguration {
        val url = assertNotNull(loader.getResource(path), "$path is not on the test classpath")
        return InputStreamReader(url.openStream(), Charsets.UTF_8).use { YamlConfiguration.loadConfiguration(it) }
    }

    private val own = ShippedPalettesTest::class.java.classLoader

    private val shippedIds: List<String> by lazy {
        val definitions = yaml(own, "layers/definitions.yml")
        val listKeys = setOf("palettes-first", "palettes", "palettes-last")
        val ids =
                definitions.getKeys(true)
                        .filter { it.substringAfterLast('.') in listKeys }
                        .flatMap { definitions.getList(it).orEmpty() }
                        .map { if (it is Map<*, *>) it["palette"].toString() else it.toString() }
                        .filter { it != PaletteResolution.DEFAULT }
                        .distinct()
        assertTrue("hair" in ids, "expected the shipped layer lists, got $ids")
        ids
    }

    @Test
    fun shippedDefinitionsOnlyNameShippedConfigPalettes() {
        val palettes = assertNotNull(yaml(own, "config.yml").getConfigurationSection("layers.palettes"))
        assertEquals(emptyList(), shippedIds.filter { it !in palettes.getKeys(false) })
    }

    @Test
    fun shippedConfigPalettesAreAllSuppliedBySneakyColoursToo() {
        // palettes.yml is SneakyColours' bundled palette file, from the sneakycolours artifact.
        val loader = SneakyColoursAPI::class.java.classLoader
        assertTrue(loader.getResource("palettes.yml").toString().contains("sneakycolours"))
        val sneakyColours = yaml(loader, "palettes.yml").getKeys(false)
        assertEquals(emptyList(), shippedIds.filter { it !in sneakyColours })
    }
}
