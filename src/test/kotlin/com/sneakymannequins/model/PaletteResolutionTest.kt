package com.sneakymannequins.model

import kotlin.test.Test
import kotlin.test.assertEquals

class PaletteResolutionTest {

    private val known = setOf("brickton", "sticky", "hair", "neon", "primary", "fabric", "pastel")

    private fun free(vararg ids: String) = ids.map { PaletteRef(it) }
    private fun locked(vararg ids: String, permission: (String) -> String = { "palette.$it" }) =
            ids.map { PaletteRef(it, permission(it)) }

    private fun resolve(
            defaults: PaletteSpec = PaletteSpec.INHERIT,
            layer: PaletteSpec = PaletteSpec.INHERIT,
            option: PaletteSpec = PaletteSpec.INHERIT,
            unlocked: Set<String>? = emptySet()
    ) = PaletteResolution.resolve(defaults, layer, option, known::contains, unlocked?.let { u -> u::contains })

    /** The live shape: districts first (region permission), `default`, then every palette (plain permission). */
    private val live =
            PaletteSpec(
                    first = locked("sticky", "brickton") { "palette.$it.region" },
                    palettes = free("default"),
                    last = locked("brickton", "hair", "neon", "primary", "fabric", "sticky")
            )
    private val hairLayer = PaletteSpec(palettes = free("default", "hair", "neon"))
    private val shirtLayer = PaletteSpec(palettes = free("default", "primary", "fabric"))

    @Test
    fun freeRefsAreOfferedWithoutUnlocks() {
        assertEquals(listOf("default", "hair", "neon"), resolve(live, hairLayer))
        assertEquals(listOf("default", "primary", "fabric"), resolve(live, shirtLayer))
    }

    @Test
    fun lockedRefsFollowSneakyColoursUnlocksNotTheWrittenPermission() {
        // Unlocked through either brickton permission, SneakyColours says yes: it goes to the top.
        assertEquals(listOf("brickton", "default", "hair", "neon"), resolve(live, hairLayer, unlocked = setOf("brickton")))
        assertEquals(
                listOf("brickton", "default", "primary", "fabric"),
                resolve(live, shirtLayer, unlocked = setOf("brickton"))
        )
    }

    @Test
    fun anUnlockedPaletteThatIsFreeOnTheLayerKeepsItsLayerPlace() {
        assertEquals(listOf("default", "hair", "neon"), resolve(live, hairLayer, unlocked = setOf("neon")))
        assertEquals(listOf("default", "primary", "fabric", "neon"), resolve(live, shirtLayer, unlocked = setOf("neon")))
    }

    @Test
    fun eachIdOnceAtItsFirstOfferedPlace() {
        val spec =
                PaletteSpec(
                        first = locked("neon"),
                        palettes = free("hair", "neon"),
                        last = free("hair", "pastel")
                )
        assertEquals(listOf("hair", "neon", "pastel"), resolve(spec))
        assertEquals(listOf("neon", "hair", "pastel"), resolve(spec, unlocked = setOf("neon")))
    }

    @Test
    fun unknownIdsAreSkippedButDefaultIsKept() {
        val spec = PaletteSpec(palettes = free("default", "nope", "hair") + locked("gone"))
        assertEquals(listOf("default", "hair"), resolve(spec, unlocked = setOf("gone")))
        assertEquals(listOf("nope", "gone"), PaletteResolution.unknownIds(spec, known::contains))
    }

    @Test
    fun noPlayerOffersLockedRefs() {
        assertEquals(
                listOf("sticky", "brickton", "default", "hair", "neon", "primary", "fabric"),
                resolve(live, hairLayer, unlocked = null)
        )
    }

    @Test
    fun optionOverridesLayerOverridesDefaultsPerList() {
        val option = PaletteSpec(last = free("pastel"))
        assertEquals(listOf("default", "hair", "neon", "pastel"), resolve(live, hairLayer, option))
        assertEquals(emptyList<String>(), resolve(live, hairLayer, PaletteSpec(first = emptyList(), palettes = emptyList(), last = emptyList())))
    }
}
