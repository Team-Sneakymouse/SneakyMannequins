package com.sneakymannequins.model

import java.awt.Color
import kotlin.test.Test
import kotlin.test.assertEquals

class PaletteResolutionTest {

    private val colourIds = setOf("brickton", "sticky", "hair", "neon")
    private val configIds = setOf("primary", "fabric", "pastel", "neon")
    private val sources =
            (configIds.associateWith { PaletteSource.CONFIG } + colourIds.associateWith { PaletteSource.SNEAKY_COLOURS })
    private val known = sources.keys

    private fun free(vararg ids: String) = ids.map { PaletteRef(it) }
    private fun locked(vararg ids: String, permission: (String) -> String = { "palette.$it" }) =
            ids.map { PaletteRef(it, permission(it)) }

    /** [coloursUnlocked]: SneakyColours palettes the player has; [permissions]: permission strings the player has. */
    private fun resolve(
            defaults: PaletteSpec = PaletteSpec.INHERIT,
            layer: PaletteSpec = PaletteSpec.INHERIT,
            option: PaletteSpec = PaletteSpec.INHERIT,
            coloursUnlocked: Set<String> = emptySet(),
            permissions: Set<String> = emptySet(),
            player: Boolean = true
    ) =
            PaletteResolution.resolve(
                    defaults,
                    layer,
                    option,
                    known::contains,
                    if (player) { ref ->
                        PaletteResolution.isUnlocked(ref, sources::get, coloursUnlocked::contains, permissions::contains)
                    } else null
            )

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
    fun sneakyColoursPalettesFollowItsUnlocksNotTheWrittenPermission() {
        assertEquals(listOf("brickton", "default", "hair", "neon"), resolve(live, hairLayer, coloursUnlocked = setOf("brickton")))
        // Having the written permission string changes nothing for a SneakyColours palette.
        assertEquals(listOf("default", "hair", "neon"), resolve(live, hairLayer, permissions = setOf("palette.brickton.region")))
    }

    @Test
    fun configPalettesFollowTheRefsOwnPermission() {
        val spec = PaletteSpec(palettes = free("default") + locked("primary", "fabric") { "palette.$it" })
        assertEquals(listOf("default"), resolve(spec))
        assertEquals(listOf("default", "fabric"), resolve(spec, permissions = setOf("palette.fabric")))
        // SneakyColours' unlock list means nothing for a config palette.
        assertEquals(listOf("default"), resolve(spec, coloursUnlocked = setOf("primary", "fabric")))
    }

    @Test
    fun aSharedIdIsCheckedAgainstSneakyColoursNotItsConfigPermission() {
        // `neon` is in both sources; SneakyColours wins, so only its unlock counts.
        val spec = PaletteSpec(palettes = locked("neon"))
        val merged = PaletteResolution.merge(listOf(palette("neon")), listOf(palette("neon")))
        val check = { unlocked: Set<String>, permissions: Set<String> ->
            PaletteResolution.resolve(spec, PaletteSpec.INHERIT, PaletteSpec.INHERIT, merged.palettes::containsKey) { ref ->
                PaletteResolution.isUnlocked(ref, merged.sources::get, unlocked::contains, permissions::contains)
            }
        }
        assertEquals(emptyList(), check(emptySet(), setOf("palette.neon")))
        assertEquals(listOf("neon"), check(setOf("neon"), emptySet()))
    }

    @Test
    fun anUnlockedPaletteThatIsFreeOnTheLayerKeepsItsLayerPlace() {
        assertEquals(listOf("default", "hair", "neon"), resolve(live, hairLayer, coloursUnlocked = setOf("neon")))
        assertEquals(
                listOf("default", "primary", "fabric", "neon"),
                resolve(live, shirtLayer, coloursUnlocked = setOf("neon"))
        )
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
        assertEquals(listOf("neon", "hair", "pastel"), resolve(spec, coloursUnlocked = setOf("neon")))
    }

    @Test
    fun unknownIdsAreSkippedButDefaultIsKept() {
        val spec = PaletteSpec(palettes = free("default", "nope", "hair") + locked("gone"))
        assertEquals(listOf("default", "hair"), resolve(spec, coloursUnlocked = setOf("gone"), permissions = setOf("palette.gone")))
        assertEquals(listOf("nope", "gone"), PaletteResolution.unknownIds(spec, known::contains))
    }

    @Test
    fun aLockedDefaultFollowsItsOwnPermission() {
        val spec = PaletteSpec(palettes = locked("default"))
        assertEquals(emptyList(), resolve(spec))
        assertEquals(listOf("default"), resolve(spec, permissions = setOf("palette.default")))
    }

    @Test
    fun noPlayerOffersLockedRefs() {
        assertEquals(
                listOf("sticky", "brickton", "default", "hair", "neon", "primary", "fabric"),
                resolve(live, hairLayer, player = false)
        )
    }

    @Test
    fun optionOverridesLayerOverridesDefaultsPerList() {
        val option = PaletteSpec(last = free("pastel"))
        assertEquals(listOf("default", "hair", "neon", "pastel"), resolve(live, hairLayer, option))
        assertEquals(emptyList<String>(), resolve(live, hairLayer, PaletteSpec(first = emptyList(), palettes = emptyList(), last = emptyList())))
    }

    private fun palette(id: String, rgb: Int = 0) = ColorPalette(id, listOf(NamedColor("c", Color(rgb))))

    @Test
    fun mergeKeepsBothSourcesAndSneakyColoursWinsOnASharedId() {
        val merged =
                PaletteResolution.merge(
                        listOf(palette("earth", 1), palette("neon", 2)),
                        listOf(palette("neon", 3), palette("sticky", 4))
                )
        assertEquals(setOf("earth", "neon", "sticky"), merged.palettes.keys)
        assertEquals(3, merged.palettes.getValue("neon").colors.single().color.rgb and 0xFFFFFF)
        assertEquals(PaletteSource.CONFIG, merged.sources["earth"])
        assertEquals(PaletteSource.SNEAKY_COLOURS, merged.sources["neon"])
        assertEquals(PaletteSource.SNEAKY_COLOURS, merged.sources["sticky"])
        assertEquals(listOf("neon"), merged.duplicates)
    }

    @Test
    fun mergeWithoutSneakyColoursIsTheConfigPalettes() {
        val merged = PaletteResolution.merge(listOf(palette("earth")), emptyList())
        assertEquals(setOf("earth"), merged.palettes.keys)
        assertEquals(emptyList(), merged.duplicates)
    }
}
