package com.sneakymannequins.model

import com.sneakycolours.api.SneakyColoursAPI
import java.io.InputStreamReader
import org.bukkit.configuration.file.YamlConfiguration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The shipped `layers/definitions.yml` names only palettes SneakyColours has (plus `default`). */
class ShippedPalettesTest {

    private fun yaml(loader: ClassLoader, path: String): YamlConfiguration {
        val url = assertNotNull(loader.getResource(path), "$path is not on the test classpath")
        return InputStreamReader(url.openStream(), Charsets.UTF_8).use { YamlConfiguration.loadConfiguration(it) }
    }

    @Test
    fun shippedDefinitionsOnlyNameSneakyColoursPalettes() {
        // palettes.yml is SneakyColours' bundled palette file, from the sneakycolours artifact.
        val loader = SneakyColoursAPI::class.java.classLoader
        assertTrue(loader.getResource("palettes.yml").toString().contains("sneakycolours"))
        val sneakyColours = yaml(loader, "palettes.yml").getKeys(false)

        val definitions = yaml(ShippedPalettesTest::class.java.classLoader, "layers/definitions.yml")
        val listKeys = setOf("palettes-first", "palettes", "palettes-last")
        val ids =
                definitions.getKeys(true)
                        .filter { it.substringAfterLast('.') in listKeys }
                        .flatMap { definitions.getList(it).orEmpty() }
                        .map { if (it is Map<*, *>) it["palette"].toString() else it.toString() }
        assertTrue("hair" in ids, "expected the shipped layer lists, got $ids")

        val unknown = ids.filter { it != PaletteResolution.DEFAULT && it !in sneakyColours }.distinct()
        assertEquals(emptyList(), unknown)
    }
}
