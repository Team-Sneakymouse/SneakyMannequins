package com.sneakymannequins.integrations

import com.sneakycolours.api.Palette
import com.sneakycolours.api.SneakyColoursAPI
import com.sneakymannequins.model.ColorPalette
import com.sneakymannequins.model.NamedColor
import java.awt.Color
import org.bukkit.entity.Player

/**
 * The only class that touches SneakyColours. Create it only while SneakyColours is enabled
 * (`server.pluginManager.isPluginEnabled("SneakyColours")`); everything else sees [ColourProvider].
 */
class SneakyColoursProvider : ColourProvider {
    override fun palettes(): List<ColorPalette> = SneakyColoursAPI.palettes().map(::convert)

    override fun hasUnlocked(player: Player, paletteId: String): Boolean =
        SneakyColoursAPI.hasUnlocked(player, paletteId)

    private fun convert(palette: Palette) =
        ColorPalette(palette.id, palette.colours.map { NamedColor(it.name, Color(it.rgb)) })
}
